package com.example.viavox.car

import com.example.viavox.model.TrackingState
import com.example.viavox.model.Place
import com.example.viavox.service.ActiveNavigationState
import org.junit.Assert.assertEquals
import org.junit.Test

class CarDashboardPolicyTest {
    @Test fun noFakeLocationWithoutFix() {
        val panel = CarDashboardPolicy.from(TrackingState(), ActiveNavigationState())
        assertEquals("GPS desligado", panel.position)
        assertEquals("—", panel.speed)
    }

    @Test fun activeFixUsesExistingPlaceAndSpeed() {
        val panel = CarDashboardPolicy.from(TrackingState(isActive = true, hasLocationFix = true,
            speedKmh = 42f, place = Place("Avenida", "Bairro")), ActiveNavigationState())
        assertEquals("Avenida · Bairro", panel.position)
        assertEquals("42 km/h", panel.speed)
    }

    @Test fun nonFiniteSpeedIsNotDisplayed() {
        val panel = CarDashboardPolicy.from(TrackingState(isActive = true, hasLocationFix = true,
            speedKmh = Float.NaN), ActiveNavigationState())
        assertEquals("—", panel.speed)
    }
}
