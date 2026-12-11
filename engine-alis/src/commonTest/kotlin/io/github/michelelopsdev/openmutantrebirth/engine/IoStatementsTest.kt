package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertContentEquals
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
        assertFailsWith<FatalError> { IoStatements.openFileRoutine(vm, name, 2, 0) }
        assertEquals(2, vm.global16(0x435))
    }

    @Test
    fun `un file aperto si legge in memoria e si chiude`() {
        val files = GameFiles().also { it.write("BLANCPC.IO", byteArrayOf(1, 2, 3)) }
        val vmWithFile = ScriptVm(environmentAndTables().memory, files)
        IoStatements.openFileRoutine(vmWithFile, MemoryLayout.ENGINE_BASE + 0x71EA, 2, 0)
        val handle = vmWithFile.global16(0x435)
        assertEquals(5, handle)
        assertEquals(Pair(true, 3), IoStatements.dosRead(vmWithFile, handle, 0x60000, 10))
        assertEquals(3, vmWithFile.memory.read8(0x60002))
        IoStatements.closeFile(vmWithFile)
        assertTrue(vmWithFile.openFiles.isEmpty())
    }

    @Test
    fun `file_exists dice se un file corrisponde al nome, anche con i caratteri jolly`() {
        val files = GameFiles().also { it.write("SAVE1.SAV", byteArrayOf(0)) }
        val vmWithFile = ScriptVm(environmentAndTables().memory, files)
        val name = 0x60000
        for ((text, expected) in listOf("save1.sav" to 0xFFFF, "C:\\JEU\\*.SAV" to 0xFFFF, "SAVE2.SAV" to 0, "" to 0)) {
            text.forEachIndexed { index, char -> vmWithFile.memory.write8(name + index, char.code) }
            vmWithFile.memory.write8(name + text.length, 0)
            assertEquals(expected == 0xFFFF, IoStatements.find(vmWithFile, name).first, text)
            assertEquals(0, vmWithFile.cx)
        }
        assertEquals(Pair(false, 2), IoStatements.find(vmWithFile, name))
    }

    @Test
    fun `swap16 scambia i due byte`() {
        assertEquals(0x3412, IoStatements.swap16(0x1234))
    }

    @Test
    fun `0xd8 lascia il primo valore in DX e il secondo in CX`() {
        val constants = listOf(5, 7).flatMap { listOf(0x38, 0x00, it, 0x3A) }
        constants.forEachIndexed { index, byte -> vm.memory.write8(0x30000 + index, byte) }
        vm.ds = 0x3000
        vm.si = 0
        IoStatements.twoValues(vm)
        assertEquals(5, vm.dx)
        assertEquals(7, vm.cx)
    }

    @Test
    fun `0x77 legge un blocco e scambia i byte di un array di parole`() {
        val files = GameFiles().also { it.write("DATI.BIN", byteArrayOf(0x12, 0x34, 0x56, 0x78)) }
        val vmWithFile = ScriptVm(environmentAndTables().memory, files)
        vmWithFile.memory.write8(0x60000, 0)
        "DATI.BIN".forEachIndexed { index, char -> vmWithFile.memory.write8(0x60000 + index, char.code) }
        vmWithFile.memory.write8(0x60008, 0)
        IoStatements.openFileRoutine(vmWithFile, 0x60000, 0, 0)
        vmWithFile.es = 0x2000
        vmWithFile.bp = 0x100
        vmWithFile.memory.write8(0x20000 + 0x100 + 0x10 - 2, 2) // array di parole
        listOf(0x10, 0x00, 0x04, 0x00).forEachIndexed { index, byte -> vmWithFile.memory.write8(0x30000 + index, byte) }
        vmWithFile.ds = 0x3000
        vmWithFile.si = 0
        IoStatements.readBlock(vmWithFile)
        assertEquals(0x1234, vmWithFile.memory.read16(0x20000 + 0x110))
        assertEquals(0x5678, vmWithFile.memory.read16(0x20000 + 0x112))
    }

    // Lo script dei test: in ds:0 i byte dati, dopo il codice dell'istruzione.
    private fun script(machine: ScriptVm, vararg bytes: Int) {
        bytes.forEachIndexed { index, byte -> machine.memory.write8(0x30000 + index, byte) }
        machine.ds = 0x3000
        machine.si = 0
    }

    private fun name(text: String): IntArray = (text.map { it.code } + 0).toIntArray()

    @Test
    fun `con la modalita 0x200 un file che manca si crea e 0x75 ci scrive una parola big-endian`() {
        val machine = ScriptVm(environmentAndTables().memory, GameFiles())
        script(machine, *name("sos.fic"), 0x02, 0x02)
        IoStatements.openFile(machine)
        script(machine, 0x38, 0x00, 5, 0x3A)
        IoStatements.writeWord(machine)
        IoStatements.closeFile(machine)
        assertContentEquals(byteArrayOf(0x00, 0x05), machine.saveFiles.read("SOS.FIC"))
        assertTrue(machine.gameFiles.read("SOS.FIC") == null, "i file del gioco non si toccano")
    }

    @Test
    fun `con la modalita 0x400 un file che c'e si svuota`() {
        val files = GameFiles().also { it.write("SOS.FIC", byteArrayOf(1, 2, 3)) }
        val machine = ScriptVm(environmentAndTables().memory, files)
        script(machine, *name("SOS.FIC"), 0x00, 0x04)
        IoStatements.openFile(machine)
        IoStatements.closeFile(machine)
        assertEquals(0, machine.saveFiles.read("SOS.FIC")!!.size)
        assertEquals(3, files.read("SOS.FIC")!!.size)
    }

    @Test
    fun `0x76 scrive la stringa con lo zero e 0x78 un array di parole big-endian lasciando la memoria com'era`() {
        val machine = ScriptVm(environmentAndTables().memory, GameFiles())
        script(machine, *name("DATI.BIN"), 0x00, 0x00)
        IoStatements.createEmpty(machine)
        script(machine, *name("DATI.BIN"), 0x00, 0x00)
        IoStatements.openFile(machine)
        script(machine, *name("AB"))
        IoStatements.writeString(machine)
        machine.es = 0x2000
        machine.bp = 0x100
        machine.memory.write8(0x20000 + 0x110 - 2, 2)
        machine.memory.write16(0x20110, 0x1234)
        script(machine, 0x10, 0x00, 0x02, 0x00)
        IoStatements.writeBlock(machine)
        IoStatements.closeFile(machine)
        assertContentEquals(byteArrayOf(0x41, 0x42, 0x00, 0x12, 0x34), machine.saveFiles.read("DATI.BIN"))
        assertEquals(0x1234, machine.memory.read16(0x20110))
    }

    @Test
    fun `0x73 cancella un file e se manca da l'errore fatale 9`() {
        val files = GameFiles().also { it.write("SOS.FIC", byteArrayOf(1)) }
        val machine = ScriptVm(environmentAndTables().memory, files)
        script(machine, *name("SOS.FIC"))
        IoStatements.deleteFile(machine)
        assertTrue(!machine.saveFiles.has("SOS.FIC"))
        script(machine, *name("SOS.FIC"))
        assertEquals(9, assertFailsWith<FatalError> { IoStatements.deleteFile(machine) }.code)
    }
}
