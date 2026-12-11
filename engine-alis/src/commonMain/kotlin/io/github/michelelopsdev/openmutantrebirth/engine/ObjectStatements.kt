package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_objects.js (MIT).
// Le istruzioni di base degli oggetti: chiamate che interrompono, accensione, posizione e velocità, la lista dei
// risultati, i messaggi, le tabelle delle direzioni e i campi semplici.
object ObjectStatements {
    fun register(statements: Array<Handler?>) {
        // 0x42: il turno dell'oggetto finisce qui; lo script riprende dall'istruzione dopo nel frame successivo.
        statements[0x42] = { SKIP }
        statements[0x30] = { vm -> interruptCall(vm, 1) }
        statements[0x31] = { vm -> interruptCall(vm, 2) }
        statements[0x32] = { vm -> interruptCall(vm, 3) }
        statements[0x33] = ::resume
        // 0x34: cs:[0x48d] da un'espressione.
        statements[0x34] = { vm ->
            if (vm.evaluate() != SKIP) vm.setGlobal16(0x48D, vm.dx)
            CONTINUE
        }
        statements[0x61] = ::send
        // 0x3f: l'oggetto si spegne (byte -4); dentro una chiamata (cs:[0x496]) il turno finisce.
        statements[0x3F] = { vm ->
            vm.setObject8(-4, 0)
            if (vm.global8(0x496) != 0) SKIP else CONTINUE
        }
        // 0x4c: la posizione dell'oggetto (parole 0, 2, 4); 0x4d la sposta di tanto.
        statements[0x4C] = { vm -> position(vm, add = false) }
        statements[0x4D] = { vm -> position(vm, add = true) }
        // 0x47: la vista dell'oggetto (parola -0x16) dallo script.
        statements[0x47] = { vm ->
            vm.setObject16(-0x16, vm.fetch16())
            CONTINUE
        }
        // 0x62 e 0x64: spengono i bit 0 e 1 del byte di stato -0x24.
        statements[0x62] = { vm -> clearStateBits(vm, 0x01) }
        statements[0x64] = { vm -> clearStateBits(vm, 0x02) }
        // 0x66: svuota la coda dei messaggi (fine = inizio) e spegne il bit 7 del byte di stato.
        statements[0x66] = { vm ->
            vm.setObject16(-0x1E, vm.object16(-0x1C))
            clearStateBits(vm, 0x80)
        }
        // 0x6A: quanti tick dura un frame (cs:[0x512]), da un'espressione.
        statements[0x6A] = { vm ->
            if (vm.evaluate() != SKIP) vm.setGlobal8(0x512, vm.dx)
            CONTINUE
        }
        statements[0x35] = { vm -> setActive(vm, 0) }
        statements[0x3E] = { vm -> setActive(vm, 1) }
        statements[0x3A] = { vm ->
            vm.setGlobal8(0x4B4, 0)
            CONTINUE
        }
        statements[0x3B] = { CONTINUE }
        // 0x43: torna dalla sottoroutine (solo nello script principale) e chiude il turno.
        statements[0x43] = { vm ->
            if (vm.global8(0x496) != 0) FlowStatements.ret(vm)
            SKIP
        }
        // 0x51: la scatola dell'oggetto (-0x1a) da un'espressione; 0x52 la toglie.
        statements[0x51] = { vm ->
            if (vm.evaluate() != SKIP) vm.setObject16(-0x1A, vm.dx)
            CONTINUE
        }
        statements[0x52] = { vm -> setObjectWord(vm, -0x1A, 0xFFFF) }
        statements[0x57] = ::nextResult
        statements[0x60] = ::firstResult
        statements[0x58] = ::previousResult
        // 0x67: la prossima ricerca raccoglie tutti gli oggetti, non solo il primo.
        statements[0x67] = { vm ->
            vm.setGlobal8(0x50F, 1)
            CONTINUE
        }
        // 0x63: rifiuta i messaggi e svuota la coda; 0x65 accende il bit 1 del byte di stato.
        statements[0x63] = { vm ->
            vm.setObject8(-0x24, vm.object8(-0x24) or 1)
            vm.setObject16(-0x1E, vm.object16(-0x1C))
            clearStateBits(vm, 0x80)
        }
        statements[0x65] = { vm ->
            vm.setObject8(-0x24, vm.object8(-0x24) or 2)
            CONTINUE
        }
        statements[0x6F] = ::copyBytes
        statements[0x83] = { vm ->
            if (vm.evaluate() != SKIP) vm.setObject16(-0x2A, vm.dx)
            CONTINUE
        }
        statements[0x5F] = ::setDirection
        // 0x89: salta una tabella di n + 1 voci da 3 byte.
        statements[0x89] = { vm ->
            val entries = vm.fetch8()
            vm.si = (vm.si + 3 * entries + 3) and 0xFFFF
            CONTINUE
        }
        statements[0x8A] = { vm -> setObjectWord(vm, -0x20, vm.fetch16()) }
        statements[0x8C] = { vm -> towards(vm, largest = true) }
        statements[0x8D] = { vm -> towards(vm, largest = false) }
        statements[0x90] = ::moveByVelocity
        statements[0x91] = ::copyFive
        statements[0x92] = { vm -> setObjectWord(vm, -0x22, vm.fetch16()) }
        // 0x99-0x9b: lo specchio dell'oggetto (byte -3): cambia, acceso, spento.
        statements[0x99] = { vm -> setObjectByte(vm, -3, vm.object8(-3) xor 1) }
        statements[0x9A] = { vm -> setObjectByte(vm, -3, 1) }
        statements[0x9B] = { vm -> setObjectByte(vm, -3, 0) }
        statements[0x9F] = { vm -> setObjectByte(vm, -0x25, 0) }
        statements[0xA0] = { vm -> setObjectByte(vm, -0x25, 0xFF) }
    }

