package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_view.js (MIT).
// Per ora solo le istruzioni del primo frame: definisci vista (0x46), palette di base (0xbc), priorità (0xcf),
// blocco della palette (0xd7). La grafica nei nodi di visualizzazione sta in DisplayNodes; le altre istruzioni
// su viste e palette arrivano nella sessione 6.
//
// I record delle viste stanno nelle variabili dell'oggetto 0: la vista v è il record a es:[cs:[0x473] + v]
// (+0 flag, +1 modo, +2 nodo della finestra, +4 vista dopo, +6..+0x25 dati di creazione, +0x26..+0x28 asse
// della profondità, +0x2a..+0x2e spostamento della telecamera in sospeso). La lista delle viste parte da
// cs:[0x493]. I nodi di visualizzazione (0x26 byte) stanno nel segmento cs:[0x461]; la lista libera parte da
// cs:[0x463] ed è collegata dal campo +4.
object ViewStatements {
    const val MAIN_RECORD = 0x473
    const val VIEW_LIST = 0x493
    const val POOL = 0x45F // puntatore far; la parola del segmento è a 0x461
    const val FREE = 0x463
    const val PALETTE = 0x5A9 // 16 parole: R, G<<4|B
    const val BASE_PALETTE = 0x5E9

    fun register(statements: Array<Handler?>) {
        statements[0x46] = ::defineView
        statements[0xBC] = ::basePalette
        statements[0xCF] = ::priority
        statements[0xD7] = ::paletteLock
    }

    private fun esAddress(vm: ScriptVm, offset: Int): Int = vm.es * 16 + (offset and 0xFFFF)

    private fun nodeAddress(vm: ScriptVm, node: Int, offset: Int): Int =
        vm.global16(POOL + 2) * 16 + ((node + offset) and 0xFFFF)

    // Codice 0x1d59: il record della vista, il suo nodo della finestra (dalla lista libera), la voce nella lista
    // delle viste e l'asse della profondità.
    fun defineView(vm: ScriptVm): Boolean {
        val view = vm.fetch16()
        val record = (view + vm.global16(MAIN_RECORD)) and 0xFFFF
        fun at(offset: Int): Int = esAddress(vm, record + offset)

        vm.memory.write8(at(0), vm.memory.read8(at(0)) or 0x40)
        vm.memory.write8(at(1), vm.fetch8())
        for (index in 0 until 32) vm.memory.write8(at(6 + index), vm.fetch8())
        vm.cx = 0
        val node = (vm.global16(POOL) + vm.global16(FREE)) and 0xFFFF
        if (node == 0) throw FatalError(0xA)
        vm.setGlobal16(FREE, vm.memory.read16(nodeAddress(vm, node, 4)))
        vm.memory.write16(at(2), node)
        vm.memory.write16(nodeAddress(vm, node, 6), 0)
        vm.memory.write16(at(4), 0)
        vm.memory.write8(nodeAddress(vm, node, 1), vm.memory.read8(at(1)))
        val x = vm.memory.read16(at(0xE))
        val y = vm.memory.read16(at(0x10))
        vm.memory.write16(nodeAddress(vm, node, 0xC), x and 0xFFF0)
        vm.memory.write16(nodeAddress(vm, node, 0xE), y)
        vm.memory.write16(nodeAddress(vm, node, 0x10), 0x7FFF)
        vm.memory.write16(nodeAddress(vm, node, 0x16), ((x + vm.memory.read16(at(0x12))) and 0xFFFF) or 0xF)
        vm.memory.write16(nodeAddress(vm, node, 0x18), (y + vm.memory.read16(at(0x14))) and 0xFFFF)
        for (offset in listOf(0x2A, 0x2C, 0x2E)) vm.memory.write16(at(offset), 0)
        appendView(vm, view)
        vm.dx = crossProduct(vm, record)
        return CONTINUE
    }

    // Mette la vista in fondo alla lista delle viste.
    fun appendView(vm: ScriptVm, view: Int) {
        val main = vm.global16(MAIN_RECORD)
        vm.memory.write16(esAddress(vm, view + main + 4), 0)
        var previous = vm.global16(VIEW_LIST)
        if (previous == 0) {
            vm.setGlobal16(VIEW_LIST, view)
            return
        }
        while (true) {
            val next = vm.memory.read16(esAddress(vm, previous + main + 4))
            if (next == 0) break
            previous = next
        }
        vm.memory.write16(esAddress(vm, previous + main + 4), view)
    }

    // L'asse della profondità: il prodotto vettoriale dei due assi della vista (byte con segno a +0x20..+0x25)
    // nelle parole +0x26, +0x27, +0x28. Le parole si sovrappongono, come nell'originale.
    fun crossProduct(vm: ScriptVm, record: Int): Int {
        fun axis(offset: Int): Int = signed8(vm.memory.read8(esAddress(vm, record + offset)))
        var dx = 0
        val terms = listOf(
            0x26 to listOf(0x21, 0x25, 0x24, 0x22),
            0x27 to listOf(0x22, 0x23, 0x25, 0x20),
            0x28 to listOf(0x20, 0x24, 0x23, 0x21),
        )
        for ((destination, factors) in terms) {
            val (a1, b1, a2, b2) = factors
            dx = (axis(a1) * axis(b1) - axis(a2) * axis(b2)) and 0xFFFF
            vm.memory.write16(esAddress(vm, record + destination), dx)
        }
        return dx
    }

    // La palette cs:0x5a9 inviata alla scheda video (0x4a6a): qui si tiene la copia che si vedrà sullo schermo.
    fun programPalette(vm: ScriptVm) {
        val start = MemoryLayout.ENGINE_BASE + PALETTE
        vm.palette = vm.memory.bytes.copyOfRange(start, start + 32)
    }

    // Codice 0x4a28: su VGA (cs:[0x423]) e se non è bloccata da cs:[0x471], copia le 16 parole da linear + 2 nella
    // palette cs:0x5a9 e la invia; poi toglie il blocco.
    fun loadPaletteRecord(vm: ScriptVm, linear: Int) {
        if (vm.global8(0x423) != 0 && vm.global8(0x471) == 0) {
            for (index in 0 until 32) vm.setGlobal8(PALETTE + index, vm.memory.read8(linear + 2 + index))
            programPalette(vm)
        }
        vm.setGlobal8(0x471, 0)
    }

    // Codice 0x4adb: se non è bloccata, rimette la palette di base cs:0x5e9 (solo VGA).
    fun basePalette(vm: ScriptVm): Boolean {
        if (vm.evaluateKeep() == SKIP) return CONTINUE
        if (vm.global8(0x423) != 0 && vm.global8(0x471) == 0) {
            for (index in 0 until 32) vm.setGlobal8(PALETTE + index, vm.global8(BASE_PALETTE + index))
            programPalette(vm)
        }
        vm.setGlobal8(0x471, 0)
        return CONTINUE
    }

    fun priority(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setObject8(-0x2B, vm.dx)
        return CONTINUE
    }

    fun paletteLock(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(0x471, vm.dx)
        vm.setGlobal8(0x472, 1)
        return CONTINUE
    }
}
