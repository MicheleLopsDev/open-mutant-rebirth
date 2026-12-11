package io.github.michelelopsdev.openmutantrebirth.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameTextTest {
    @Test
    fun `i segni del carattere del gioco diventano quelli veri e tornano indietro`() {
        val gameText = "I;M SCARED@@@ ARMOUR=PLATED"
        assertEquals("I'M SCARED... ARMOUR-PLATED", GameFont.toReadable(gameText))
        assertEquals(gameText, GameFont.toGame(GameFont.toReadable(gameText)))
    }

    @Test
    fun `il carattere ha maiuscole e cifre ma non minuscole ne accenti`() {
        assertTrue("WELCOME TO KRONOX 35:".all { GameFont.canDraw(it) })
        assertFalse(GameFont.canDraw('a'))
        assertFalse(GameFont.canDraw('È'))
    }

    @Test
    fun `il catalogo si scrive e si rilegge uguale`() {
        val catalog = TextCatalog("metal-mutant", 1, "en", listOf(GameString("TEXTE.IO:00a2", "WELCOME TO KRONOX", "dopo: X")))
        assertEquals(catalog, parseTextCatalog(catalog.toJson()))
    }
}
