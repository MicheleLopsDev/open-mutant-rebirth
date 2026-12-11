package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FrameEndTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).apply {
        setGlobal16(0x461, NODE_SEGMENT)
        setGlobal8(0x64C, 0)
    }
    private val frame = FrameEnd.Frame(vm)

    private fun node(offset: Int, depth: Int, priority: Int = 0, slot: Int = 0, state: Int = 0): Int {
        frame.setNode8(offset, 0, state)
        frame.setNode8(offset, 1, slot)
        frame.setNode16(offset, 0x10, depth)
        frame.setNode8(offset, 0x20, priority)
        return offset
    }

    private fun link(vararg nodes: Int) {
        for (index in 0 until nodes.size - 1) frame.setNode16(nodes[index], 6, nodes[index + 1])
        frame.setNode16(nodes.last(), 6, 0)
    }

    private fun list(head: Int): List<Int> {
        val nodes = mutableListOf<Int>()
        var node = frame.node16(head, 6)
        while (node != 0) {
            nodes += node
            node = frame.node16(node, 6)
        }
        return nodes
    }

    @Test
    fun `insert mette prima i nodi più lontani`() {
        val far = node(0x200, depth = 10)
        val near = node(0x300, depth = 5)
        link(HEAD, far, near)
        val middle = node(0x400, depth = 7)
        FrameEnd.insert(frame, middle, HEAD)
        assertEquals(listOf(far, middle, near), list(HEAD))
    }

    @Test
    fun `insert a parità di profondità ordina per priorità e poi per posto`() {
        val low = node(0x200, depth = 5, priority = 0)
        val high = node(0x300, depth = 5, priority = 2, slot = 1)
        link(HEAD, high, low)
        val sameHighBiggerSlot = node(0x400, depth = 5, priority = 2, slot = 3)
        FrameEnd.insert(frame, sameHighBiggerSlot, HEAD)
        assertEquals(listOf(sameHighBiggerSlot, high, low), list(HEAD))
    }

    @Test
    fun `insert mette un nodo nuovo prima di uno uguale e un nodo cambiato dopo`() {
        val existing = node(0x200, depth = 5)
        link(HEAD, existing)
        val changed = node(0x300, depth = 5, state = 2)
        FrameEnd.insert(frame, changed, HEAD)
        assertEquals(listOf(existing, changed), list(HEAD))
        val new = node(0x400, depth = 5, state = 0xFF)
        FrameEnd.insert(frame, new, HEAD)
        assertEquals(listOf(new, existing, changed), list(HEAD))
        assertEquals(0, frame.node8(new, 0))
    }

    @Test
    fun `shift32 estende il segno della parola prima di spostarla`() {
        assertEquals(0xFFFFFFF0L, FrameEnd.shift32(0xFFFF, 4))
        assertEquals(0x10L, FrameEnd.shift32(1, 4))
        assertEquals(0L, FrameEnd.shift32(1, 32))
    }

    @Test
    fun `divide32 tronca verso zero e lancia un errore se il quoziente non sta in 16 bit`() {
        assertEquals(unsigned16(-3), FrameEnd.divide32(0xFFFFFFF9L, 2))
        assertEquals(3, FrameEnd.divide32(7, 2))
        assertFailsWith<ArithmeticException> { FrameEnd.divide32(0x10000L, 1) }
        assertFailsWith<ArithmeticException> { FrameEnd.divide32(1, 0) }
    }

    companion object {
        const val NODE_SEGMENT = 0x3000
        const val HEAD = 0x100
    }
}
