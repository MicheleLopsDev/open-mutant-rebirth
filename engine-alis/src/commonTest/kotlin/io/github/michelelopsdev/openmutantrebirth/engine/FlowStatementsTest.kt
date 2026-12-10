package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class FlowStatementsTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())

    private fun formatted(value: Int): String = FlowStatements.latin1(FlowStatements.formatNumber(vm, value, 0x81))

    @Test
    fun `formatNumber scrive lo zero come una cifra sola`() {
        assertEquals("0", formatted(0))
    }

    @Test
    fun `formatNumber scrive il numero senza zeri a sinistra`() {
        assertEquals("1234", formatted(1234))
    }

    @Test
    fun `formatNumber scrive i numeri negativi con il meno`() {
        assertEquals("-5", formatted(0xFFFB))
    }

    @Test
    fun `formatNumber lascia il testo in memoria terminato da zero`() {
        formatted(42)
        assertEquals("42", FlowStatements.latin1(FlowStatements.cstring(vm.memory, MemoryLayout.ENGINE_BASE + 0x81)))
    }

    @Test
    fun `cstring si ferma allo zero`() {
        val memory = Memory(byteArrayOf(0x41, 0x42, 0, 0x43))
        assertEquals("AB", FlowStatements.latin1(FlowStatements.cstring(memory, 0)))
    }
}
