package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GameTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())
    private val game = Game(vm)

    private fun timerVector(segment: Int, offset: Int) {
        vm.memory.write16(0x20, offset)
        vm.memory.write16(0x22, segment)
    }

    @Test
    fun `un tick esegue il gestore del timer del gioco e conta i frame`() {
        timerVector(MemoryLayout.ENGINE_SEGMENT, Interrupts.TIMER_HANDLER)
        vm.setGlobal8(0x513, 0)
        game.tick()
        assertEquals(1, vm.global8(0x513))
        assertEquals(1, game.ticks)
    }

    @Test
    fun `un tick con il vettore del timer altrove si ferma con NotPortedYet`() {
        timerVector(0x1234, 0x5678)
        assertFailsWith<NotPortedYet> { game.tick() }
    }

    @Test
    fun `lo schermo CGA ha 320 x 200 pixel e 16 colori`() {
        vm.setGlobal8(0x422, 0)
        val screen = game.screen()
        assertEquals(320 * 200, screen.pixels.size)
        assertEquals(48, screen.colours.size)
    }

    @Test
    fun `argb dà a ogni pixel il colore della palette`() {
        val colours = IntArray(48).also { it[3] = 0x12; it[4] = 0x34; it[5] = 0x56 }
        val screen = Screen(byteArrayOf(0, 1), colours)
        assertEquals(listOf(0xFF000000.toInt(), 0xFF123456.toInt()), screen.argb().toList())
    }
}
