package com.example.viavox.car

import androidx.car.app.navigation.model.Maneuver
import com.example.viavox.model.TrackingState
import com.example.viavox.service.ActiveNavigationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarNavigationModelsTest {
    @Test fun estimatesFromActualRouteProgress() {
        assertEquals(300L, CarNavigationModels.estimateSeconds(500.0, 1000.0, 600.0))
    }
    @Test fun invalidEstimatesAreNotInvented() {
        assertNull(CarNavigationModels.estimateSeconds(50.0, 0.0, 10.0))
        assertNull(CarNavigationModels.estimateSeconds(Double.NaN, 1000.0, 10.0))
    }
    @Test fun osrmManeuversBecomeStructuredArrows() {
        assertEquals(Maneuver.TYPE_TURN_NORMAL_LEFT,
            CarNavigationModels.maneuverTypeFor("turn", "left"))
        assertEquals(Maneuver.TYPE_TURN_SHARP_RIGHT,
            CarNavigationModels.maneuverTypeFor("turn", "sharp right"))
        assertEquals(Maneuver.TYPE_U_TURN_LEFT,
            CarNavigationModels.maneuverTypeFor("turn", "uturn"))
        assertEquals(Maneuver.TYPE_FORK_RIGHT,
            CarNavigationModels.maneuverTypeFor("fork", "slight right"))
        assertEquals(Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW,
            CarNavigationModels.maneuverTypeFor("roundabout", ""))
        assertEquals(Maneuver.TYPE_DESTINATION,
            CarNavigationModels.maneuverTypeFor("arrive", ""))
        assertNull(CarNavigationModels.maneuverTypeFor("", ""))
    }
    @Test fun roundaboutExitNumberReachesTheHost() {
        val maneuver = CarNavigationModels.maneuverFor(ActiveNavigationState(
            maneuverType = "roundabout", roundaboutExit = 3))
        assertEquals(Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW, maneuver?.type)
        assertEquals(3, maneuver?.roundaboutExitNumber)
        assertNull(CarNavigationModels.maneuverFor(ActiveNavigationState()))
    }
    @Test fun nightModeFollowsHostOrLocalNight() {
        assertTrue(CarNightModePolicy.isDark(true, 12, 0))
        assertTrue(CarNightModePolicy.isDark(false, 19, 0))
        assertTrue(CarNightModePolicy.isDark(false, 4, 59))
        assertFalse(CarNightModePolicy.isDark(false, 12, 0))
        assertFalse(CarNightModePolicy.isDark(false, 18, 29))
        assertFalse(CarNightModePolicy.isDark(false, 5, 30))
    }
    @Test fun carCameraAdaptsToSpeedAndArea() {
        assertEquals(17, CarCameraPolicy.zoomFor(true, 20f, null))
        assertEquals(16, CarCameraPolicy.zoomFor(true, 50f, null))
        assertEquals(15, CarCameraPolicy.zoomFor(true, 85f, null))
        assertEquals(16, CarCameraPolicy.zoomFor(false, 0f, null))
        val areaZoom = CarCameraPolicy.zoomFor(false, 0f, 0.04 to 0.03)
        assertTrue(areaZoom in 12..15)
        assertEquals(0.0, CarCameraPolicy.lookAheadMeters(50f, false), 0.001)
        assertEquals(0.0, CarCameraPolicy.lookAheadMeters(3f, true), 0.001)
        assertTrue(CarCameraPolicy.lookAheadMeters(60f, true) > 150.0)
    }
    @Test fun mapRequiresUsableLocation() {
        assertFalse(CarNavigationModels.hasUsableFix(TrackingState()))
        assertFalse(CarNavigationModels.hasUsableFix(TrackingState(
            isActive = true, hasLocationFix = true, accuracyMeters = 90)))
        assertTrue(CarNavigationModels.hasUsableFix(TrackingState(
            isActive = true, hasLocationFix = true, accuracyMeters = 15)))
    }
}
