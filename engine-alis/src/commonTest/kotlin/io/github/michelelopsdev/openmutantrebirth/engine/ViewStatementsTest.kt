package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class ViewStatementsTest {
    // Il record principale delle viste a es:0x200 nel segmento 0x2000; lo script sta a 0x3000:0000.
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).apply {
        es = 0x2000
        bp = 0x100
        ds = 0x3000
        si = 0
        setGlobal16(ViewStatements.MAIN_RECORD, 0x200)
        setGlobal16(ViewStatements.VIEW_LIST, 0)
    }

    private fun script(vararg bytes: Int) {
        bytes.forEachIndexed { index, byte -> vm.memory.write8(0x30000 + index, byte) }
    }

    private fun viewList(): List<Int> {
        val views = mutableListOf<Int>()
        var view = vm.global16(ViewStatements.VIEW_LIST)
        while (view != 0) {
            views += view
            view = vm.memory.read16(0x20000 + 0x200 + view + 4)
        }
        return views
    }

    @Test
    fun `showView toglie hidden, segna la vista cambiata e la sposta in fondo alla lista`() {
        for (view in listOf(0x10, 0x40, 0x70)) ViewStatements.appendView(vm, view)
        vm.memory.write8(0x20000 + 0x200 + 0x10, 0x41)
        script(0x10, 0x00)
        ViewStatements.showView(vm)
        assertEquals(0x81, vm.memory.read8(0x20000 + 0x200 + 0x10))
        assertEquals(listOf(0x40, 0x70, 0x10), viewList())
    }

    @Test
    fun `unlinkView toglie una vista in mezzo e lascia le altre`() {
        for (view in listOf(0x10, 0x40, 0x70)) ViewStatements.appendView(vm, view)
        ViewStatements.unlinkView(vm, 0x40)
        assertEquals(listOf(0x10, 0x70), viewList())
    }

    @Test
    fun `una palette negativa toglie solo il blocco`() {
        vm.setGlobal8(0x471, 1)
        script(0x38, 0x00, 0xFF, 0x3A) // la costante -1
        ViewStatements.palette(vm)
        assertEquals(0, vm.global8(0x471))
    }

    @Test
    fun `font scrive i cinque valori del carattere`() {
        script(*listOf(1, 2, 3, 4, 5).flatMap { listOf(0x38, 0x00, it, 0x3A) }.toIntArray())
        ViewStatements.font(vm)
        assertEquals(listOf(1, 2, 3, 4, 5), listOf(vm.global16(0x41D), vm.global16(0x415), vm.global8(0x417), vm.global8(0x419), vm.global16(0x41B)))
    }
}
