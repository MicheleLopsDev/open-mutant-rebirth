package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class RenderTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())
    private val memory = vm.memory
    private val video = EgaVideo()

    private fun pixel(page: Int, x: Int, y: Int): Int = video.pixels[page * 8 + 320 * y + x].toInt()

    @Test
    fun `follow aggiunge il puntatore a 32 bit e normalizza l'offset`() {
        memory.write16(0x40005, 0x1234) // a 4000:0005, parte bassa
        memory.write16(0x40007, 0x0100) // parte alta, che il motore legge con i byte scambiati
        val pointer = EgaRender.follow(memory, 0x4000, 5)
        assertEquals(0x4000 + (0x0001 shl 4) + (0x1239 shr 4), pointer.segment)
        assertEquals(0x1239 and 0xF, pointer.offset)
    }

    @Test
    fun `un riempimento colora solo i pixel tra le maschere dei bordi`() {
        val nodeSegment = 0x3000
        val node = 0x100
        vm.setGlobal16(0x461, nodeSegment)
        val nodeAddress = nodeSegment * 16 + node
        memory.write16(nodeAddress + 8, 0) // la voce dell'elenco a 4000:0000
        memory.write16(nodeAddress + 0xA, 0x4000)
        memory.write16(nodeAddress + 0xC, 3) // x
        memory.write16(nodeAddress + 0xE, 0) // y
        memory.write8(nodeAddress + 0x22, 0)
        memory.write16(0x40000, 0x10) // la voce punta al record a 4000:0010
        memory.write16(0x40002, 0)
        memory.write8(0x40010, 1) // riempimento
        memory.write8(0x40011, 5) // colore
        memory.write16(0x40012, 9) // larghezza - 1
        memory.write16(0x40014, 1) // altezza - 1
        for ((offset, value) in listOf(0x4BD to 0, 0x4BF to 0, 0x4C1 to 319, 0x4C3 to 199)) vm.setGlobal16(offset, value)
        vm.setGlobal16(0x403, EgaVideo.PAGE_WORK)
        EgaRender.drawAt(vm, video, node)
        for (y in 0..1) {
            assertEquals(0, pixel(EgaVideo.PAGE_WORK, 2, y))
            for (x in 3..12) assertEquals(5, pixel(EgaVideo.PAGE_WORK, x, y), "pixel $x, $y")
            assertEquals(0, pixel(EgaVideo.PAGE_WORK, 13, y))
        }
        assertEquals(0, pixel(EgaVideo.PAGE_WORK, 3, 2))
    }

    private fun copyOnePixel(vga: Boolean): Int {
        video.pixels[EgaVideo.PAGE_WORK * 8] = 3
        vm.setGlobal8(0x423, if (vga) 1 else 0)
        for ((offset, value) in listOf(0x497 to 0, 0x499 to 0, 0x49B to 7, 0x49D to 0)) vm.setGlobal16(offset, value)
        EgaRender.copyToScreen(vm, video)
        return pixel(EgaVideo.PAGE_DISPLAY, 0, 0)
    }

    @Test
    fun `la copia sullo schermo applica lo XOR 0x0d su EGA e nessuno su VGA`() {
        assertEquals(3 xor 0x0D, copyOnePixel(vga = false))
        assertEquals(3, copyOnePixel(vga = true))
    }

    @Test
    fun `l'indirizzo CGA di un pixel alterna le righe pari e dispari a 0x2000`() {
        assertEquals(0, CgaRender.rowOffset(0, 0))
        assertEquals(0x2000, CgaRender.rowOffset(0, 1))
        assertEquals(80 + 1, CgaRender.rowOffset(4, 2))
        assertEquals(0x2000 + 80, CgaRender.rowOffset(0, 3))
    }

    @Test
    fun `un colore VGA di livello 7 vale 56 su 63 nel DAC, non il bianco pieno`() {
        assertContentEquals(intArrayOf(227, 227, 227), Palette.vgaRgb(7, 0x77))
    }

    @Test
    fun `l'attributo EGA della parola 0x420 è il marrone`() {
        val table = 0xF000
        memory.write8(MemoryLayout.ENGINE_BASE + table, 0x04)
        memory.write8(MemoryLayout.ENGINE_BASE + table + 1, 0x20)
        assertEquals(6, Palette.egaAttributes(memory, table)[0])
        assertContentEquals(intArrayOf(0xAA, 0x55, 0), Palette.egaRgb(6))
    }
}
