package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LifeStatementsTest {
    private val files = GameFiles().also { it.write("MAIN.IO", byteArrayOf(1, 2, 3)) }

    @Test
    fun `Dos trova i file senza distinzione di maiuscole`() {
        val dos = Dos(files)
        assertNotNull(dos.open("main.io"))
        assertNotNull(dos.open("C:\\MAIN.IO"))
    }

    @Test
    fun `Dos dà null per un file che manca`() {
        assertNull(Dos(files).open("LEVEL1.IO"))
    }

    @Test
    fun `farAdd porta il riporto dell'offset nel segmento`() {
        assertEquals(FarPointer(0x2001, 0), LifeStatements.farAdd(0x1000, 0xFFF0, 0x20, 0))
    }

    @Test
    fun `farAdd conta la parola alta a blocchi di 64 KB`() {
        assertEquals(FarPointer(0x2000, 5), LifeStatements.farAdd(0x1000, 5, 0, 0x0001))
    }

    @Test
    fun `Dos entra solo nella radice, l'unica cartella`() {
        val dos = Dos(files)
        assertTrue(dos.changeDirectory("C:\\"))
        assertFalse(dos.changeDirectory("LEVEL1"))
        assertFalse(dos.changeDirectory("MAIN.IO"))
        assertEquals(emptyList(), dos.currentDirectory)
    }

    @Test
    fun `moveParagraphs copia tutto quando la memoria sta sotto i 64 KB`() {
        val vm = ScriptVm(Memory(ByteArray(0x100000)), files)
        for (k in 0 until 0x210) vm.memory.write8(0x20000 + k, k + 1)
        LifeStatements.moveParagraphs(vm, 0x1000, 0x2000, 0x21)
        assertEquals(0x10, vm.memory.read8(0x10000 + 0x20F))
        assertEquals(0, vm.memory.read8(0x10000 + 0x210))
    }

    @Test
    fun `moveParagraphs non copia il resto sotto i 256 byte dopo 64 KB interi, come l'originale`() {
        val vm = ScriptVm(Memory(ByteArray(0x100000)), files)
        for (k in 0 until 0x10050) vm.memory.write8(0x40000 + k, 7)
        LifeStatements.moveParagraphs(vm, 0x1000, 0x4000, 0x1005)
        assertEquals(7, vm.memory.read8(0x10000 + 0xFFFF))
        assertEquals(0, vm.memory.read8(0x20000))
    }
}
