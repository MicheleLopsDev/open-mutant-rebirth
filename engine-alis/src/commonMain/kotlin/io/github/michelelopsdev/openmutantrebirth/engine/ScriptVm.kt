package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/vm.js, classe VM (MIT).
// Per ora solo i registri e quello che serve all'avvio; l'interprete arriva nella fase 2.
//
// Nel riferimento i file del gioco e il DOS del caricatore sono variabili globali:
// qui stanno nella VM, così due VM non si disturbano.
class ScriptVm(val memory: Memory, val gameFiles: GameFiles) {
    // L'oggetto corrente (es:bp), il punto dello script (ds:si) e i registri del valutatore.
    var es = 0
    var bp = 0
    var ds = 0
    var si = 0
    var dx = 0
    var cx = 0
    var bx = VALUE_STACK

    // Lo stato che nel riferimento si aggiunge alla VM dall'esterno.
    var machine: Machine? = null
    var pitCount = 0
    var mouse: Mouse? = null
    val openFiles = mutableMapOf<Int, DosFile>()
    var consoleOutput = ""
    var pointerHide: (() -> Unit)? = null
    var pointerShow: (() -> Unit)? = null

    // Il DOS del caricatore di livelli, sulla cartella del gioco.
    val loaderDos = Dos(gameFiles)

    // La cartella delle istruzioni sui file: una copia dei file del gioco, fatta al primo uso.
    // Così il gioco installato non si scrive mai.
    val saveFiles: GameFiles by lazy { gameFiles.copy() }

    // Le variabili del motore: cs:[offset].
    fun global8(offset: Int): Int = memory.read8(MemoryLayout.ENGINE_BASE + offset)

    fun global16(offset: Int): Int = memory.read16(MemoryLayout.ENGINE_BASE + offset)

    fun setGlobal8(offset: Int, value: Int) {
        memory.write8(MemoryLayout.ENGINE_BASE + offset, value)
    }

    fun setGlobal16(offset: Int, value: Int) {
        memory.write16(MemoryLayout.ENGINE_BASE + offset, value)
    }

    companion object {
        // La pila dei valori del valutatore scende da cs:0x1268.
        const val VALUE_STACK = 0x1268
    }
}
