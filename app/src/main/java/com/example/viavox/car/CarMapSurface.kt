package com.example.viavox.car

import android.content.Context
import android.content.res.Configuration
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.view.Surface
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import com.example.viavox.data.CicomArea
import com.example.viavox.data.CicomAreas
import com.example.viavox.data.TrackingRepository
import com.example.viavox.model.NavigationCameraMath
import com.example.viavox.service.ActiveNavigationRepository
import com.example.viavox.ui.components.MapTileSourcePolicy
import com.example.viavox.ui.components.OsmTileRepository
import kotlinx.coroutines.CoroutineScope
import kotlin.math.*

/** Renders actual interactive viewport tiles and existing route geometry into the host surface. */
internal class CarMapSurface(context: Context, private val scope: CoroutineScope) : SurfaceCallback {
    private var surface: Surface? = null
    private var visible = Rect()
    private var stable = Rect()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val nightTilePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        // Same local night filter the phone map uses when no CARTO key is
        // configured: invert the light OSM tiles instead of a dark layer.
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            -0.70f, 0f, 0f, 0f, 204f,
            0f, -0.70f, 0f, 0f, 206f,
            0f, 0f, -0.70f, 0f, 215f,
            0f, 0f, 0f, 1f, 0f
        )))
    }
    private val appContext = context.applicationContext
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cartoKey = context.getSharedPreferences("viavox_prefs", Context.MODE_PRIVATE)
        .getString("carto_basemaps_key", "").orEmpty()
    private val tiles = OsmTileRepository(context.applicationContext, { render() }, { render() })

    /** CICOM pinned when the car session opened; drawn highlighted with a mask. */
    var cicomAreas: List<CicomArea> = emptyList()
    var pinnedCicom: Int? = null
    var driverOutsidePinned: Boolean = false

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val newSurface = surfaceContainer.surface
        if (surface !== newSurface) release()
        surface = newSurface
        render()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        visible = Rect(visibleArea)
        render()
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        stable = Rect(stableArea)
        render()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        if (surface === surfaceContainer.surface) release()
        else surfaceContainer.surface?.release()
    }

    fun release() {
        surface?.release()
        surface = null
        visible = Rect()
        stable = Rect()
    }

    fun render() {
        val target = surface ?: return
        if (!target.isValid) return
        var canvas: Canvas? = null
        try {
            canvas = target.lockCanvas(null)
            draw(canvas)
        } catch (error: RuntimeException) {
            Log.d("ViaVoxCarMap", "Surface unavailable", error)
        } finally {
            canvas?.let { runCatching { target.unlockCanvasAndPost(it) } }
        }
    }

    private fun isDarkNow(): Boolean {
        val hostNight = (appContext.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val now = java.time.LocalTime.now()
        return CarNightModePolicy.isDark(hostNight, now.hour, now.minute)
    }

    private fun draw(canvas: Canvas) {
        val dark = isDarkNow()
        canvas.drawColor(
            if (dark) Color.rgb(14, 27, 42) else Color.rgb(230, 235, 237)
        )
        val bounds = Rect(0, 0, canvas.width, canvas.height)
        val usable = Rect(if (!stable.isEmpty) stable else if (!visible.isEmpty) visible else bounds)
        if (!usable.intersect(bounds)) usable.set(bounds)
        val gps = TrackingRepository.state.value
        val nav = ActiveNavigationRepository.state.value
        if (!CarNavigationModels.hasUsableFix(gps)) {
            label(canvas, "Aguardando GPS preciso", usable.left + 12f, usable.centerY().toFloat())
            return
        }
        // Idle, frame the pinned CICOM so its boundary stays on screen;
        // on a route, zoom opens with speed and the camera looks ahead
        // along the course so more of the road ahead is visible.
        val pinnedSpan = pinnedCicom?.let { CicomAreas.spanOf(cicomAreas, it) }
        val zoom = CarCameraPolicy.zoomFor(nav.navigating, gps.speedKmh, pinnedSpan)
        val count = 1 shl zoom
        val world = 256.0 * count
        val lookAhead = if (nav.navigating) {
            CarCameraPolicy.lookAheadMeters(gps.speedKmh, gps.hasBearing)
        } else {
            0.0
        }
        val (centerLat, centerLon) = if (lookAhead > 0.0) {
            NavigationCameraMath.cameraTarget(
                gps.latitude, gps.longitude, gps.bearing.toDouble(), lookAhead
            )
        } else {
            gps.latitude to gps.longitude
        }
        val cx = x(centerLon, world)
        val cy = y(centerLat, world)
        val originX = usable.exactCenterX().toDouble() - cx
        val originY = usable.exactCenterY().toDouble() - cy
        val minX = floor(-originX / 256).toInt()
        val maxX = floor((canvas.width - originX) / 256).toInt()
        val minY = floor(-originY / 256).toInt().coerceAtLeast(0)
        val maxY = floor((canvas.height - originY) / 256).toInt().coerceAtMost(count - 1)
        var missing = false
        for (ty in minY..maxY) for (tx in minX..maxX) {
            val left = (tx * 256.0 + originX).toFloat()
            val top = (ty * 256.0 + originY).toFloat()
            val dest = RectF(left, top, left + 256f, top + 256f)
            val wrapped = Math.floorMod(tx, count)
            val style = if (dark) "dark" else "light"
            val tilePaint = if (dark && cartoKey.isBlank()) nightTilePaint else bitmapPaint
            val bitmap = tiles.getTileOrRequest(style, zoom, wrapped, ty, scope)
            if (bitmap != null) canvas.drawBitmap(bitmap, null, dest, tilePaint)
            else {
                val parent = tiles.findParentTile(style, zoom, wrapped, ty)
                if (parent != null) canvas.drawBitmap(parent.bitmap, parent.srcRect, dest, tilePaint)
                else missing = true
            }
        }
        drawPinnedCicom(canvas, usable, originX, originY, world)
        if (nav.navigating && !nav.rerouting) {
            val path = Path()
            var connected = false
            nav.route?.coordinates?.forEach { (lat, lon) ->
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                    connected = false
                } else {
                    val px = (originX + x(lon, world)).toFloat()
                    val py = (originY + y(lat, world)).toFloat()
                    if (connected) path.lineTo(px, py) else path.moveTo(px, py)
                    connected = true
                }
            }
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 10f
            paint.color = Color.WHITE
            canvas.drawPath(path, paint)
            paint.strokeWidth = 6f
            paint.color = Color.rgb(25, 95, 210)
            canvas.drawPath(path, paint)
        }
        val driverX = (originX + x(gps.longitude, world)).toFloat()
        val driverY = (originY + y(gps.latitude, world)).toFloat()
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(driverX, driverY, 12f, paint)
        paint.color = Color.rgb(18, 101, 220)
        canvas.drawCircle(driverX, driverY, 8f, paint)
        if (missing) label(canvas, "Carregando mapa", usable.left + 12f, usable.top + 24f)
        label(canvas, MapTileSourcePolicy.attribution(cartoKey), usable.left + 8f,
            usable.bottom - 8f)
    }

    /**
     * The pinned CICOM in evidence, same dynamics as the phone selector and
     * the Cicom project: amber sectors, dark mask over everything outside.
     * The border turns red once the driver has left the area.
     */
    private fun drawPinnedCicom(
        canvas: Canvas, usable: Rect, originX: Double, originY: Double, world: Double
    ) {
        val pinned = pinnedCicom ?: return
        val own = CicomAreas.areasOf(cicomAreas, pinned)
        if (own.isEmpty()) return
        val paths = own.map { area ->
            Path().apply {
                area.points.forEachIndexed { index, (lat, lon) ->
                    val px = (originX + x(lon, world)).toFloat()
                    val py = (originY + y(lat, world)).toFloat()
                    if (index == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
        }
        val mask = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(
                0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(),
                Path.Direction.CW
            )
            paths.forEach { addPath(it) }
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(120, 11, 22, 34)
        canvas.drawPath(mask, paint)
        paint.color = Color.argb(64, 245, 158, 11)
        paths.forEach { canvas.drawPath(it, paint) }
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = 5f
        paint.color = if (driverOutsidePinned) {
            Color.rgb(239, 68, 68)
        } else {
            Color.rgb(251, 191, 36)
        }
        paths.forEach { canvas.drawPath(it, paint) }
        val centerLat = (own.maxOf { it.maxLat } + own.minOf { it.minLat }) / 2.0
        val centerLon = (own.maxOf { it.maxLon } + own.minOf { it.minLon }) / 2.0
        val labelX = (originX + x(centerLon, world)).toFloat()
            .coerceIn(usable.left + 8f, usable.right - 110f)
        val labelY = (originY + y(centerLat, world)).toFloat()
            .coerceIn(usable.top + 28f, usable.bottom - 28f)
        label(canvas, "${pinned}ª CICOM", labelX, labelY)
    }

    private fun label(canvas: Canvas, text: String, x: Float, baseline: Float) {
        paint.style = Paint.Style.FILL
        paint.textSize = 14f
        paint.color = Color.WHITE
        canvas.drawRect(x - 4, baseline - 17, x + paint.measureText(text) + 4, baseline + 4, paint)
        paint.color = Color.DKGRAY
        canvas.drawText(text, x, baseline, paint)
    }

    private fun x(lon: Double, world: Double) = (lon + 180.0) / 360.0 * world
    private fun y(lat: Double, world: Double): Double {
        val rad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
        return (1 - ln(tan(rad) + 1 / cos(rad)) / Math.PI) / 2 * world
    }
}
