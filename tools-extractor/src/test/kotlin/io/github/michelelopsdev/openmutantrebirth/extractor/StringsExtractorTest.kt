package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.GameFont
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import java.io.File
import java.io.StringWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StringsExtractorTest {
    // Le stesse 262 scritte trovate con il motore di riferimento (260 in TEXTE.IO, 2 in CONSOLE.IO).
    @Test
    fun `dalle classi del testo escono le scritte del pannello`() {
        val gameFolder = System.getProperty("omr.game.dir") ?: return println("StringsExtractorTest saltato: manca omr.game.dir")
        val strings = extractStrings(readGameFolder(File(gameFolder)))
        assertEquals(262, strings.size)
        assertEquals(260, strings.count { it.address.startsWith("TEXTE.IO:") })
        val texts = strings.map { it.text }
        assertTrue("WELCOME TO KRONOX" in texts)
        assertTrue("POWER" in texts)
        assertTrue(strings.all { string -> string.text.all { GameFont.canDraw(it) } })

        val sheet = StringWriter().also { writeSheet(strings, it) }.toString()
        assertTrue(sheet.startsWith("indirizzo,tipo,oggetto,inglese,contesto,bozza,traduzione"))
        assertTrue("I'M SCARED..." in sheet)
    }
}
