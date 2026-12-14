package com.example.viavox.car

import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import com.example.viavox.model.TrackingState
import com.example.viavox.service.ActiveNavigationState
import java.time.ZonedDateTime
import kotlin.math.roundToLong

internal object CarNavigationModels {
    fun hasUsableFix(gps: TrackingState): Boolean = gps.isActive && gps.hasLocationFix &&
        gps.latitude in -90.0..90.0 && gps.longitude in -180.0..180.0 &&
        (gps.accuracyMeters ?: 100) in 1..45

    fun distance(meters: Double): Distance = if (meters >= 1000)
        Distance.create(meters / 1000.0, Distance.UNIT_KILOMETERS)
    else Distance.create(meters, Distance.UNIT_METERS)

    fun step(gps: TrackingState, nav: ActiveNavigationState): Step? =
        if (nav.navigating && nav.route != null && !nav.rerouting && hasUsableFix(gps) &&
            nav.instruction.isNotBlank() && nav.metersToStep.isFinite() && nav.metersToStep >= 0)
            Step.Builder(nav.instruction.take(200)).build() else null

    fun estimateSeconds(remaining: Double, total: Double, duration: Double): Long? {
        if (!remaining.isFinite() || remaining < 0 || !total.isFinite() || total <= 0 ||
            !duration.isFinite() || duration <= 0) return null
        val seconds = (remaining / total) * duration
        return seconds.takeIf { it.isFinite() && it in 0.0..604800.0 }?.roundToLong()
    }

    fun destinationEstimate(gps: TrackingState, nav: ActiveNavigationState): TravelEstimate? {
        val route = nav.route ?: return null
        if (step(gps, nav) == null) return null
        val seconds = estimateSeconds(nav.metersRemaining, route.distanceMeters,
            route.durationSeconds) ?: return null
        return estimate(nav.metersRemaining, seconds)
    }

    fun estimate(meters: Double, seconds: Long): TravelEstimate =
        TravelEstimate.Builder(distance(meters),
            DateTimeWithZone.create(ZonedDateTime.now().plusSeconds(seconds)))
            .setRemainingTimeSeconds(seconds).build()
}
