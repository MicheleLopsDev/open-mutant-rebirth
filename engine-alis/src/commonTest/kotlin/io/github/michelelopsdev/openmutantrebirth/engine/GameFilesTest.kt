package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameFilesTest {
    @Test
    fun `un file scritto in minuscolo si legge in maiuscolo e viceversa`() {
        val files = GameFiles()
        files.write("main.io", byteArrayOf(1, 2, 3))
        assertContentEquals(byteArrayOf(1, 2, 3), files.read("MAIN.IO"))
        assertContentEquals(byteArrayOf(1, 2, 3), files.read("Main.Io"))
        assertTrue(files.has("MAIN.io"))
    }

    @Test
    fun `i nomi sono in maiuscolo e in ordine alfabetico`() {
        val files = GameFiles()
        files.write("sos.fic", byteArrayOf())
        files.write("CAC40.FIC", byteArrayOf())
        assertEquals(listOf("CAC40.FIC", "SOS.FIC"), files.names())
    }

    @Test
    fun `un file che non esiste si legge come null`() {
        assertNull(GameFiles().read("MAIN.IO"))
    }

    @Test
    fun `remove toglie il file`() {
        val files = GameFiles()
        files.write("HIGH", byteArrayOf(9))
        files.remove("high")
        assertFalse(files.has("HIGH"))
    }

    @Test
    fun `la copia non condivide i byte con l'originale`() {
        val original = GameFiles()
        original.write("MAIN.IO", byteArrayOf(1, 2, 3))
        val copy = original.copy()
        copy.read("MAIN.IO")!![0] = 99
        copy.write("NUOVO.IO", byteArrayOf())
        assertEquals(1, original.read("MAIN.IO")!![0])
        assertFalse(original.has("NUOVO.IO"))
    }

    @Test
    fun `cambiare l'array scritto non cambia il file`() {
        val content = byteArrayOf(1, 2, 3)
        val files = GameFiles()
        files.write("MAIN.IO", content)
        content[0] = 99
        assertEquals(1, files.read("MAIN.IO")!![0])
    }
}
