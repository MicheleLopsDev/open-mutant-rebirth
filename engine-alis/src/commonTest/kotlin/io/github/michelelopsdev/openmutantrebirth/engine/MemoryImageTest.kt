package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class MemoryImageTest {
    @Test
    fun `segmento e offset diventano un indirizzo lineare`() {
        val image = MemoryImage()
        image.write8(0x1040, 0x10, 0x55)
        assertEquals(0x55, image.memory.read8(0x10410))
    }

    @Test
    fun `un offset oltre 0xFFFF resta nel segmento`() {
        val image = MemoryImage()
        image.write8(0x1000, 0x10005, 0x77)
        assertEquals(0x77, image.memory.read8(0x10005))
        assertEquals(0x77, image.read8(0x1000, 5))
    }

    @Test
    fun `una parola a cavallo della fine del segmento gira all'inizio`() {
        val image = MemoryImage()
        image.write16(0x2000, 0xFFFF, 0xBEEF)
        assertEquals(0xEF, image.read8(0x2000, 0xFFFF))
        assertEquals(0xBE, image.read8(0x2000, 0))
    }

    @Test
    fun `i vettori di interrupt sono offset e poi segmento`() {
        val image = MemoryImage()
        image.setVector(0x21, 0x1234, 0x5678)
        assertEquals(FarPointer(0x1234, 0x5678), image.vector(0x21))
        assertEquals(0x78, image.memory.read8(0x84))
        assertEquals(0x12, image.memory.read8(0x87))
    }
}
