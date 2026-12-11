package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/vm.js, STATEMENTS ed EXPRESSIONS (MIT).

// Il gestore di un'istruzione o di un codice di espressione. Restituisce SKIP quando la routine
// originale scarta l'indirizzo di ritorno del chiamante (ADD SP,2 ; RET): il chiamante che aveva fatto
// una CALL ritorna subito; quando SKIP arriva all'interprete, l'esecuzione dello script finisce
// (lo script principale riprende da lì nel frame dopo). Altrimenti restituisce CONTINUE.
typealias Handler = (ScriptVm) -> Boolean

const val SKIP = true
const val CONTINUE = false

// Le tabelle dei gestori, indicizzate per codice (null = non ancora portato).
// Nel riferimento ogni modulo registra i suoi codici quando viene importato e l'ultimo vince:
// qui si registrano nello stesso ordine, in un posto solo.
object OpcodeTables {
    val statements = arrayOfNulls<Handler>(256)
    val expressions = arrayOfNulls<Handler>(256)

    init {
        FlowStatements.register(statements, expressions)
        Expressions.register(expressions)
        ObjectStatements.register(statements)
        LifeStatements.register(statements)
        ViewStatements.register(statements)
        DisplayNodes.register(statements)
        Search.register(statements)
        Sound.register(statements)
        IoStatements.register(statements)
    }
}
