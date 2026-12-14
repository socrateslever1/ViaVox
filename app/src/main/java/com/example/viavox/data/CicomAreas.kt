package com.example.viavox.data

import android.content.Context
import com.example.viavox.ui.components.CicomMapSelection
import org.json.JSONObject

/** One CICOM sector polygon from cicoms_manaus.geojson. */
data class CicomArea(
    val number: Int,
    val sectorLabel: String,
    val points: List<Pair<Double, Double>>
) {
    val minLat = points.minOf { it.first }
    val maxLat = points.maxOf { it.first }
    val minLon = points.minOf { it.second }
    val maxLon = points.maxOf { it.second }
}

/**
 * Shared CICOM sector geometry (195 sectors, CICOMs 1..30 in Manaus),
 * parsed once and cached. Used by the Android Auto map to pin the area
 * the driver opened the app in and to warn when he leaves it.
 */
object CicomAreas {
    @Volatile
    private var cached: List<CicomArea>? = null

    fun load(context: Context): List<CicomArea> {
        cached?.let { return it }
        val parsed = runCatching {
            val raw = context.assets.open("cicoms_manaus.geojson")
                .bufferedReader().use { it.readText() }
            parse(raw)
        }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) cached = parsed
        return parsed
    }

    fun parse(raw: String): List<CicomArea> {
        val features = JSONObject(raw).optJSONArray("features") ?: return emptyList()
        val result = mutableListOf<CicomArea>()
        for (i in 0 until features.length()) {
            val feature = features.optJSONObject(i) ?: continue
            val name = feature.optJSONObject("properties")?.optString("name").orEmpty()
            val number = CicomMapSelection.numberFromName(name) ?: continue
            val geometry = feature.optJSONObject("geometry") ?: continue
            val coordinates = geometry.optJSONArray("coordinates") ?: continue
            val rings = when (geometry.optString("type")) {
                "Polygon" -> listOfNotNull(coordinates.optJSONArray(0))
                "MultiPolygon" -> (0 until coordinates.length()).mapNotNull { p ->
                    coordinates.optJSONArray(p)?.optJSONArray(0)
                }
                else -> emptyList()
            }
            rings.forEach { ring ->
                val points = mutableListOf<Pair<Double, Double>>()
                for (j in 0 until ring.length()) {
                    val pair = ring.optJSONArray(j) ?: continue
                    points.add(pair.optDouble(1) to pair.optDouble(0))
                }
                if (points.size >= 3) {
                    result.add(CicomArea(number, sectorLabel(name), points))
                }
            }
        }
        return result
    }

    /** CICOM number containing the fix, or null outside every mapped sector. */
    fun numberAt(areas: List<CicomArea>, latitude: Double, longitude: Double): Int? =
        areas.firstOrNull { area ->
            latitude in area.minLat..area.maxLat &&
                longitude in area.minLon..area.maxLon &&
                CicomMapSelection.pointInRing(latitude, longitude, area.points)
        }?.number

    fun areasOf(areas: List<CicomArea>, number: Int): List<CicomArea> =
        areas.filter { it.number == number }

    /** (latSpan, lonSpan) of the whole CICOM, for framing it on the map. */
    fun spanOf(areas: List<CicomArea>, number: Int): Pair<Double, Double>? {
        val own = areasOf(areas, number)
        if (own.isEmpty()) return null
        return (own.maxOf { it.maxLat } - own.minOf { it.minLat }) to
            (own.maxOf { it.maxLon } - own.minOf { it.minLon })
    }

    private fun sectorLabel(name: String): String =
        Regex("""Setor\s+(\d+\.\d+)""").find(name)
            ?.let { "CICOM " + it.groupValues[1] }
            ?: CicomMapSelection.numberFromName(name)?.let { "CICOM $it" }.orEmpty()
}
