package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_io.js (MIT).
// Per ora solo le funzioni che servono all'avvio: timer, errore fatale, apertura e lettura di un file, mouse.
// Le istruzioni su suono, file, mouse e tastiera arrivano nella fase 2.
object IoStatements {
    // Di quanto scende il contatore del timer a ogni lettura (modello deterministico).
    const val PIT_STEP = 0x137

    private const val ERROR_PREFIX = 0x85FC // "Erreur"
    private const val ERROR_SEPARATOR = 0x8603 // " :"
    private const val FIRST_HANDLE = 5 // 0-4 sono i dispositivi standard di DOS
    private const val MAX_HANDLES = 20
    private const val DOS_FILE_NOT_FOUND = 2
    private const val DOS_TOO_MANY_FILES = 4
    private const val DOS_INVALID_HANDLE = 6

    // I caratteri tolti dai due capi di un nome di file: spazi e separatori tra i 256 codici Latin-1.
    private const val SPACES = "\t\n\u000b\u000c\r\u001c\u001d\u001e\u001f \u0085 "

    // Un "in al, 0x40" dopo il comando di latch: un byte del conteggio del canale 0 del timer.
    fun pitByte(vm: ScriptVm): Int {
        vm.pitCount = (vm.pitCount - PIT_STEP) and 0xFFFF
        return vm.pitCount and 0xFF
    }

    // Codice 0x85c2 con l'uscita su console: "Erreur", il numero, " :", il messaggio della tabella a cs:0x87c3.
    // L'originale poi aspetta un tasto ed esce: qui si lancia FatalError.
    fun fatalError(vm: ScriptVm, code: Int): Nothing {
        val base = MemoryLayout.ENGINE_BASE
        vm.setGlobal8(0x421, 0)
        val prefix = FlowStatements.cstring(vm.memory, base + ERROR_PREFIX)
        val number = FlowStatements.formatNumber(vm, code, vm.global16(0x4D3))
        vm.setGlobal8(0x421, 0)
        val separator = FlowStatements.cstring(vm.memory, base + ERROR_SEPARATOR)
        vm.setGlobal8(0x421, 0)
        val message = FlowStatements.cstring(vm.memory, base + vm.global16((ProgramData.ERROR_TABLE + 2 * code) and 0xFFFF))
        val text = FlowStatements.latin1(prefix + number + separator + message)
        vm.consoleOutput += text
        throw FatalError(code, text)
    }

    // Il nome del file all'indirizzo lineare come lo vede DOS: l'ultima parte del percorso, in maiuscolo.
    fun dosName(vm: ScriptVm, linear: Int): String {
        val raw = FlowStatements.latin1(FlowStatements.cstring(vm.memory, linear))
        val last = raw.replace('/', '\\').split('\\').last().split(':').last()
        return last.trim { it in SPACES }.uppercase()
    }

    // DOS 4Eh con gli attributi normali: c'è un file che corrisponde al nome? (La zona dei dati che DOS riempie
    // con il file trovato non si scrive.)
    fun dosFindFirst(vm: ScriptVm, linear: Int): Boolean {
        val name = dosName(vm, linear)
        if (name.isEmpty()) return false
        return vm.saveFiles.names().any { FilePattern.matches(it.uppercase(), name) }
    }

    // Codice 0x7037: aspetta la fine del campione, CX = 0, cerca il file. La coppia (trovato, AX: 0 o l'errore 2).
    fun find(vm: ScriptVm, linear: Int): Pair<Boolean, Int> {
        waitSampleEnd(vm)
        vm.cx = 0
        val found = dosFindFirst(vm, linear)
        return Pair(found, if (found) 0 else DOS_FILE_NOT_FOUND)
    }

    // DOS 3Dh in lettura e scrittura: la coppia (riuscito, handle o codice d'errore).
    fun dosOpen(vm: ScriptVm, linear: Int): Pair<Boolean, Int> {
        val name = dosName(vm, linear)
        if (!vm.saveFiles.has(name)) return Pair(false, DOS_FILE_NOT_FOUND)
        return newHandle(vm, DosFile(vm.saveFiles, name))
    }

