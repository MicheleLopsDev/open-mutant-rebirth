package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/memory.js (MIT).
// La memoria del PC: un array di byte con la disposizione originale.
// Un indirizzo da 0 a size - 1 è il byte lì; uno negativo, da -size a -1, conta dalla fine.
// Le parole sono little endian e si scrivono un byte alla volta, il basso per primo:
// una parola scritta sull'ultimo byte scrive il byte basso e poi dà errore, come nel riferimento.
class Memory(val bytes: ByteArray) {
    constructor(size: Int) : this(ByteArray(size))

    val size: Int get() = bytes.size

    fun read8(address: Int): Int = bytes[index(address)].toInt() and 0xFF

    fun readSigned8(address: Int): Int = signed8(read8(address))

    fun read16(address: Int): Int = read8(address) or (read8(address + 1) shl 8)

    fun readSigned16(address: Int): Int = signed16(read16(address))

    fun write8(address: Int, value: Int) {
        bytes[index(address)] = (value and 0xFF).toByte()
    }

    fun write16(address: Int, value: Int) {
        write8(address, value)
        write8(address + 1, value shr 8)
    }

    private fun index(address: Int): Int {
        if (address in 0 until size) return address
        if (address < 0 && address >= -size) return address + size
        throw IndexOutOfBoundsException("memory address out of range")
    }
}