    const val RESULTS = 0x96A
    const val BUILTIN_DIRECTIONS = 0x55FA // byte del numero, poi voci da 3 byte

    private fun setObjectWord(vm: ScriptVm, offset: Int, value: Int): Boolean {
        vm.setObject16(offset, value)
        return CONTINUE
    }

    private fun setObjectByte(vm: ScriptVm, offset: Int, value: Int): Boolean {
        vm.setObject8(offset, value)
        return CONTINUE
    }

    fun recordOfHandle(vm: ScriptVm, handle: Int): Int = vm.global16((vm.global16(0x449) + handle) and 0xFFFF)

    // L'indirizzo lineare del file della classe dell'oggetto corrente.
    private fun classAddress(vm: ScriptVm): Int {
        val pointer = vm.objectAddress(-0x14)
        return vm.memory.read16(pointer + 2) * 16 + vm.memory.read16(pointer)
    }

    // 0x35 / 0x3e: spegne o accende (byte -4) l'oggetto con l'handle dato, se l'handle non è negativo.
    private fun setActive(vm: ScriptVm, value: Int): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        if (vm.dx and 0x8000 == 0) vm.memory.write8(vm.es * 16 + ((recordOfHandle(vm, vm.dx) - 4) and 0xFFFF), value)
        return CONTINUE
    }

    // 0x60 (0x3d13): riporta il cursore cs:[0x4f9] all'inizio della lista e scrive il primo risultato.
    fun firstResult(vm: ScriptVm): Boolean {
        vm.setGlobal16(0x4F9, RESULTS)
        return nextResult(vm)
    }

    // 0x57 (0x3cde): il risultato sotto il cursore in una destinazione; il cursore va avanti se non è la fine.
    fun nextResult(vm: ScriptVm): Boolean {
        vm.dx = vm.global16(vm.global16(0x4F9))
        if (vm.dx and 0x8000 == 0) vm.setGlobal16(0x4F9, vm.global16(0x4F9) + 2)
        return FlowStatements.destination(vm, FlowStatements.destinationStore)
    }

    // 0x58: il risultato prima del cursore, o -1 all'inizio della lista.
    private fun previousResult(vm: ScriptVm): Boolean {
        if (vm.global16(0x4F9) == RESULTS) {
            vm.dx = 0xFFFF
        } else {
            vm.setGlobal16(0x4F9, vm.global16(0x4F9) - 2)
            vm.dx = vm.global16(vm.global16(0x4F9))
        }
        return FlowStatements.destination(vm, FlowStatements.destinationStore)
    }

    // 0x6f: copia count - 1 byte dello script nelle variabili dell'oggetto.
    private fun copyBytes(vm: ScriptVm): Boolean {
        val destination = vm.fetch16()
        val count = vm.fetch16()
        for (k in 0 until count - 1) vm.setObject8((destination + k) and 0xFFFF, vm.fetch8())
        return CONTINUE
    }

    // 0x91: copia 5 byte dello script nelle variabili dell'oggetto.
    private fun copyFive(vm: ScriptVm): Boolean {
        val destination = vm.fetch16()
        for (k in 0 until 5) vm.setObject8((destination + k) and 0xFFFF, vm.fetch8())
        return CONTINUE
    }

    // L'indirizzo lineare della tabella delle direzioni: un byte (voci - 1), poi voci da 3 byte (passi x, y, z);
    // quella della classe (campo -0x20) o quella del motore.
    private fun directionTable(vm: ScriptVm): Int {
        val table = vm.object16(-0x20)
        return if (table != 0) classAddress(vm) + table else 0x10400 + BUILTIN_DIRECTIONS
    }

    // 0x5f: la velocità (byte +9..+0xb) dalla voce di una tabella delle direzioni.
    private fun setDirection(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        val entry = directionTable(vm) + 1 + 3 * vm.dx
        for (k in 0 until 3) vm.setObject8(9 + k, vm.memory.read8(entry + k))
        return CONTINUE
    }

    // 0x90: sposta l'oggetto della sua velocità.
    private fun moveByVelocity(vm: ScriptVm): Boolean {
        listOf(0, 2, 4).forEachIndexed { k, offset -> vm.setObject16(offset, vm.object16(offset) + signed8(vm.object8(9 + k))) }
        return CONTINUE
    }

    // Codice 0x55a7: il prodotto scalare a 32 bit di una voce da 3 byte con d in cs:[0x3a9..0x3ac]; restituisce il
    // valore senza segno e DX come lo lascia la routine.
    private fun dot(vm: ScriptVm, entry: Int, d: List<Int>): Pair<Long, Int> {
        var sum = 0L
        var dx = if (signed8(vm.memory.read8(entry)) < 0) 0xFFFF else 0
        for (k in 0 until 3) {
            val step = signed8(vm.memory.read8(entry + k))
            if (step != 0) {
                val product = step.toLong() * d[k]
                dx = product.floorDiv(0x10000L).toInt() and 0xFFFF
                sum = (sum + product) and 0xFFFFFFFFL
            }
        }
        vm.setGlobal16(0x3A9, sum.toInt())
        vm.setGlobal16(0x3AB, (sum ushr 16).toInt())
        return Pair(sum, dx)
    }

    // Codici 0x564a / 0x56be: sceglie la voce della tabella delle direzioni con il prodotto scalare più grande
    // (0x8c) o più piccolo (0x8d) con il vettore verso un altro oggetto.
    private fun towards(vm: ScriptVm, largest: Boolean): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        if (vm.dx == 0xFFFF) return CONTINUE
        val target = recordOfHandle(vm, vm.dx)
        val d = listOf(0, 2, 4).map { offset ->
            signed16(vm.memory.read16(vm.es * 16 + ((target + offset) and 0xFFFF)) - vm.object16(offset))
        }
        d.forEachIndexed { k, value -> vm.setGlobal16(0x4E5 + 2 * k, value) }
        val table = directionTable(vm)
        // cs:[0x395] tiene l'offset della voce scelta nel suo segmento (file della classe o motore)
        val segmentBase = if (vm.object16(-0x20) != 0) vm.memory.read16(vm.objectAddress(-0x14) + 2) * 16 else 0x10400
        var cx = vm.memory.read8(table) + 1
        vm.setObject8(8, cx)
        var best = if (largest) 0x80000000L else 0x7FFFFFFFL
        vm.setGlobal16(0x3AD, best.toInt())
        vm.setGlobal16(0x3AF, (best ushr 16).toInt())
        var entry = table + 1
        while (cx != 0) {
            val (value, dx) = dot(vm, entry, d)
            vm.dx = dx
            val better = if (largest) value.toInt() > best.toInt() else value.toInt() < best.toInt()
            if (better) {
                best = value
                vm.setGlobal16(0x3AD, value.toInt())
                vm.setGlobal16(0x3AF, (value ushr 16).toInt())
                vm.setGlobal16(0x397, cx)
                vm.setGlobal16(0x395, entry - segmentBase)
            }
            entry += 3
            cx -= 1
        }
        vm.cx = vm.global16(0x397)
        vm.setObject8(8, vm.object8(8) - (vm.cx and 0xFF))
        val chosen = segmentBase + vm.global16(0x395)
        for (j in 0 until 3) vm.setObject8(9 + j, vm.memory.read8(chosen + j))
        return CONTINUE
    }

    // 0x30-0x32: una chiamata che interrompe lo script. Nello script principale (cs:[0x496]) è una chiamata normale,
    // con l'indirizzo di ritorno salvato una volta sola a -0xc. In uno script laterale il punto di arrivo diventa il
    // nuovo inizio dello script principale (-8), che riparte nel frame dopo; il vecchio inizio si salva a -0xc.
    private fun interruptCall(vm: ScriptVm, size: Int): Boolean {
        val distance = FlowStatements.offset(vm, size)
        val after = vm.si
        val target = (after + distance) and 0xFFFF
        if (vm.global8(0x496) != 0) {
            if (vm.object16(-0xC) == 0) {
                val pointer = (vm.object16(-0xA) - 2) and 0xFFFF
                vm.setObject16(-0xA, pointer)
                vm.memory.write16(vm.objectAddress(pointer), after)
                vm.setObject16(-0xC, pointer)
            } else {
                vm.setObject16(-0xA, vm.object16(-0xC))
            }
            vm.si = target
            return CONTINUE
        }
        if (vm.object16(-0xC) == 0) {
            val pointer = (vm.global16(0x4D1) - 2) and 0xFFFF
            vm.setGlobal16(0x4D1, pointer)
            vm.setObject16(-0xC, pointer)
            vm.memory.write16(vm.objectAddress(pointer), vm.object16(-8))
        } else {
            vm.setGlobal16(0x4D1, vm.object16(-0xC))
        }
        vm.setObject16(-8, target)
        vm.setObject8(-4, 1)
        vm.setObject8(-1, 1)
        return CONTINUE
    }

    // 0x33: torna da una chiamata che interrompe (-0xc), o da una sottoroutine normale se non ce n'è.
    private fun resume(vm: ScriptVm): Boolean {
        val saved = vm.object16(-0xC)
        if (saved == 0) return FlowStatements.ret(vm)
        vm.setObject16(-0xC, 0)
        if (vm.global8(0x496) != 0) {
            vm.si = vm.memory.read16(vm.objectAddress(saved))
            vm.setObject16(-0xA, saved + 2)
        } else {
            vm.setObject16(-8, vm.memory.read16(vm.objectAddress(saved)))
            vm.setGlobal16(0x4D1, saved + 2)
        }
        return CONTINUE
    }

    // 0x61: manda n + 1 parole all'oggetto con l'handle dato, nella sua coda dei messaggi (-0x1c la fine, -0x1e
    // l'inizio; la coda gira dentro le [classe+0x16] byte sotto -0x34). Con l'handle -1, un oggetto che non c'è o
    // che rifiuta i messaggi (bit 0 di -0x24) le parole si valutano soltanto; a coda piena il resto si scarta.
    // Alla fine il bit 7 di -0x24 dice che ci sono messaggi. CX = 0, il contatore del LOOP.
    private fun send(vm: ScriptVm): Boolean {
        val count = vm.fetch8() + 1
        if (vm.evaluate() == SKIP) return CONTINUE
        val handle = vm.dx
        val record = if (handle != 0xFFFF) vm.global16((vm.global16(0x449) + handle) and 0xFFFF) else 0
        fun address(offset: Int) = vm.es * 16 + ((record + offset) and 0xFFFF)
        fun discard(times: Int) {
            repeat(times) { if (vm.evaluate() == SKIP) return }
        }
        if (handle == 0xFFFF || record == 0 || vm.memory.read8(address(-0x24)) and 1 != 0) {
            discard(count)
            vm.cx = 0
            return CONTINUE
        }
        var word = vm.memory.read16(address(-0x1C))
        val classFile = vm.es * 16 + ((record - 0x14) and 0xFFFF)
        val size = vm.memory.read16(vm.memory.read16(classFile + 2) * 16 + vm.memory.read16(classFile) + 0x16)
        for (k in 0 until count) {
            if (vm.evaluate() == SKIP) return CONTINUE
            vm.setGlobal16(0x393, word)
            val position = word
            word = (word + 2) and 0xFFFF
            if (signed16(word) >= -0x34) word = (word - size) and 0xFFFF
            if (word == vm.memory.read16(address(-0x1E))) {
                vm.memory.write16(address(-0x1C), word)
                discard(count - k - 1)
                vm.cx = 0
                return CONTINUE
            }
            vm.memory.write16(address(position), vm.dx)
        }
        vm.memory.write16(address(-0x1C), word)
        vm.memory.write8(address(-0x24), vm.memory.read8(address(-0x24)) or 0x80)
        vm.cx = 0
        return CONTINUE
    }

    private fun position(vm: ScriptVm, add: Boolean): Boolean {
        for (offset in listOf(0, 2, 4)) {
            if (vm.evaluate() == SKIP) return CONTINUE
            vm.setObject16(offset, if (add) vm.object16(offset) + vm.dx else vm.dx)
        }
        return CONTINUE
    }

    private fun clearStateBits(vm: ScriptVm, bits: Int): Boolean {
        vm.setObject8(-0x24, vm.object8(-0x24) and bits.inv())
        return CONTINUE
    }
}
