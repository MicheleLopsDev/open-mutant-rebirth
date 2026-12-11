package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/errors.js e engine/vm.js (MIT).
// Per gli altri errori del riferimento bastano le eccezioni standard di Kotlin:
// IndexError -> IndexOutOfBoundsException, ValueError -> IllegalArgumentException,
// ZeroDivisionError -> ArithmeticException, KeyError -> NoSuchElementException.

// Una parte del motore originale che non è ancora stata portata. routine è il suo indirizzo o nome.
class NotPortedYet(val routine: String) : RuntimeException("Non ancora portato: $routine")

// 0x1550 -> 0x7534: il programma ripristina vettori, timer e modo video e torna a DOS.
open class ProgramExit(message: String) : RuntimeException(message)

// 0x85c2: il programma scrive "Erreur<codice> :<messaggio>", aspetta un tasto ed esce.
class FatalError(val code: Int, val text: String? = null) :
    ProgramExit(text ?: "fatal error 0x${hex(code)}")

// Qui l'originale aspetterebbe per sempre qualcosa che non può succedere.
class EngineHang(message: String) : RuntimeException(message)

// Qui l'originale va in crash: per esempio un record di palette mostrato come grafica (0x2360) fa tornare la
// routine all'indirizzo contenuto in SI.
class OriginalCrash(message: String) : RuntimeException(message)
