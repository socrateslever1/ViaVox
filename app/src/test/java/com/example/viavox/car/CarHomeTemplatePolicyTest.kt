package com.example.viavox.car

import com.example.viavox.car.CarHomeTemplatePolicy.HomeTemplate
import org.junit.Assert.assertEquals
import org.junit.Test

class CarHomeTemplatePolicyTest {
    @Test fun newHostsOpenMapWithContent() {
        assertEquals(HomeTemplate.MAP_WITH_CONTENT, CarHomeTemplatePolicy.forApiLevel(7))
        assertEquals(HomeTemplate.MAP_WITH_CONTENT, CarHomeTemplatePolicy.forApiLevel(8))
    }

    @Test fun olderHostsStillOpenOnNavigationMap() {
        for (level in 2..6) {
            assertEquals("Car API $level", HomeTemplate.NAVIGATION_MAP,
                CarHomeTemplatePolicy.forApiLevel(level))
        }
    }

    @Test fun apiOneHostKeepsPane() {
        assertEquals(HomeTemplate.PANE, CarHomeTemplatePolicy.forApiLevel(1))
    }
}
