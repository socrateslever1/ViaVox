package com.example.viavox.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarCicomAreaWatchTest {

    @Test
    fun `first fix inside a cicom pins it`() {
        val watch = CarCicomAreaWatch()
        assertNull(watch.onFix(null))
        assertEquals(CarCicomAreaWatch.Event.Pinned(7), watch.onFix(7))
        assertEquals(7, watch.pinned)
        assertNull(watch.onFix(7))
    }

    @Test
    fun `border jitter does not warn`() {
        val watch = CarCicomAreaWatch()
        watch.onFix(7)
        assertNull(watch.onFix(2))
        assertNull(watch.onFix(null))
        assertNull(watch.onFix(7))
        assertTrue(!watch.outside)
    }

    @Test
    fun `leaving warns once after consecutive outside fixes`() {
        val watch = CarCicomAreaWatch()
        watch.onFix(7)
        assertNull(watch.onFix(2))
        assertNull(watch.onFix(2))
        assertEquals(CarCicomAreaWatch.Event.Exited(7, 2), watch.onFix(2))
        assertTrue(watch.outside)
        assertNull(watch.onFix(2))
        assertNull(watch.onFix(null))
    }

    @Test
    fun `reentering re-arms the warning`() {
        val watch = CarCicomAreaWatch()
        watch.onFix(7)
        repeat(3) { watch.onFix(null) }
        assertEquals(CarCicomAreaWatch.Event.Reentered(7), watch.onFix(7))
        assertTrue(!watch.outside)
        repeat(2) { assertNull(watch.onFix(24)) }
        assertEquals(CarCicomAreaWatch.Event.Exited(7, 24), watch.onFix(24))
    }

    @Test
    fun `repin moves the area to the current cicom`() {
        val watch = CarCicomAreaWatch()
        watch.onFix(7)
        repeat(3) { watch.onFix(2) }
        assertEquals(CarCicomAreaWatch.Event.Pinned(2), watch.repin())
        assertEquals(2, watch.pinned)
        assertTrue(!watch.outside)
        assertNull(watch.onFix(2))
    }
}
