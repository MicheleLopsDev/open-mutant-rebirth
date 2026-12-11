package io.github.michelelopsdev.openmutantrebirth.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.ui.GameScreen
import io.github.michelelopsdev.openmutantrebirth.ui.GameView
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

// Le schermate della finestra (il gioco a 960 x 600, la scala 3, sotto la barra) salvate nella cartella build del progetto.
@OptIn(ExperimentalTestApi::class)
class GameWindowTest {
    private val buildFolder = File(System.getProperty("omr.build.dir") ?: "build")

    @Test
    fun `la finestra fa girare il gioco installato senza fermarsi`() {
        val gameFolder = System.getProperty("omr.game.dir") ?: return println("GameWindowTest saltato: manca omr.game.dir")
        runDesktopComposeUiTest(width = 960, height = 640) {
            setContent { GameScreen(readGameFolder(File(gameFolder))) }
            // Dall'introduzione fino al menu non manca più nessuna istruzione: dopo 30 secondi il gioco gira ancora.
            val start = System.currentTimeMillis()
            waitUntil(timeoutMillis = 40_000) { System.currentTimeMillis() - start > 30_000 }
            assertEquals(0, onAllNodesWithText("Fermo", substring = true).fetchSemanticsNodes().size)
            save(onRoot().captureToImage().toAwtImage(), "screenshot-sessione-8-vga.png")
            // La pausa ferma il gioco e lo dice; con un'altra scheda video il gioco riparte da capo.
            onNodeWithText("Pausa").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("In pausa").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Riprendi").performClick()
            onNodeWithText("EGA").performClick()
            val restart = System.currentTimeMillis()
            waitUntil(timeoutMillis = 20_000) { System.currentTimeMillis() - restart > 12_000 }
            assertEquals(0, onAllNodesWithText("Fermo", substring = true).fetchSemanticsNodes().size)
            save(onRoot().captureToImage().toAwtImage(), "screenshot-sessione-8-ega.png")
        }
    }

    // I tasti a schermo di Android, in una finestra larga come il razr in orizzontale: nelle bande ai lati del gioco.
    @Test
    fun `i tasti a schermo si aprono, si spengono e stanno ai lati del gioco`() {
        val gameFolder = System.getProperty("omr.game.dir") ?: return println("GameWindowTest saltato: manca omr.game.dir")
        runDesktopComposeUiTest(width = 1100, height = 450) {
            setContent { GameScreen(readGameFolder(File(gameFolder)), touchControls = true) }
            val start = System.currentTimeMillis()
            waitUntil(timeoutMillis = 15_000) { System.currentTimeMillis() - start > 8_000 }
            save(onRoot().captureToImage().toAwtImage(), "screenshot-sessione-19c-tasti.png")
            onNodeWithText("Tasti").performClick()
            waitForIdle()
            save(onRoot().captureToImage().toAwtImage(), "screenshot-sessione-19c-menu.png")
            onNodeWithText("Sposta").performClick()
            onNodeWithText("Blocca").performClick()
            // La barra si è nascosta da sola: toccando in alto torna.
            onNodeWithText("▾").performClick()
            waitForIdle()
            save(onRoot().captureToImage().toAwtImage(), "screenshot-sessione-19c-barra.png")
            onNodeWithText("Tasti a schermo: sì").performClick()
            waitForIdle()
            assertEquals(0, onAllNodesWithText("Spazio").fetchSemanticsNodes().size)
        }
    }

    // Un frame già disegnato, salvato prima da tools-extractor --reference-screenshot (320 x 200 ingrandito 3 volte).
    @Test
    fun `un frame disegnato si vede a pixel nitidi e scala intera`() {
        val reference = File(buildFolder, "riferimento-5-99.png")
        if (!reference.isFile) return println("GameWindowTest saltato: manca ${reference.path}")
        val small = shrink(ImageIO.read(reference), 3)
        runDesktopComposeUiTest(width = 960, height = 600) {
            setContent { GameView(small.toComposeImageBitmap(), null) }
            waitForIdle()
            val shown = onRoot().captureToImage().toAwtImage()
            save(shown, "screenshot-sessione-5-frame-99.png")
            // Ogni pixel del gioco diventa un quadrato 3 x 3 dello stesso colore.
            for (y in 0 until 200 step 7) {
                for (x in 0 until 320 step 5) {
                    assertEquals(small.getRGB(x, y), shown.getRGB(3 * x + 2, 3 * y + 2), "pixel $x, $y")
                }
            }
        }
    }

    private fun shrink(image: BufferedImage, scale: Int): BufferedImage {
        val result = BufferedImage(image.width / scale, image.height / scale, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until result.height) for (x in 0 until result.width) result.setRGB(x, y, image.getRGB(x * scale, y * scale))
        return result
    }

    private fun save(image: BufferedImage, name: String) {
        buildFolder.mkdirs()
        ImageIO.write(image, "png", File(buildFolder, name))
    }
}
