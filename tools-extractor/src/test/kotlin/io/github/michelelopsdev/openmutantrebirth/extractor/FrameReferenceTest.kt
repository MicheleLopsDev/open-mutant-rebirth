package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNull

class FrameReferenceTest {
    // Come in PassReferenceTest: senza "omr.game.dir" e "omr.reference.dir" in local.properties il test non
    // controlla nulla.
    @Test
    fun `le fini dei frame 0, 1 e 2 sono identiche al riferimento, memoria video compresa`() {
        val (gameFolder, reference) = folders() ?: return
        for ((display, name) in BootReference.DISPLAYS) {
            for (frame in 0 until PassReferenceTest.FRAMES) {
                assertNull(reference.compareEnd(readGameFolder(gameFolder), display, frame), "$name, frame $frame")
            }
        }
    }

    @Test
    fun `i frame 0, 1 e 2 dal nostro avvio sono identici al riferimento, memoria video compresa`() {
        val (gameFolder, reference) = folders() ?: return
        for ((display, name) in BootReference.DISPLAYS) {
            assertNull(reference.compareFrames(readGameFolder(gameFolder), display, PassReferenceTest.FRAMES), name)
        }
    }

    private fun folders(): Pair<File, FrameReference>? {
        val gameFolder = System.getProperty("omr.game.dir")
        val referenceFolder = System.getProperty("omr.reference.dir")
        if (gameFolder == null || referenceFolder == null) {
            println("FrameReferenceTest saltato: mancano omr.game.dir o omr.reference.dir in local.properties")
            return null
        }
        return Pair(File(gameFolder), FrameReference(File(referenceFolder)))
    }
}
