package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/errors.js (MIT).
// Per gli altri errori del riferimento bastano le eccezioni standard di Kotlin:
// IndexError -> IndexOutOfBoundsException, ValueError -> IllegalArgumentException,
// ZeroDivisionError -> ArithmeticException, KeyError -> NoSuchElementException.

// Una parte del motore originale che non è ancora stata portata. routine è il suo indirizzo o nome.
class NotPortedYet(val routine: String) : RuntimeException("Non ancora portato: $routine")
