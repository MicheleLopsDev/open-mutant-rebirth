package io.github.michelelopsdev.openmutantrebirth.content

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

// I file del gioco non sono nel repository: la cartella si indica in local.properties con "omr.game.dir".
// Senza quella riga il test non controlla nulla e lo dice nel log.
class MetalMutantCopyTest {
    @Test
    fun `la copia del maintainer è riconosciuta`() {
        val path = System.getProperty("omr.game.dir")
        if (path == null) {
            println("MetalMutantCopyTest saltato: manca omr.game.dir in local.properties")
            return
        }
        val files = readGameFolder(File(path))
        assertEquals(VerificationResult.Recognized, GameVerifier(loadSupportedGame()).verify(files))
    }
}
