package io.github.michelelopsdev.openmutantrebirth.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SupportedGameTest {
    @Test
    fun `supported-game json ha 34 file da controllare`() {
        val game = loadSupportedGame()
        assertEquals("metal-mutant", game.id)
        assertEquals(34, game.checkedFiles.size)
        assertEquals(33, game.checkedFiles.count { it.name.endsWith(".IO") })
        assertTrue(game.checkedFiles.any { it.name == "CAC40.FIC" })
        assertTrue(game.checkedFiles.any { it.name == "MAIN.IO" })
    }

    @Test
    fun `SOS FIC è richiesto ma senza controllo dell'impronta`() {
        val game = loadSupportedGame()
        assertEquals(listOf("SOS.FIC"), game.uncheckedFiles)
        assertTrue(game.checkedFiles.none { it.name == "SOS.FIC" })
        assertTrue("SOS.FIC" in game.requiredFileNames())
    }

    @Test
    fun `legge un gioco scritto in JSON`() {
        val json = """
            {"id": "prova", "title": "Prova", "platform": "MS-DOS", "language": "en", "version": 1,
             "checkedFiles": [{"name": "MAIN.IO", "size": 3, "sha256": "aa"}], "uncheckedFiles": []}
        """
        val game = parseSupportedGame(json)
        assertEquals("prova", game.id)
        assertEquals(3, game.checkedFiles.single().size)
    }
}
