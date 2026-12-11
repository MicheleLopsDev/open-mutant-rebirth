package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_io.js (MIT).
// Timer, errore fatale, file, mouse; le istruzioni del suono stanno in Sound.kt.
object IoStatements {
    fun register(statements: Array<Handler?>) {
        statements[0x70] = ::openFile
        statements[0x71] = { vm -> closeFile(vm); CONTINUE }
        statements[0x72] = ::createEmpty
        statements[0x73] = ::deleteFile
        statements[0x74] = ::readWord
        statements[0x75] = ::writeWord
        statements[0x76] = ::writeString
        statements[0x77] = ::readBlock
        statements[0x78] = ::writeBlock
        for (code in listOf(0x7A, 0x7B, 0xBD, 0xD8)) statements[code] = ::twoValues
    }

    // ------------------------------------------------------------------ istruzioni sui file

    // 0x70: apre un file. Nome scritto nello script e modalità a 16 bit, oppure 0xff, un'espressione di stringa
    // (0x574c, la pila dei valori non riparte) e un'espressione per la modalità.
    fun openFile(vm: ScriptVm): Boolean {
        vm.dx = vm.si
        if (vm.memory.read8(vm.linear()) != 0xFF) {
            val linear = vm.linear()
            vm.si = (vm.si + FlowStatements.cstring(vm.memory, linear).size + 1) and 0xFFFF
            openFileRoutine(vm, linear, vm.fetch16(), 0x70 * 2)
            return CONTINUE
        }
        vm.si = (vm.si + 1) and 0xFFFF
        vm.bx = 0x70 * 2
        FlowStatements.swapBuffers(vm, 0x4D3, 0x4D5)
        if (vm.evalItem() == SKIP) return CONTINUE
        if (vm.evaluate() == SKIP) return CONTINUE
        val mode = vm.dx
        vm.dx = vm.global16(0x4D3)
        openFileRoutine(vm, MemoryLayout.ENGINE_BASE + vm.dx, mode, vm.bx)
        return CONTINUE
    }

    // 0x72: crea un file vuoto (o lo svuota). Nome scritto nello script e una parola che non si usa.
    fun createEmpty(vm: ScriptVm): Boolean {
        val linear = inlineName(vm)
        vm.fetch16()
        createFile(vm, linear)
        closeFile(vm)
        return CONTINUE
    }

    // 0x73: cancella un file; se non c'è, errore fatale 9.
    fun deleteFile(vm: ScriptVm): Boolean {
        val (deleted, _) = dosDelete(vm, inlineName(vm))
        if (!deleted) fatalError(vm, 9)
        return CONTINUE
    }

    // 0x75: scrive il valore di un'espressione come parola big-endian, passando dal buffer cs:[0xf6c].
    fun writeWord(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal16(0xF6C, swap16(vm.dx))
        vm.dx = 0xF6C
        vm.cx = 2
        write(vm, MemoryLayout.ENGINE_BASE + 0xF6C, 2)
        return CONTINUE
    }

    // 0x76: scrive la stringa dello script, zero finale compreso.
    fun writeString(vm: ScriptVm): Boolean {
        val linear = vm.linear()
        val count = FlowStatements.cstring(vm.memory, linear).size + 1
        vm.dx = vm.si
        vm.cx = count
        vm.si = (vm.si + count) and 0xFFFF
        write(vm, linear, count)
        return CONTINUE
    }

    // 0x78: scrive count byte della variabile v dell'oggetto; un array di parole si scrive big-endian, scambiando i
    // byte prima e rimettendoli a posto dopo.
    fun writeBlock(vm: ScriptVm): Boolean {
        val dx = (vm.bp + vm.fetch16()) and 0xFFFF
        val count = vm.fetch16()
        vm.dx = dx
        vm.cx = count
        val words = isWordArray(vm, dx)
        if (words) swapWords(vm, dx, count shr 1)
        write(vm, vm.es * 16 + dx, count)
        if (isWordArray(vm, dx)) swapWords(vm, dx, count shr 1)
        return CONTINUE
    }

