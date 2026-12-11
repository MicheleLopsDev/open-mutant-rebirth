package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class EscapeKeyTest {
    // Nel menu Esc mette in pausa: uno script aspetta in un ciclo, dentro la passata, un tasto diverso da Esc. Con i
    // tasti consegnati mentre lo script legge la tastiera, come fa la finestra, Invio fa finire il frame.
    @Test
    fun `dopo Esc un altro tasto arriva mentre lo script lo aspetta e il frame finisce`() {
        val gameFolder = System.getProperty("omr.game.dir") ?: return println("EscapeKeyTest saltato: manca omr.game.dir")
        val game = Game.start(readGameFolder(File(gameFolder)), Machine.DISPLAY_VGA)
        repeat(1300) { game.step() }
        game.key(0x01, down = true)
        var reads = 0
        game.vm.beforeKeyRead = {
            reads += 1
            if (reads == 10) game.key(0x01, down = false)
            if (reads == 20) game.key(0x1C, down = true)
            if (reads == 30) game.key(0x1C, down = false)
            check(reads < 100_000) { "il frame non finisce" }
        }
        game.step()
        assertTrue(reads >= 20, "lo script ha letto la tastiera $reads volte")
    }
}
