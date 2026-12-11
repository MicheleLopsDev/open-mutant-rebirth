package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/vm.js, classe VM (MIT).
// L'interprete degli script: lavora sulla memoria con la disposizione originale, così ogni istruzione
// riproduce le scritture in memoria del programma originale.
//
// Nel riferimento i file del gioco e il DOS del caricatore sono variabili globali:
// qui stanno nella VM, così due VM non si disturbano.
class ScriptVm(val memory: Memory, val gameFiles: GameFiles) {
    // L'oggetto corrente (es:bp), il punto dello script (ds:si) e i registri del valutatore:
    // dx è il valore, cx il valore precedente, bx il puntatore della pila dei valori.
    var es = 0
    var bp = 0
    var ds = 0
    var si = 0
    var dx = 0
    var cx = 0
    var bx = VALUE_STACK

    // L'oggetto in esecuzione si è distrutto (0x6ee4 salta a 0x1590).
    var objectGone = false

    // Un cambio di livello fa ripartire la passata dall'oggetto 0 (0x156c).
    var restartPass = false

    // Risultati di routine di aiuto che i chiamanti leggono dopo.
    var lastMultiplyHigh = 0 // la parola alta dell'ultima MUL dell'indice di un array
    var lastAdd = 0 // il valore scritto dall'ultima somma a una destinazione (cicli 0x2b-0x2d)

    // Lo stato che nel riferimento si aggiunge alla VM dall'esterno.
    var machine: Machine? = null
    var pitCount = 0
    var mouse: Mouse? = null
    val openFiles = mutableMapOf<Int, DosFile>()
    var consoleOutput = ""
    var pointerHide: (() -> Unit)? = null
    var pointerShow: (() -> Unit)? = null

    // La palette inviata alla scheda video (vm.dac nel riferimento): null finché non se ne invia una.
    var palette: ByteArray? = null

    // I suoni che partono o si fermano (vm.sound_log nel riferimento), per l'uscita audio.
    val soundLog = mutableListOf<SoundEvent>()

    // La memoria EGA del percorso EGA/VGA, creata alla prima fine del frame; resta null sul percorso CGA.
    var video: EgaVideo? = null

    // Lo stato dei tasti Shift, Ctrl e Alt dal BIOS (INT 16h AH=02h); null vale 0x0d come nel riferimento.
    var shiftFlags: Int? = null

    // Chiamato quando lo script legge la tastiera (espressioni 0x6a, 0x74, 0x7a). Con una tastiera vera i tasti
    // arrivano in qualunque momento, anche mentre uno script aspetta in un ciclo che un tasto si rilasci: qui la
    // finestra consegna quelli premuti nel frattempo. Il riferimento non ce l'ha: nei confronti resta null.
    var beforeKeyRead: (() -> Unit)? = null

    // I bit del joystick (1 su, 2 giù, 4 sinistra, 8 destra, 0x80 fuoco) per la levetta indicata.
    var joystickBits: ((Int) -> Int)? = null

    // Il DOS del caricatore di livelli, sulla cartella del gioco.
    val loaderDos = Dos(gameFiles)

    // La cartella delle istruzioni sui file: una copia dei file del gioco, fatta al primo uso.
    // Così il gioco installato non si scrive mai.
    val saveFiles: GameFiles by lazy { gameFiles.copy() }

    // ------------------------------------------------------------------ variabili del motore: cs:[offset]

    fun global8(offset: Int): Int = memory.read8(MemoryLayout.ENGINE_BASE + offset)

    fun global16(offset: Int): Int = memory.read16(MemoryLayout.ENGINE_BASE + offset)

    fun setGlobal8(offset: Int, value: Int) {
        memory.write8(MemoryLayout.ENGINE_BASE + offset, value)
    }

    fun setGlobal16(offset: Int, value: Int) {
        memory.write16(MemoryLayout.ENGINE_BASE + offset, value)
    }

    // ------------------------------------------------------------------ record dell'oggetto: es:[bp + offset]

    // L'offset gira dentro il segmento.
    fun objectAddress(offset: Int): Int = es * 16 + ((bp + offset) and 0xFFFF)

    fun object8(offset: Int): Int = memory.read8(objectAddress(offset))

    fun objectSigned8(offset: Int): Int = memory.readSigned8(objectAddress(offset))

    fun object16(offset: Int): Int = memory.read16(objectAddress(offset))

    fun setObject8(offset: Int, value: Int) {
        memory.write8(objectAddress(offset), value)
    }

    fun setObject16(offset: Int, value: Int) {
        memory.write16(objectAddress(offset), value)
    }

    // ------------------------------------------------------------------ lo script: ds:si, si avanza a ogni lettura

    fun linear(): Int = ds * 16 + si

    fun fetch8(): Int {
        val value = memory.read8(linear())
        si = (si + 1) and 0xFFFF
        return value
    }

    fun fetchSigned8(): Int = signed8(fetch8())

    fun fetch16(): Int {
        val value = memory.read16(linear())
        si = (si + 2) and 0xFFFF
        return value
    }

    fun fetchSigned16(): Int = signed16(fetch16())

    // La pila delle chiamate dello script: il suo puntatore è la parola -0xa del record;
    // si abbassa di 2 e il valore va a es:[bp + puntatore].
    fun pushReturn(value: Int) {
        val pointer = (object16(-0xA) - 2) and 0xFFFF
        setObject16(-0xA, pointer)
        memory.write16(es * 16 + ((bp + pointer) and 0xFFFF), value)
    }

    // ------------------------------------------------------------------ interprete (codice 0x1649)

    fun runScript() {
        while (true) {
            if (runStatement() == SKIP) return
        }
    }

    // Una sola istruzione: legge il codice ed esegue il suo gestore.
    fun runStatement(): Boolean {
        val opcode = fetch8()
        val handler = OpcodeTables.statements[opcode]
            ?: throw NotPortedYet("statement 0x${hex(opcode, 2)} at ${hex(ds, 4)}:${hex((si - 1) and 0xFFFF, 4)}")
        // Il ciclo dell'originale salta al gestore con BX = 2 * codice.
        bx = opcode * 2
        return handler(this)
    }

    // ------------------------------------------------------------------ valutatore (codice 0x573a / 0x573d / 0x573f)

    // Ingresso 0x573a: svuota la pila dei valori, CX = DX, valuta un elemento; il risultato in DX.
    fun evaluate(): Boolean {
        bx = VALUE_STACK
        return evalNext()
    }

    // Ingresso 0x5732: valuta un elemento conservando DX; il risultato va in CX.
    fun evaluateKeep(): Boolean {
        val saved = dx
        val result = evaluate()
        cx = dx
        dx = saved
        return result
    }

    // Ingresso 0x573d: CX = DX, poi valuta un elemento.
    fun evalNext(): Boolean {
        cx = dx
        return evalItem()
    }

    // Ingresso 0x573f: legge un codice di espressione ed esegue il suo gestore.
    fun evalItem(): Boolean {
        val code = fetch8()
        val handler = OpcodeTables.expressions[code]
            ?: throw NotPortedYet("expression code 0x${hex(code, 2)} at ${hex(ds, 4)}:${hex((si - 1) and 0xFFFF, 4)}")
        return handler(this)
    }

    // La pila dei valori: cs:[bx], cresce verso il basso da 0x1268.
    fun push(value: Int) {
        bx = (bx - 2) and 0xFFFF
        setGlobal16(bx, value)
    }

    fun pop(): Int {
        val value = global16(bx)
        bx = (bx + 2) and 0xFFFF
        return value
    }

    companion object {
        const val VALUE_STACK = 0x1268
    }
}
