package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_objects.js (MIT).
// Per ora solo le istruzioni che usa l'introduzione.
object ObjectStatements {
    fun register(statements: Array<Handler?>) {
        // 0x42: il turno dell'oggetto finisce qui; lo script riprende dall'istruzione dopo nel frame successivo.
        statements[0x42] = { SKIP }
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

    private fun clearStateBits(vm: ScriptVm, bits: Int): Boolean {
        vm.setObject8(-0x24, vm.object8(-0x24) and bits.inv())
        return CONTINUE
    }
}
