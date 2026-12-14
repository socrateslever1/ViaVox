package com.example.viavox.car

import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.model.Maneuver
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

    fun step(gps: TrackingState, nav: ActiveNavigationState): Step? {
        if (!nav.navigating || nav.route == null || nav.rerouting ||
            !hasUsableFix(gps) || nav.instruction.isBlank() ||
            !nav.metersToStep.isFinite() || nav.metersToStep < 0
        ) return null
        val builder = Step.Builder(nav.instruction.take(200))
        maneuverFor(nav)?.let { builder.setManeuver(it) }
        if (nav.roadName.isNotBlank()) builder.setRoad(nav.roadName.take(120))
        return builder.build()
    }

    /**
     * Structured turn arrow for the host, from the OSRM maneuver kept in
     * the route step. Brazil drives on the right, so roundabouts circulate
     * counter-clockwise. Null keeps the text cue only (legacy routes).
     */
    fun maneuverFor(nav: ActiveNavigationState): Maneuver? {
        val type = maneuverTypeFor(nav.maneuverType, nav.maneuverModifier) ?: return null
        val builder = Maneuver.Builder(type)
        if (type == Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW &&
            nav.roundaboutExit >= 1
        ) {
            builder.setRoundaboutExitNumber(nav.roundaboutExit)
        }
        return builder.build()
    }

    fun maneuverTypeFor(osrmType: String, modifier: String): Int? = when (osrmType) {
        "depart" -> Maneuver.TYPE_DEPART
        "arrive" -> Maneuver.TYPE_DESTINATION
        "turn", "end of road" -> when (modifier) {
            "left" -> Maneuver.TYPE_TURN_NORMAL_LEFT
            "right" -> Maneuver.TYPE_TURN_NORMAL_RIGHT
            "slight left" -> Maneuver.TYPE_TURN_SLIGHT_LEFT
            "slight right" -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
            "sharp left" -> Maneuver.TYPE_TURN_SHARP_LEFT
            "sharp right" -> Maneuver.TYPE_TURN_SHARP_RIGHT
            "uturn" -> Maneuver.TYPE_U_TURN_LEFT
            "straight" -> Maneuver.TYPE_STRAIGHT
            else -> Maneuver.TYPE_STRAIGHT
        }
        "fork" -> when (modifier) {
            "left", "slight left" -> Maneuver.TYPE_FORK_LEFT
            "right", "slight right" -> Maneuver.TYPE_FORK_RIGHT
            else -> Maneuver.TYPE_STRAIGHT
        }
        "roundabout", "rotary", "roundabout turn" ->
            Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW
        "off ramp" -> when (modifier) {
            "left", "slight left" -> Maneuver.TYPE_OFF_RAMP_NORMAL_LEFT
            else -> Maneuver.TYPE_OFF_RAMP_NORMAL_RIGHT
        }
        "on ramp" -> when (modifier) {
            "left", "slight left" -> Maneuver.TYPE_ON_RAMP_NORMAL_LEFT
            else -> Maneuver.TYPE_ON_RAMP_NORMAL_RIGHT
        }
        "merge" -> Maneuver.TYPE_STRAIGHT
        "continue", "new name" -> Maneuver.TYPE_STRAIGHT
        else -> null
    }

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
