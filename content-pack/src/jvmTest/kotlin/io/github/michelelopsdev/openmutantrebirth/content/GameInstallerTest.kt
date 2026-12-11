package io.github.michelelopsdev.openmutantrebirth.content

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GameInstallerTest {
    private val dataFolder = createTempDirectory("omr-test").toFile()
    private val installer = GameInstaller(dataFolder.path, testGame)

    @AfterTest
    fun deleteDataFolder() {
        dataFolder.deleteRecursively()
    }

    @Test
    fun `all'inizio il gioco non è installato`() {
        assertFalse(installer.isInstalled())
    }

    @Test
    fun `installa i file richiesti e scrive game properties`() {
        val files = testGameFiles()
        files.write("METAL.EXE", byteArrayOf(0))

        assertEquals(VerificationResult.Recognized, installer.install(files))

        assertTrue(installer.isInstalled())
        val gameFolder = File(installer.gameFolder)
        assertEquals(listOf("CAC40.FIC", "MAIN.IO", "SOS.FIC", "game.properties"), gameFolder.list()!!.sorted())
        assertContentEquals(byteArrayOf(1, 2, 3), File(gameFolder, "MAIN.IO").readBytes())
        val properties = readSettings("${installer.gameFolder}/game.properties")
        assertEquals("prova", properties["id"])
        assertEquals("1", properties["version"])
        assertEquals(today(), properties["installedOn"])
    }

    @Test
    fun `non copia nulla se la verifica fallisce`() {
        val files = testGameFiles()
        files.write("CAC40.FIC", byteArrayOf(9, 9))

        assertIs<VerificationResult.DifferentFiles>(installer.install(files))

        assertFalse(installer.isInstalled())
        assertFalse(File(installer.gameFolder).exists())
    }

    @Test
    fun `una nuova importazione sbagliata non tocca il gioco già installato`() {
        installer.install(testGameFiles())
        val broken = testGameFiles()
        broken.remove("MAIN.IO")

        assertIs<VerificationResult.MissingFiles>(installer.install(broken))

        assertTrue(installer.isInstalled())
        assertContentEquals(byteArrayOf(1, 2, 3), File(installer.gameFolder, "MAIN.IO").readBytes())
    }

    @Test
    fun `installedFiles rilegge i file del gioco installato`() {
        installer.install(testGameFiles())

        val files = installer.installedFiles()

        assertEquals(listOf("CAC40.FIC", "MAIN.IO", "SOS.FIC"), files.names())
        assertContentEquals(byteArrayOf(1, 2, 3), files.read("MAIN.IO"))
    }

    @Test
    fun `readFile restituisce null se il file non c'è`() {
        assertEquals(null, readFile("${dataFolder.path}/manca.bin"))
    }

    @Test
    fun `un file scritto dal gioco sta tra i salvataggi e si ritrova al posto di quello installato`() {
        installer.install(testGameFiles())
        installer.saveFile("sos.fic", byteArrayOf(9, 9))

        assertContentEquals(byteArrayOf(9, 9), installer.installedFiles().read("SOS.FIC"))
        assertTrue(File(installer.savesFolder, "SOS.FIC").isFile)
        assertFalse(File(installer.gameFolder, "SOS.FIC").readBytes().contentEquals(byteArrayOf(9, 9)))

        installer.saveFile("SOS.FIC", null)
        assertFalse(File(installer.savesFolder, "SOS.FIC").exists())
    }
}
