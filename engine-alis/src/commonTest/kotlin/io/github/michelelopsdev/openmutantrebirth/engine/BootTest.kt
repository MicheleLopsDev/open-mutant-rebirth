package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BootTest {
    @Test
    fun `menuKey rifiuta un display che il menu non può dare`() {
        assertFailsWith<IllegalArgumentException> { Boot.menuKey(Machine.DISPLAY_VGA, Machine()) }
    }

    @Test
    fun `menuKey sceglie EGA con F10 su una VGA`() {
        assertEquals(Boot.SCAN_F10, Boot.menuKey(Machine.DISPLAY_EGA, Machine(adapter = DisplayAdapter.VGA)))
    }

    @Test
    fun `senza MAIN IO l'avvio finisce con l'errore fatale 1`() {
        val files = GameFiles().also { it.write("BLANCPC.IO", ByteArray(0x834)) }
        val error = assertFailsWith<FatalError> { Boot.bootVm(files) }
        assertEquals(1, error.code)
    }
}
