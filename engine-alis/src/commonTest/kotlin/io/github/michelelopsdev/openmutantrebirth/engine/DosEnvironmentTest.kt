package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class DosEnvironmentTest {
    private val image = MemoryImage().also { DosEnvironment.load(it, Machine()) }

    @Test
    fun `tutti i vettori puntano allo stub e lo stub contiene IRET`() {
        for (number in 0 until 256) assertEquals(FarPointer(0, MemoryLayout.IRET_STUB), image.vector(number))
        assertEquals(0xCF, image.memory.read8(MemoryLayout.IRET_STUB))
    }

    @Test
    fun `il PSP comincia con INT 20h`() {
        assertEquals(0xCD, image.read8(MemoryLayout.PSP_SEGMENT, 0))
        assertEquals(0x20, image.read8(MemoryLayout.PSP_SEGMENT, 1))
    }

    @Test
    fun `la riga di comando vuota è solo un a capo`() {
        assertEquals(0, image.read8(MemoryLayout.PSP_SEGMENT, 0x80))
        assertEquals(0x0D, image.read8(MemoryLayout.PSP_SEGMENT, 0x81))
    }

    @Test
    fun `la riga di comando va nel PSP`() {
        val withOptions = MemoryImage()
        DosEnvironment.load(withOptions, Machine(commandLine = " s".encodeToByteArray()))
        assertEquals(2, withOptions.read8(MemoryLayout.PSP_SEGMENT, 0x80))
        assertEquals('s'.code, withOptions.read8(MemoryLayout.PSP_SEGMENT, 0x82))
        assertEquals(0x0D, withOptions.read8(MemoryLayout.PSP_SEGMENT, 0x83))
    }

    @Test
    fun `i byte del BIOS`() {
        assertEquals(0, image.read8(0x40, 0x49))
        assertEquals(0x98, image.read16(0x40, 0x6C))
        assertEquals(0, image.read16(0x40, 0x6E))
    }

    @Test
    fun `la macchina per ogni display`() {
        assertEquals(DisplayAdapter.VGA, Machine.forDisplay(Machine.DISPLAY_VGA).adapter)
        assertEquals(7, Machine.forDisplay(Machine.DISPLAY_HERCULES).biosVideoMode)
        assertEquals(34, Machine.forDisplay(Machine.DISPLAY_CGA).ticks)
        assertEquals(35, Machine.forDisplay(Machine.DISPLAY_EGA).ticks)
    }
}
