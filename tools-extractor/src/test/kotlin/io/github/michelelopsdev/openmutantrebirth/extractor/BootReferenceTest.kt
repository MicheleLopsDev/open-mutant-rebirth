package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import java.io.File
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BootReferenceTest {
    @Test
    fun `legge i registri dal JSON del riferimento`() {
        val file = createTempFile(suffix = ".json")
        file.writeText("""{"es":7900,"ds":4160,"si":59232,"bx":0,"bp":0}""")
        assertEquals(BootRegisters(7900, 4160, 59232, 0, 0), BootReference.readRegisters(file.toFile()))
        file.toFile().delete()
    }

    // File del gioco e immagini del riferimento non sono nel repository: le cartelle si indicano in
    // local.properties con "omr.game.dir" e "omr.reference.dir". Senza quelle righe il test non controlla nulla.
    @Test
    fun `l'avvio EGA, CGA e VGA è identico al riferimento`() {
        val gameFolder = System.getProperty("omr.game.dir")
        val referenceFolder = System.getProperty("omr.reference.dir")
        if (gameFolder == null || referenceFolder == null) {
            println("BootReferenceTest saltato: mancano omr.game.dir o omr.reference.dir in local.properties")
            return
        }
        val reference = BootReference(File(referenceFolder))
        for ((display, name) in BootReference.DISPLAYS) {
            val files = readGameFolder(File(gameFolder))
            assertNull(reference.compare(files, display), "Avvio $name")
        }
    }
}