    // 0x74: legge una parola big-endian e la scrive in una destinazione; alla fine del file resta il contenuto di
    // prima del buffer cs:[0xf6c].
    fun readWord(vm: ScriptVm): Boolean {
        val (read, _) = dosRead(vm, vm.global16(0x435), MemoryLayout.ENGINE_BASE + 0xF6C, 2)
        if (!read) fatalError(vm, 13)
        vm.cx = 2
        vm.dx = swap16(vm.global16(0xF6C))
        return FlowStatements.destination(vm, FlowStatements.destinationStore)
    }

    // 0x77: legge count byte nella variabile v dell'oggetto; in un array di parole (byte a v-2 uguale a 2) le parole
    // sono big-endian e si scambiano i byte.
    fun readBlock(vm: ScriptVm): Boolean {
        val dx = (vm.bp + vm.fetch16()) and 0xFFFF
        val count = vm.fetch16()
        vm.dx = dx
        vm.cx = count
        val (read, bytes) = dosRead(vm, vm.global16(0x435), vm.es * 16 + dx, count)
        if (!read) fatalError(vm, 13)
        if (isWordArray(vm, dx)) {
            swapWords(vm, dx, bytes shr 1)
            vm.cx = 0
        }
        return CONTINUE
    }

    // Il nome scritto nello script: DX = SI, SI passa dopo lo zero. Restituisce l'indirizzo lineare del nome.
    private fun inlineName(vm: ScriptVm): Int {
        val linear = vm.linear()
        vm.dx = vm.si
        vm.si = (vm.si + FlowStatements.cstring(vm.memory, linear).size + 1) and 0xFFFF
        return linear
    }

    // Un array di parole ha la dimensione degli elementi, 2, nel byte a v-2.
    private fun isWordArray(vm: ScriptVm, dx: Int): Boolean = vm.memory.read8(vm.es * 16 + ((dx - 2) and 0xFFFF)) == 2

    // Scambia i byte di words parole a es:dx.
    private fun swapWords(vm: ScriptVm, dx: Int, words: Int) {
        for (k in 0 until words) {
            val address = vm.es * 16 + ((dx + 2 * k) and 0xFFFF)
            val low = vm.memory.read8(address)
            vm.memory.write8(address, vm.memory.read8(address + 1))
            vm.memory.write8(address + 1, low)
        }
    }

    // Scrive nel file cs:[0x435]; se non riesce, errore fatale 7.
    private fun write(vm: ScriptVm, linear: Int, count: Int) {
        val (written, _) = dosWrite(vm, vm.global16(0x435), linear, count)
        if (!written) fatalError(vm, 7)
    }

    // 0x573a poi 0x5732: DX = il primo valore, CX = il secondo.
    fun twoValues(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.evaluateKeep()
        return CONTINUE
    }

    fun swap16(value: Int): Int = ((value shr 8) or (value shl 8)) and 0xFFFF

    // ------------------------------------------------------------------ routine di aiuto
    // Di quanto scende il contatore del timer a ogni lettura (modello deterministico).
    const val PIT_STEP = 0x137

    private const val ERROR_PREFIX = 0x85FC // "Erreur"
    private const val ERROR_SEPARATOR = 0x8603 // " :"
    private const val FIRST_HANDLE = 5 // 0-4 sono i dispositivi standard di DOS
    private const val MAX_HANDLES = 20
    private const val DOS_FILE_NOT_FOUND = 2
    private const val DOS_PATH_NOT_FOUND = 3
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

    // DOS 3Ch: crea il file o lo svuota.
    fun dosCreate(vm: ScriptVm, linear: Int): Pair<Boolean, Int> {
        val name = dosName(vm, linear)
        if (name.isEmpty() || name.any { it in "*?\"<>|" }) return Pair(false, DOS_PATH_NOT_FOUND)
        vm.saveFiles.write(name, ByteArray(0))
        return newHandle(vm, DosFile(vm.saveFiles, name))
    }

