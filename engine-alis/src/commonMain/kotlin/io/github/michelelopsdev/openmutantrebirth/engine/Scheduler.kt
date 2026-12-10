package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/vm.js, scheduler (codice 0x1590) (MIT).
object Scheduler {
    // Una passata sulla tabella degli oggetti, come fa lo scheduler a 0x15aa-0x1646. Come 0x1590, l'oggetto
    // dopo si prende dopo quello in cs:[0x381], riletto con la tabella cs:[0x449] dopo ogni turno: un oggetto
    // che si distrugge mette in cs:[0x381] il suo predecessore. Un cambio di livello fa ripartire la passata
    // dall'oggetto 0, senza la fine del frame.
    fun scriptPass(vm: ScriptVm) {
        var handle = vm.global16(0x381)
        while (true) {
            vm.objectGone = false
            vm.restartPass = false
            vm.bp = vm.global16((handle + vm.global16(0x449)) and 0xFFFF)
            objectTurn(vm)
            if (vm.restartPass) {
                handle = 0
                continue
            }
            handle = vm.global16((vm.global16(0x381) + vm.global16(0x449) + 4) and 0xFFFF)
            vm.setGlobal16(0x381, handle)
            if (handle == 0) return
        }
    }

    // Il turno di un oggetto (codice 0x15aa-0x1646).
    fun objectTurn(vm: ScriptVm) {
        vm.setGlobal8(0x50F, 0)
        vm.setGlobal8(0x496, 0)
        val flags = vm.object8(-0x24)
        if ((flags and 0x80) != 0 && (flags and 2) == 0) {
            val classFile = classFile(vm)
            if (vm.memory.read16(classFile.segment * 16 + classFile.offset + 0xA) != 0) {
                savePosition(vm)
                sideScript(vm, 0xA) // lo script degli eventi
                if (turnEnded(vm)) return
                moveAttached(vm)
            }
        }
        val active = vm.objectSigned8(-4)
        if (active == 0) return
        if (active < 0) vm.setObject8(-4, 1)
        vm.setObject8(-1, vm.object8(-1) - 1)
        if (vm.object8(-1) != 0) return
        savePosition(vm)
        val script = farPointerAt(vm, vm.objectAddress(-8))
        vm.ds = script.segment
        vm.si = script.offset
        vm.setGlobal8(0x496, vm.global8(0x496) + 1)
        vm.runScript()
        if (turnEnded(vm)) return
        vm.setObject16(-8, vm.si)
        val classFile = classFile(vm)
        if (vm.memory.read16(classFile.segment * 16 + classFile.offset + 6) != 0) {
            vm.setGlobal8(0x496, 0)
            sideScript(vm, 6) // lo script di ogni frame
            if (turnEnded(vm)) return
        }
        moveAttached(vm)
        vm.setObject8(-1, vm.object8(-2))
    }

    // Lo script degli eventi (intestazione +0xa) o di ogni frame (+6) della classe, se c'è.
    private fun sideScript(vm: ScriptVm, headerOffset: Int): Boolean {
        val classFile = classFile(vm)
        val relative = vm.memory.read16(classFile.segment * 16 + classFile.offset + headerOffset)
        if (relative == 0) return false
        vm.ds = classFile.segment
        vm.si = (classFile.offset + headerOffset + relative) and 0xFFFF
        vm.setGlobal16(0x4D1, vm.object16(-0xA))
        vm.runScript()
        if (!turnEnded(vm)) vm.setObject16(-0xA, vm.global16(0x4D1))
        return true
    }

    // L'oggetto si è distrutto o ha cambiato livello: del suo turno non si esegue più nulla.
    fun turnEnded(vm: ScriptVm): Boolean = vm.objectGone || vm.restartPass

    // Codice 0x2bc1: ricorda le parole di posizione +0, +2, +4, +6 dell'oggetto in cs:[0x477..0x47d].
    fun savePosition(vm: ScriptVm) {
        for (index in 0 until 4) vm.setGlobal16(0x477 + 2 * index, vm.object16(2 * index))
    }

    // Codice 0x2be2: se x, y o z sono cambiati, sposta della stessa quantità tutti gli elementi
    // di visualizzazione dell'oggetto. Sono una catena nel segmento cs:[0x461] che parte dal campo -0x18:
    // byte +0 stato (0 diventa 2), parole +0x16/+0x18/+0x1a posizione, parola +4 elemento dopo.
    fun moveAttached(vm: ScriptVm) {
        val deltas = listOf(
            (vm.object16(0) - vm.global16(0x477)) and 0xFFFF,
            (vm.object16(2) - vm.global16(0x479)) and 0xFFFF,
            (vm.object16(4) - vm.global16(0x47B)) and 0xFFFF,
        )
        if (deltas.all { it == 0 }) return
        val segment = vm.global16(0x461)
        var element = vm.object16(-0x18)
        while (element != 0) {
            val address = segment * 16 + element
            if (vm.memory.read8(address) == 0) vm.memory.write8(address, 2)
            for (axis in 0 until 3) {
                val field = address + 0x16 + 2 * axis
                vm.memory.write16(field, vm.memory.read16(field) + deltas[axis])
            }
            element = vm.memory.read16(address + 4)
        }
    }

    // Il file della classe dell'oggetto corrente: il puntatore far al campo -0x14 del record.
    private fun classFile(vm: ScriptVm): FarPointer = farPointerAt(vm, vm.objectAddress(-0x14))

    private fun farPointerAt(vm: ScriptVm, address: Int): FarPointer =
        FarPointer(vm.memory.read16(address + 2), vm.memory.read16(address))
}
