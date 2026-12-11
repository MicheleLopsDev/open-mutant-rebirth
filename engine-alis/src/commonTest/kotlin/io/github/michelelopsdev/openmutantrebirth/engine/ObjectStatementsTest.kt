package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class ObjectStatementsTest {
    // Un oggetto nel segmento 0x2000 (record a bp = 0x100); lo script sta a 0x3000:0000.
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).apply {
        es = 0x2000
        bp = 0x100
        ds = 0x3000
        si = 0
    }

    private fun run(opcode: Int, vararg script: Int) {
        script.forEachIndexed { index, byte -> vm.memory.write8(0x30000 + index, byte) }
        assertEquals(CONTINUE, OpcodeTables.statements[opcode]!!(vm))
    }

    @Test
    fun `0x47 scrive la vista dell'oggetto dallo script`() {
        run(0x47, 0x34, 0x12)
        assertEquals(0x1234, vm.object16(-0x16))
        assertEquals(2, vm.si)
    }

    @Test
    fun `0x62 e 0x64 spengono i bit 0 e 1 dello stato`() {
        vm.setObject8(-0x24, 0xFF)
        run(0x62)
        assertEquals(0xFE, vm.object8(-0x24))
        run(0x64)
        assertEquals(0xFC, vm.object8(-0x24))
    }

    @Test
    fun `0x66 svuota la coda dei messaggi e spegne il bit 7`() {
        vm.setObject16(-0x1C, 0xFFD0)
        vm.setObject16(-0x1E, 0xFFC0)
        vm.setObject8(-0x24, 0x81)
        run(0x66)
        assertEquals(0xFFD0, vm.object16(-0x1E))
        assertEquals(0x01, vm.object8(-0x24))
    }
}
