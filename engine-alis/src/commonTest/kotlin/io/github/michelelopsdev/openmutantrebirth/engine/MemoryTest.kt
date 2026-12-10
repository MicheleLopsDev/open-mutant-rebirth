package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MemoryTest {
    @Test
    fun `le parole sono little endian`() {
        val memory = Memory(16)
        memory.write16(4, 0x1234)
        assertEquals(0x34, memory.read8(4))
        assertEquals(0x12, memory.read8(5))
        assertEquals(0x1234, memory.read16(4))
    }

    @Test
    fun `le letture con segno`() {
        val memory = Memory(16)
        memory.write16(0, 0xFFFE)
        assertEquals(-2, memory.readSigned16(0))
        assertEquals(-2, memory.readSigned8(0))
        assertEquals(0xFE, memory.read8(0))
    }

    @Test
    fun `si scrive solo il byte basso del valore`() {
        val memory = Memory(4)
        memory.write8(0, 0x1FF)
        assertEquals(0xFF, memory.read8(0))
    }

    @Test
    fun `un indirizzo negativo conta dalla fine`() {
        val memory = Memory(16)
        memory.write8(15, 0x42)
        assertEquals(0x42, memory.read8(-1))
        memory.write8(-16, 7)
        assertEquals(7, memory.read8(0))
    }

    @Test
    fun `fuori dai limiti dà errore`() {
        val memory = Memory(16)
        assertFailsWith<IndexOutOfBoundsException> { memory.read8(16) }
        assertFailsWith<IndexOutOfBoundsException> { memory.read8(-17) }
    }

    @Test
    fun `una parola sull'ultimo byte scrive il byte basso e poi dà errore`() {
        val memory = Memory(16)
        assertFailsWith<IndexOutOfBoundsException> { memory.write16(15, 0xABCD) }
        assertEquals(0xCD, memory.read8(15))
    }
}
