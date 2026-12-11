package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DisplayNodesTest {
    // Un oggetto nel segmento 0x2000 (record a bp = 0x100) con la vista 0x10; il record della vista sta a
    // cs:[0x473] + 0x10 = 0x210; il suo nodo della finestra è 0x300. Nodi liberi da 0x400 in su.
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).apply {
        es = 0x2000
        bp = 0x100
        setGlobal16(ViewStatements.POOL + 2, 0x3000)
        setGlobal16(ViewStatements.MAIN_RECORD, 0x200)
        setObject16(-0x16, VIEW)
        setObject16(-0x18, 0)
        memory.write16(es * 16 + 0x200 + VIEW + 2, WINDOW)
        setGlobal16(ViewStatements.FREE, 0x400)
        for (node in listOf(0x400, 0x440, 0x480)) memory.write16(0x30000 + node + 4, if (node == 0x480) 0 else node + 0x40)
        setGlobal8(DisplayNodes.IMMEDIATE, 0)
    }

    private fun viewList(): List<Int> {
        val nodes = mutableListOf<Int>()
        var node = DisplayNodes.node16(vm, WINDOW, 6)
        while (node != 0) {
            nodes += node
            node = DisplayNodes.node16(vm, node, 6)
        }
        return nodes
    }

    private fun allocate(slot: Int): Int {
        vm.setGlobal8(DisplayNodes.SLOT, slot)
        val search = DisplayNodes.findSlot(vm)
        return DisplayNodes.allocateNode(vm, search.previous, search.node)
    }

    @Test
    fun `allocateNode prende un nodo libero e lo mette nuovo in testa alla lista della vista`() {
        val node = allocate(slot = 1)
        assertEquals(0x400, node)
        assertEquals(0x440, vm.global16(ViewStatements.FREE))
        assertEquals(0xFF, DisplayNodes.node8(vm, node, 0))
        assertEquals(VIEW, DisplayNodes.node16(vm, node, 2))
        assertEquals(listOf(node), viewList())
        assertEquals(node, vm.object16(-0x18))
    }

    @Test
    fun `findSlot tiene la lista dell'oggetto ordinata per posto decrescente`() {
        val low = allocate(slot = 1)
        val high = allocate(slot = 5)
        assertEquals(high, vm.object16(-0x18))
        assertEquals(low, DisplayNodes.node16(vm, high, 4))
        vm.setGlobal8(DisplayNodes.SLOT, 1)
        val search = DisplayNodes.findSlot(vm)
        assertTrue(search.found)
        assertEquals(high, search.previous)
        assertEquals(low, search.node)
    }

    @Test
    fun `un nodo già disegnato si toglie alla fine del frame, uno nuovo subito`() {
        val drawn = allocate(slot = 1)
        DisplayNodes.setNode8(vm, drawn, 0, 0)
        DisplayNodes.removeNode(vm, 0, drawn)
        assertEquals(1, DisplayNodes.node8(vm, drawn, 0))
        assertEquals(listOf(drawn), viewList())

        val new = allocate(slot = 2)
        DisplayNodes.removeNode(vm, 0, new)
        assertEquals(new, vm.global16(ViewStatements.FREE))
        assertFalse(new in viewList())
        assertEquals(0, vm.object16(-0x18))
    }

    companion object {
        const val VIEW = 0x10
        const val WINDOW = 0x300
    }
}
