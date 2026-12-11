package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_objects.js (MIT).
// Per ora solo le istruzioni che usa l'introduzione.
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
