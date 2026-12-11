package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilePatternTest {
    @Test
    fun `asterisco e punto interrogativo come in DOS`() {
        assertTrue(FilePattern.matches("SAVE1.SAV", "*.SAV"))
        assertTrue(FilePattern.matches("SAVE1.SAV", "SAVE?.SAV"))
        assertFalse(FilePattern.matches("SAVE12.SAV", "SAVE?.SAV"))
        assertFalse(FilePattern.matches("SAVE1.DAT", "*.SAV"))
    }

    @Test
    fun `un nome senza caratteri speciali deve essere uguale`() {
        assertTrue(FilePattern.matches("MAIN.IO", "MAIN.IO"))
        assertFalse(FilePattern.matches("MAIN.IO", "main.io"))
    }

    @Test
    fun `insiemi, intervalli e negazione`() {
        assertTrue(FilePattern.matches("A1", "[A-C]1"))
        assertFalse(FilePattern.matches("D1", "[A-C]1"))
        assertTrue(FilePattern.matches("D1", "[!A-C]1"))
        assertTrue(FilePattern.matches("[1", "[1"))
    }
}
