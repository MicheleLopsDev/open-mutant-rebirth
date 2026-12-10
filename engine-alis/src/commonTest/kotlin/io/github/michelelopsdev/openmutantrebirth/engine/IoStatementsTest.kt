package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class IoStatementsTest {
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles())

    @Test
    fun `pitByte scende di 0x137 a ogni lettura`() {
        assertEquals(0xC9, IoStatements.pitByte(vm))
        assertEquals(0xFEC9, vm.pitCount)
        assertEquals(0x92, IoStatements.pitByte(vm))
    }

    @Test
    fun `l'errore fatale ha il testo dell'originale`() {
        val error = assertFailsWith<FatalError> { IoStatements.fatalError(vm, 1) }
        assertEquals(1, error.code)
        assertEquals("Erreur1 :open", error.text)
        assertEquals("Erreur1 :open", vm.consoleOutput)
    }

    @Test
    fun `un file che manca dà l'errore fatale 1`() {
        val name = MemoryLayout.ENGINE_BASE + 0x71EA
        assertFailsWith<FatalError> { IoStatements.openFileRoutine(vm, name, 2) }
        assertEquals(2, vm.global16(0x435))
    }

    @Test
    fun `un file aperto si legge in memoria e si chiude`() {
        val files = GameFiles().also { it.write("BLANCPC.IO", byteArrayOf(1, 2, 3)) }
        val vmWithFile = ScriptVm(environmentAndTables().memory, files)
        IoStatements.openFileRoutine(vmWithFile, MemoryLayout.ENGINE_BASE + 0x71EA, 2)
        val handle = vmWithFile.global16(0x435)
        assertEquals(5, handle)
        assertEquals(Pair(true, 3), IoStatements.dosRead(vmWithFile, handle, 0x60000, 10))
        assertEquals(3, vmWithFile.memory.read8(0x60002))
        IoStatements.closeFile(vmWithFile)
        assertTrue(vmWithFile.openFiles.isEmpty())
    }
}
