package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class KeysTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())

    @Test
    fun `parseKeys preme il tasto al frame e lo rilascia dopo la durata`() {
        val events = parseKeys("10:0x1c:3, 5:57:2")
        assertEquals(
            listOf(KeyEvent(5, 57, true), KeyEvent(7, 57, false), KeyEvent(10, 0x1C, true), KeyEvent(13, 0x1C, false)),
            events,
        )
    }

    @Test
    fun `Shift acceso finche resta premuto`() {
        vm.memory.write8(0x417, 0)
        Interrupts.biosKeyboard(vm, 0x2A, down = true)
        assertEquals(0x02, vm.memory.read8(0x417))
        Interrupts.biosKeyboard(vm, 0x2A, down = false)
        assertEquals(0, vm.memory.read8(0x417))
    }

    @Test
    fun `Bloc Maiusc cambia a ogni pressione e non al rilascio`() {
        vm.memory.write8(0x417, 0)
        Interrupts.biosKeyboard(vm, 0x3A, down = true)
        Interrupts.biosKeyboard(vm, 0x3A, down = false)
        assertEquals(0x40, vm.memory.read8(0x417))
        Interrupts.biosKeyboard(vm, 0x3A, down = true)
        assertEquals(0, vm.memory.read8(0x417))
    }
}
