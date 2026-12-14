package com.example.viavox.car

import com.example.viavox.ui.components.CicomMapSelection

/**
 * Adaptive car camera: idle frames the pinned CICOM; on a route the zoom
 * opens up with speed so the driver sees further ahead, like the phone
 * follow camera but in whole tile zooms.
 */
internal object CarCameraPolicy {
    fun zoomFor(
        navigating: Boolean,
        speedKmh: Float,
        pinnedSpan: Pair<Double, Double>?
    ): Int = when {
        navigating && speedKmh >= 70f -> 15
        navigating && speedKmh >= 40f -> 16
        navigating -> 17
        pinnedSpan != null -> CicomMapSelection
            .fitZoom(pinnedSpan.first, pinnedSpan.second)
            .toInt().coerceIn(12, 15)
        else -> 16
    }

    /** Look-ahead only with a reliable course, scaled for the car screen. */
    fun lookAheadMeters(speedKmh: Float, hasBearing: Boolean): Double =
        if (hasBearing && speedKmh >= 7f) {
            (60.0 + speedKmh.coerceIn(0f, 90f) * 2.2).coerceIn(60.0, 260.0)
        } else {
            0.0
        }
}
