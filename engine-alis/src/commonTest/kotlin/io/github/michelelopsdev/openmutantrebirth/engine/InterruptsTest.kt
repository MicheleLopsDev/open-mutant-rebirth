package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class InterruptsTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())

    @Test
    fun `keyEvent segna il tasto premuto e lo traduce con la tabella`() {
        val scancodeOfA = 0x1E
        Interrupts.keyEvent(vm, scancodeOfA, down = true)
        assertEquals(1, vm.global8(Interrupts.HELD_KEYS + scancodeOfA - 1))
        assertEquals(vm.global8(Interrupts.KEY_TABLE + scancodeOfA - 1), vm.global8(Interrupts.LAST_KEY))
    }

    @Test
    fun `keyEvent al rilascio azzera il tasto`() {
        Interrupts.keyEvent(vm, 0x1E, down = true)
        Interrupts.keyEvent(vm, 0x1E, down = false)
        assertEquals(0, vm.global8(Interrupts.HELD_KEYS + 0x1E - 1))
        assertEquals(0, vm.global8(Interrupts.LAST_KEY))
    }

    @Test
    fun `biosTimer riparte da zero dopo 24 ore e alza il flag di mezzanotte`() {
        vm.memory.write16(0x46C, (Interrupts.DAY_TICKS - 1) and 0xFFFF)
        vm.memory.write16(0x46E, (Interrupts.DAY_TICKS - 1) shr 16)
        Interrupts.biosTimer(vm)
        assertEquals(0, vm.memory.read16(0x46C))
        assertEquals(0, vm.memory.read16(0x46E))
        assertEquals(1, vm.memory.read8(0x470))
    }

    @Test
    fun `il gestore del timer conta i frame e si ferma a 0xff`() {
        vm.setGlobal8(0x513, 0xFE)
        Interrupts.timerTick(vm)
        assertEquals(0xFF, vm.global8(0x513))
        Interrupts.timerTick(vm)
        assertEquals(0xFF, vm.global8(0x513))
    }
}
