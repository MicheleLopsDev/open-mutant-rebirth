package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/errors.js e engine/boot.js (MIT).
// Solo le operazioni dove JavaScript e Kotlin si comportano in modo diverso.
// Divisione e modulo verso meno infinito sono floorDiv e mod della libreria standard:
// con zero come divisore lanciano già ArithmeticException.

// Scorrimento aritmetico a destra anche oltre i 32 bit: in JavaScript >> taglierebbe a 32 bit.
fun shiftRight(value: Long, count: Int): Long {
    require(count >= 0) { "negative shift count" }
    return value shr count
}

// Esadecimale minuscolo senza prefisso, con gli zeri a sinistra fino a width caratteri (il meno conta).
fun hex(value: Int, width: Int = 0): String {
    if (value < 0) return "-" + (-value).toString(16).padStart(width - 1, '0')
    return value.toString(16).padStart(width, '0')
}

fun unsigned16(value: Int): Int = value and 0xFFFF

fun signed8(value: Int): Int {
    val byte = value and 0xFF
    return if (byte >= 128) byte - 256 else byte
}

fun signed16(value: Int): Int {
    val word = value and 0xFFFF
    return if (word >= 32768) word - 65536 else word
}
