package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EngineMathTest {
    @Test
    fun `lo scorrimento a destra oltre 32 bit non taglia il valore`() {
        assertEquals(0x80000000L, shiftRight(0x100000000L, 1))
        assertEquals(-1L, shiftRight(-1L, 4))
    }

    @Test
    fun `uno scorrimento negativo è un errore`() {
        assertFailsWith<IllegalArgumentException> { shiftRight(1L, -1) }
    }

    @Test
    fun `hex con gli zeri e con il segno`() {
        assertEquals("00ff", hex(255, 4))
        assertEquals("-00f", hex(-15, 4))
        assertEquals("10400", hex(0x10400))
    }

    @Test
    fun `divisione e modulo verso meno infinito`() {
        assertEquals(-4, (-7).floorDiv(2))
        assertEquals(1, (-7).mod(2))
        assertEquals(-1, 7.mod(-2))
    }

    @Test
    fun `valori con segno a 8 e 16 bit`() {
        assertEquals(-128, signed8(0x80))
        assertEquals(127, signed8(0x17F))
        assertEquals(-1, signed16(0xFFFF))
        assertEquals(0x2345, unsigned16(0x12345))
    }
}
