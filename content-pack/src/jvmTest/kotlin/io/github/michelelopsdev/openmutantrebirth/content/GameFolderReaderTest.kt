package io.github.michelelopsdev.openmutantrebirth.content

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class GameFolderReaderTest {
    @Test
    fun `legge i file della cartella e ignora le sottocartelle`() {
        val folder = createTempDirectory("omr-test").toFile()
        try {
            File(folder, "main.io").writeBytes(byteArrayOf(1))
            File(folder, "SOS.FIC").writeBytes(byteArrayOf(2))
            File(folder, "DISK2").mkdirs()
            File(folder, "DISK2/ALTRO.IO").writeBytes(byteArrayOf(3))

            assertEquals(listOf("MAIN.IO", "SOS.FIC"), readGameFolder(folder).names())
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun `una cartella che non esiste dà nessun file`() {
        assertEquals(emptyList(), readGameFolder(File("non-esiste-davvero")).names())
    }
}
