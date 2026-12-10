package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

// Istruzioni di flusso e scheduler su un oggetto finto: record a 4000:0100, script a 3000:0000.
class ScriptTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).also {
        it.es = 0x4000
        it.bp = 0x100
    }

    private fun script(vararg code: Int) {
        code.forEachIndexed { index, byte -> vm.memory.write8(0x30000 + index, byte) }
        vm.ds = 0x3000
        vm.si = 0
    }

    @Test
    fun `un salto con offset negativo torna indietro nello script`() {
        script(0x00, 0x08, 0xFC)
        vm.si = 1
        vm.runStatement()
        assertEquals(-1 and 0xFFFF, vm.si)
    }

    @Test
    fun `un'assegnazione scrive nella variabile dell'oggetto`() {
        // 0x1e: valore imm8 42, destinazione 0x08 (parola dell'oggetto) all'offset 0x10.
        script(0x1E, 0x00, 42, 0x08, 0x10, 0x00)
        vm.runStatement()
        assertEquals(42, vm.object16(0x10))
    }

    @Test
    fun `switch ordinato trova la chiave`() {
        // valore 2; 1+1 coppie (chiave, offset) da 3000:0004: (1, +0x10), (2, +0x20); la tabella finisce a 0x0c.
        script(0x2E, 0x00, 2, 1, 0x01, 0x00, 0x10, 0x00, 0x02, 0x00, 0x20, 0x00)
        vm.runStatement()
        assertEquals(0x0C + 0x20, vm.si)
    }

    @Test
    fun `switch ordinato senza la chiave va oltre la tabella`() {
        script(0x2E, 0x00, 5, 1, 0x01, 0x00, 0x10, 0x00, 0x02, 0x00, 0x20, 0x00)
        vm.runStatement()
        assertEquals(0x0C, vm.si)
    }

    @Test
    fun `un oggetto inattivo non esegue il suo script`() {
        vm.setObject8(-0x24, 0)
        vm.setObject8(-4, 0)
        vm.setObject8(-1, 1)
        Scheduler.objectTurn(vm)
        assertEquals(1, vm.object8(-1))
    }
}
