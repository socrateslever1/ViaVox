package com.example.viavox.ui.components

import kotlin.math.ln
import kotlin.math.max

/**
 * CICOM selector dynamics shared with the Cicom project: one CICOM in
 * evidence, the rest dimmed. The selection is persisted as a short string:
 * "auto" (the CICOM the driver is currently inside), "all" (every sector,
 * the previous layer behaviour), "off", or a CICOM number ("7").
 */
object CicomMapSelection {
    const val AUTO = "auto"
    const val ALL = "all"
    const val OFF = "off"

    /** Manaus has CICOMs 1..30, all present in cicoms_manaus.geojson. */
    val numbers: IntRange = 1..30

    private val namePattern = Regex("""(\d{1,2})\s*[ªa]?\s*CICOM""", RegexOption.IGNORE_CASE)

    /** "26ª CICOM (26º DIP) - Setor 26.2" -> 26. */
    fun numberFromName(name: String): Int? =
        namePattern.find(name)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in numbers }

    fun isManual(selection: String): Boolean =
        selection.toIntOrNull()?.let { it in numbers } == true

    /**
     * The CICOM that gets the highlight, or null when every sector is shown
     * equally ("all"), the layer is off, or "auto" has no current CICOM yet
     * (no GPS fix, or outside every mapped sector).
     */
    fun focusedNumber(selection: String, currentNumber: Int?): Int? = when {
        selection == AUTO -> currentNumber?.takeIf { it in numbers }
        isManual(selection) -> selection.toInt()
        else -> null
    }

    /** Ray casting over a (lat, lon) ring; the ring may repeat its first point. */
    fun pointInRing(latitude: Double, longitude: Double, ring: List<Pair<Double, Double>>): Boolean {
        if (ring.size < 3) return false
        var inside = false
        var j = ring.size - 1
        for (i in ring.indices) {
            val (latI, lonI) = ring[i]
            val (latJ, lonJ) = ring[j]
            if ((lonI > longitude) != (lonJ > longitude)) {
                val crossingLat = latI + (longitude - lonI) * (latJ - latI) / (lonJ - lonI)
                if (latitude < crossingLat) inside = !inside
            }
            j = i
        }
        return inside
    }

    /**
     * Zoom that frames a lat/lon span, mirroring the Cicom project's
     * fitBounds with padding and a max zoom, so a small CICOM is not
     * over-zoomed and a large one still fits the screen.
     */
    fun fitZoom(latSpan: Double, lonSpan: Double): Double {
        val span = max(latSpan, lonSpan).coerceAtLeast(0.002)
        return (15.5 - ln(span / 0.01) / ln(2.0)).coerceIn(10.5, 15.0)
    }
}
