package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_objects.js (MIT).
// Per ora solo l'istruzione 0x42; le altre istruzioni sugli oggetti arrivano nella sessione 6.
object ObjectStatements {
    fun register(statements: Array<Handler?>) {
        // 0x42: il turno dell'oggetto finisce qui; lo script riprende dall'istruzione dopo nel frame successivo.
        statements[0x42] = { SKIP }
    }
}
