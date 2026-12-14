package com.example.viavox.car

import com.example.viavox.model.TrackingState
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
    @Test fun mapRequiresUsableLocation() {
        assertFalse(CarNavigationModels.hasUsableFix(TrackingState()))
        assertFalse(CarNavigationModels.hasUsableFix(TrackingState(
            isActive = true, hasLocationFix = true, accuracyMeters = 90)))
        assertTrue(CarNavigationModels.hasUsableFix(TrackingState(
            isActive = true, hasLocationFix = true, accuracyMeters = 15)))
    }
}