    fun dosClose(vm: ScriptVm, handle: Int): Pair<Boolean, Int> {
        vm.openFiles.remove(handle) ?: return Pair(false, DOS_INVALID_HANDLE)
        return Pair(true, 0)
    }

    // DOS 3Fh verso la memoria: la coppia (riuscito, byte letti).
    fun dosRead(vm: ScriptVm, handle: Int, linear: Int, count: Int): Pair<Boolean, Int> {
        val file = vm.openFiles[handle] ?: return Pair(false, DOS_INVALID_HANDLE)
        val data = file.read(count)
        data.copyInto(vm.memory.bytes, linear)
        return Pair(true, data.size)
    }

    // Codice 0x7041: chiude il file cs:[0x435]; se non riesce, errore fatale 14.
    fun closeFile(vm: ScriptVm) {
        val (closed, _) = dosClose(vm, vm.global16(0x435))
        if (!closed) fatalError(vm, 14)
    }

    // Codice 0x6ff1: apre il file in lettura e scrittura; l'handle (o il codice d'errore di DOS) va in cs:[0x435].
    // Se non riesce, errore fatale 1. Le modalità che creano il file arrivano con le istruzioni sui file.
    fun openFileRoutine(vm: ScriptVm, linear: Int, mode: Int) {
        waitSampleEnd(vm)
        if ((mode and 0xE00) != 0) throw NotPortedYet("open_file_routine, modalità 0x${hex(mode and 0xE00, 3)}")
        val (opened, value) = dosOpen(vm, linear)
        vm.setGlobal16(0x435, value)
        if (!opened) fatalError(vm, 1)
    }

    // Codice 0x77f1: cs:[0x518]; tranne che con CGA (2) e monocromatico (0x80), moltiplicato per 2 (MUL: si tiene
    // la parola bassa) e diviso per 3.
    fun cpuSpeed(vm: ScriptVm): Int {
        val speed = vm.global16(0x518)
        val display = vm.global16(0x24)
        return if (display == 2 || display == 0x80) speed else ((speed * 2) and 0xFFFF) / 3
    }

    // Codice 0x7097: aspetta che finisca il campione digitalizzato (cs:[0x574] = 0); qui il campione finisce subito.
    fun waitSampleEnd(vm: ScriptVm) {
        Sound.sampleFinished(vm)
    }

    // INT 33h AX=3: x, y e pulsanti dal driver del mouse.
    fun mouseRegisters(vm: ScriptVm): Triple<Int, Int, Int> {
        val mouse = mouseOf(vm)
        return Triple(mouse.x, mouse.y, mouse.buttons)
    }

    // INT 33h AX=4: sposta il puntatore.
    fun mouseSetPosition(vm: ScriptVm, x: Int, y: Int) {
        val mouse = mouseOf(vm)
        mouse.x = x
        mouse.y = y
    }

    private fun mouseOf(vm: ScriptVm): Mouse = vm.mouse ?: Mouse().also { vm.mouse = it }

    // Come DOS: il numero libero più basso a partire da 5.
    private fun newHandle(vm: ScriptVm, file: DosFile): Pair<Boolean, Int> {
        var handle = FIRST_HANDLE
        while (vm.openFiles.containsKey(handle)) handle += 1
        if (handle >= MAX_HANDLES) return Pair(false, DOS_TOO_MANY_FILES)
        vm.openFiles[handle] = file
        return Pair(true, handle)
    }
}

// Un file aperto della cartella dei salvataggi: i suoi byte e la posizione.
// La scrittura arriva con le istruzioni sui file.
class DosFile(val folder: GameFiles, val name: String) {
    private val data: ByteArray = folder.read(name)!!.copyOf()
    var position = 0
        private set

    fun read(count: Int): ByteArray {
        val end = minOf(data.size, position + count)
        if (position >= end) return ByteArray(0)
        val chunk = data.copyOfRange(position, end)
        position = end
        return chunk
    }
}

// Lo stato del driver del mouse.
class Mouse {
    var x = 0
    var y = 0
    var buttons = 0
    var visible = false
}
