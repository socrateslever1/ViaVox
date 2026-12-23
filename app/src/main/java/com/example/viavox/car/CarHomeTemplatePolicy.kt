package com.example.viavox.car

/**
 * Which template the car home screen opens with, by negotiated Car API level.
 *
 * The home screen must open on the map at every level that can render one:
 * MapWithContentTemplate only exists from Car API 7, so older hosts (common
 * in head units and Open Headunit) used to fall back to a pane dashboard with
 * no map at all. NavigationTemplate renders the same map surface from Car
 * API 2, so it is the fallback; only Car API 1 hosts keep the pane.
 */
internal object CarHomeTemplatePolicy {
    enum class HomeTemplate { MAP_WITH_CONTENT, NAVIGATION_MAP, PANE }

    fun forApiLevel(carAppApiLevel: Int): HomeTemplate = when {
        carAppApiLevel >= 7 -> HomeTemplate.MAP_WITH_CONTENT
        carAppApiLevel >= 2 -> HomeTemplate.NAVIGATION_MAP
        else -> HomeTemplate.PANE
    }
}