    // DOS 41h.
    fun dosDelete(vm: ScriptVm, linear: Int): Pair<Boolean, Int> {
        val name = dosName(vm, linear)
        if (!vm.saveFiles.has(name)) return Pair(false, DOS_FILE_NOT_FOUND)
        vm.saveFiles.remove(name)
        return Pair(true, 0)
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

    // DOS 40h dalla memoria; con count 0 il file si taglia alla posizione corrente.
    fun dosWrite(vm: ScriptVm, handle: Int, linear: Int, count: Int): Pair<Boolean, Int> {
        val file = vm.openFiles[handle] ?: return Pair(false, DOS_INVALID_HANDLE)
        if (count == 0) file.truncate() else file.write(vm.memory.bytes.copyOfRange(linear, linear + count))
        file.flush()
        return Pair(true, count)
    }

    fun dosSeek(vm: ScriptVm, handle: Int, whence: Int, offset: Int): Pair<Boolean, Int> {
        val file = vm.openFiles[handle] ?: return Pair(false, DOS_INVALID_HANDLE)
        file.seek(offset, whence)
        return Pair(true, file.position)
    }

    // Codice 0x7053: crea il file (DOS 3Ch, attributi 0); l'handle (o il codice d'errore) va in cs:[0x435]. Se non
    // riesce, errore fatale 8.
    fun createFile(vm: ScriptVm, linear: Int) {
        vm.cx = 0
        val (created, value) = dosCreate(vm, linear)
        vm.setGlobal16(0x435, value)
        if (!created) fatalError(vm, 8)
    }

    // Codice 0x7041: chiude il file cs:[0x435]; se non riesce, errore fatale 14.
    fun closeFile(vm: ScriptVm) {
        val (closed, _) = dosClose(vm, vm.global16(0x435))
        if (!closed) fatalError(vm, 14)
    }

    // Codice 0x6ff1. I bit della modalità: 0x200 crea il file se manca; 0x400 lo crea (vuoto) se c'è; altrimenti lo
    // apre in lettura e scrittura (DOS 3Dh); 0x800 poi va alla fine, ma con il registro dell'handle mai caricato (vale
    // bx), quindi su DOS non riesce: errore fatale 1. La modalità sta in AX, che la ricerca del file sostituisce: se
    // 0x200 trova il file, 0x400 e 0x800 non contano più. L'handle (o il codice d'errore) va in cs:[0x435].
    fun openFileRoutine(vm: ScriptVm, linear: Int, mode: Int, bx: Int) {
        waitSampleEnd(vm)
        var flags = mode
        if ((flags and 0x200) != 0) {
            val (found, ax) = find(vm, linear)
            if (!found) return createFile(vm, linear)
            flags = ax
        }
        if ((flags and 0x400) != 0) {
            val (found, ax) = find(vm, linear)
            if (found) return createFile(vm, linear)
            flags = ax
        }
        val (opened, value) = dosOpen(vm, linear)
        vm.setGlobal16(0x435, value)
        if (!opened) fatalError(vm, 1)
        if ((flags and 0x800) != 0) {
            val (sought, position) = dosSeek(vm, bx, 2, vm.cx * 0x10000 + vm.dx)
            if (!sought) fatalError(vm, 1)
            vm.dx = (position / 0x10000) and 0xFFFF
        }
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

// Un file aperto della cartella dei salvataggi: i suoi byte e la posizione. Ogni modifica torna subito nella
// cartella, finché la cartella ha ancora questo file (se nel frattempo è stato cancellato, o cancellato e creato di
// nuovo, i byte restano solo a questo handle).
class DosFile(val folder: GameFiles, val name: String) {
    private var stored: ByteArray? = folder.read(name)
    private var data: ByteArray = stored!!.copyOf()
    var position = 0
        private set

    fun read(count: Int): ByteArray {
        val end = minOf(data.size, position + count)
        if (position >= end) return ByteArray(0)
        val chunk = data.copyOfRange(position, end)
        position = end
        return chunk
    }

    fun write(bytes: ByteArray) {
        val end = position + bytes.size
        if (end > data.size) data = data.copyOf(end)
        bytes.copyInto(data, position)
        position = end
    }

    // Taglia il file (o lo allunga con zeri) alla posizione corrente.
    fun truncate() {
        data = data.copyOf(position)
    }

    fun seek(offset: Int, whence: Int) {
        position = when (whence) {
            0 -> offset
            1 -> position + offset
            else -> data.size + offset
        }
    }

    fun flush() {
        if (folder.read(name) !== stored) return
        folder.write(name, data)
        stored = folder.read(name)
    }
}

// Lo stato del driver del mouse.
class Mouse {
    var x = 0
    var y = 0
    var buttons = 0
    var visible = false
}
