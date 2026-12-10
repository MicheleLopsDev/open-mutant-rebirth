package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class ExpressionsTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())

    // Mette i byte dell'espressione a 3000:0000 e la valuta.
    private fun evaluate(vararg code: Int): Int {
        code.forEachIndexed { index, byte -> vm.memory.write8(0x30000 + index, byte) }
        vm.ds = 0x3000
        vm.si = 0
        vm.evaluate()
        return vm.dx
    }

    @Test
    fun `la divisione con segno tronca verso lo zero e il resto ha il segno del dividendo`() {
        assertEquals(Pair(-3, -1), Expressions.signedDivide(-7L and 0xFFFFFFFFL, 2))
    }

    @Test
    fun `un quoziente troppo grande dimezza il dividendo due volte come il gestore 0x7731`() {
        // 0x40000 / 2 = 0x20000 non sta in 16 bit; 0x10000 / 2 neanche; 0x4000 / 2 sì.
        assertEquals(Pair(0x2000, 0), Expressions.signedDivide(0x40000L, 2))
    }

    @Test
    fun `una divisione per zero divide per 1 come l'originale`() {
        // (7 / 0): imm8 7, operatore 0x5c con l'operando destro imm8 0, fine 0x3a dentro un gruppo 0x38.
        assertEquals(7, evaluate(0x38, 0x00, 7, 0x5C, 0x00, 0, 0x3A))
    }

    @Test
    fun `la somma di due costanti in un gruppo`() {
        assertEquals(12, evaluate(0x38, 0x00, 5, 0x56, 0x00, 7, 0x3A))
    }

    @Test
    fun `random segue il generatore dell'originale`() {
        vm.setGlobal16(0x4C9, 1)
        vm.dx = 0x100
        Expressions.random(vm)
        val seed = (1 * 0x7AB7 + 0xF881) and 0xFFFF
        assertEquals(seed, vm.global16(0x4C9))
        assertEquals((seed * 0x100) shr 16, vm.dx)
    }
}
