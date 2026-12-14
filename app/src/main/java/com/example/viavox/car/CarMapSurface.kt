package com.example.viavox.car

import android.content.Context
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
import com.example.viavox.data.TrackingRepository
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
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cartoKey = context.getSharedPreferences("viavox_prefs", Context.MODE_PRIVATE)
        .getString("carto_basemaps_key", "").orEmpty()
    private val tiles = OsmTileRepository(context.applicationContext, { render() }, { render() })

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

    private fun draw(canvas: Canvas) {
        canvas.drawColor(Color.rgb(230, 235, 237))
        val bounds = Rect(0, 0, canvas.width, canvas.height)
        val usable = Rect(if (!stable.isEmpty) stable else if (!visible.isEmpty) visible else bounds)
        if (!usable.intersect(bounds)) usable.set(bounds)
        val gps = TrackingRepository.state.value
        val nav = ActiveNavigationRepository.state.value
        if (!CarNavigationModels.hasUsableFix(gps)) {
            label(canvas, "Aguardando GPS preciso", usable.left + 12f, usable.centerY().toFloat())
            return
        }
        val zoom = 16
        val count = 1 shl zoom
        val world = 256.0 * count
        val cx = x(gps.longitude, world)
        val cy = y(gps.latitude, world)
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
            val bitmap = tiles.getTileOrRequest("light", zoom, wrapped, ty, scope)
            if (bitmap != null) canvas.drawBitmap(bitmap, null, dest, bitmapPaint)
            else {
                val parent = tiles.findParentTile("light", zoom, wrapped, ty)
                if (parent != null) canvas.drawBitmap(parent.bitmap, parent.srcRect, dest, bitmapPaint)
                else missing = true
            }
        }
        if (nav.navigating && !nav.rerouting) {
            val path = Path()
            var connected = false
            nav.route?.coordinates?.forEach { (lat, lon) ->
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                    connected = false
                } else {
                    val dx = wrapDelta(x(lon, world) - cx, world)
                    val px = (usable.exactCenterX() + dx).toFloat()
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
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(usable.exactCenterX(), usable.exactCenterY(), 12f, paint)
        paint.color = Color.rgb(18, 101, 220)
        canvas.drawCircle(usable.exactCenterX(), usable.exactCenterY(), 8f, paint)
        if (missing) label(canvas, "Carregando mapa", usable.left + 12f, usable.top + 24f)
        label(canvas, MapTileSourcePolicy.attribution(cartoKey), usable.left + 8f,
            usable.bottom - 8f)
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
    private fun wrapDelta(delta: Double, world: Double) =
        ((delta + world / 2) % world + world) % world - world / 2
}
