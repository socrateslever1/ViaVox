package com.example.viavox

import com.example.viavox.ui.components.CicomMapSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CicomMapSelectionTest {

    @Test
    fun `number is parsed from sector names`() {
        assertEquals(26, CicomMapSelection.numberFromName("26ª CICOM (26º DIP) - Setor 26.2"))
        assertEquals(7, CicomMapSelection.numberFromName("7ª CICOM (7º DIP) - Setor 7.1"))
        assertNull(CicomMapSelection.numberFromName("Bairro Centro"))
        assertNull(CicomMapSelection.numberFromName("99ª CICOM"))
    }

    @Test
    fun `auto focuses the cicom the driver is inside`() {
        assertEquals(7, CicomMapSelection.focusedNumber(CicomMapSelection.AUTO, 7))
        assertNull(CicomMapSelection.focusedNumber(CicomMapSelection.AUTO, null))
    }

    @Test
    fun `manual selection wins over current position`() {
        assertEquals(24, CicomMapSelection.focusedNumber("24", 7))
        assertTrue(CicomMapSelection.isManual("24"))
        assertFalse(CicomMapSelection.isManual(CicomMapSelection.AUTO))
    }

    @Test
    fun `all and off focus nothing`() {
        assertNull(CicomMapSelection.focusedNumber(CicomMapSelection.ALL, 7))
        assertNull(CicomMapSelection.focusedNumber(CicomMapSelection.OFF, 7))
        assertNull(CicomMapSelection.focusedNumber("99", 7))
    }

    @Test
    fun `point in ring separates inside from outside`() {
        val ring = listOf(
            -3.10 to -60.02, -3.10 to -60.00, -3.08 to -60.00, -3.08 to -60.02,
            -3.10 to -60.02
        )
        assertTrue(CicomMapSelection.pointInRing(-3.09, -60.01, ring))
        assertFalse(CicomMapSelection.pointInRing(-3.05, -60.01, ring))
        assertFalse(CicomMapSelection.pointInRing(-3.09, -59.99, ring))
        assertFalse(CicomMapSelection.pointInRing(-3.09, -60.01, emptyList()))
    }

    @Test
    fun `fit zoom frames the area without over zooming`() {
        assertEquals(15.0, CicomMapSelection.fitZoom(0.001, 0.001), 0.001)
        assertEquals(10.5, CicomMapSelection.fitZoom(0.5, 0.5), 0.001)
        val mid = CicomMapSelection.fitZoom(0.04, 0.03)
        assertTrue(mid in 12.0..14.0)
    }
}
