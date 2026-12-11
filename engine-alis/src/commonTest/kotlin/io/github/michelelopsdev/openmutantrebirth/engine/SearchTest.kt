package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchTest {
    // Due oggetti nel segmento 0x2000: quello corrente (handle 0, record 0x100) e un altro (handle 6, record 0x200).
    // Le due classi sono lo stesso file a 0x4000:0000 con una sola scatola: angolo (-2, -2, -2), dimensioni 4, maschera 1.
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).apply {
        es = 0x2000
        bp = 0x100
    }

    private fun prepare(otherX: Int) {
        val table = 0x2000
        vm.setGlobal16(0x449, table)
        vm.setGlobal16(table, 0x100)
        vm.setGlobal16(table + 4, 6)
        vm.setGlobal16(table + 6, 0x200)
        vm.setGlobal16(table + 10, 0)
        for (record in listOf(0x100, 0x200)) {
            fun write16(offset: Int, value: Int) = vm.memory.write16(0x20000 + record + offset, value)
            write16(-0x12, 0x4000)
            write16(-0x14, 0)
            write16(-0x1A, 0) // scatola 0
            write16(6, 0) // stesso piano
        }
        vm.memory.write16(0x20200, otherX)
        vm.memory.write16(0x40000 + 0xE, 0x20) // parte grafica a 0x4000:0x20
        vm.memory.write16(0x40020 + 6, 0x10) // tabella delle scatole a 0x4003:0000
        vm.memory.write16(0x40030, 2) // la scatola 0 è a +2
        vm.memory.write16(0x40032, 0x0000) // tipo 0
        vm.memory.write16(0x40034, 0x0001) // maschera
        listOf(0xFE, 0xFE, 0xFE, 4, 4, 4).forEachIndexed { k, byte -> vm.memory.write8(0x40036 + k, byte) }
        listOf(0x4E5, 0x4E7, 0x4E9).forEach { vm.setGlobal16(it, 0) }
        vm.setGlobal8(0x4EB, 0)
        vm.setGlobal16(0x4ED, 0)
        vm.setGlobal16(0x4EF, 1)
        vm.setGlobal8(0x50F, 0)
    }

    @Test
    fun `la ricerca trova l'oggetto la cui scatola tocca quella propria`() {
        prepare(otherX = 3)
        Search.collisionSearch(vm)
        assertEquals(6, vm.global16(Search.RESULTS))
        assertEquals(0xFFFF, vm.global16(Search.RESULTS + 2))
    }

    @Test
    fun `la ricerca non trova un oggetto lontano`() {
        prepare(otherX = 10)
        Search.collisionSearch(vm)
        assertEquals(0xFFFF, vm.global16(Search.RESULTS))
    }

    @Test
    fun `senza bit della maschera in comune non c'è collisione`() {
        prepare(otherX = 3)
        vm.setGlobal16(0x4EF, 2)
        Search.collisionSearch(vm)
        assertEquals(0xFFFF, vm.global16(Search.RESULTS))
    }
}
