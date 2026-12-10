package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/boot.js, classe Image (MIT).

// Un indirizzo x86 segmento:offset.
data class FarPointer(val segment: Int, val offset: Int)

// La memoria vista come segmento:offset. L'offset è a 16 bit e "gira" dentro il segmento.
class MemoryImage(size: Int = MemoryLayout.MEMORY_SIZE) {
    val memory = Memory(size)
    val bytes: ByteArray get() = memory.bytes

    fun read8(segment: Int, offset: Int): Int = memory.read8(linear(segment, offset))

    fun write8(segment: Int, offset: Int, value: Int) {
        memory.write8(linear(segment, offset), value and 0xFF)
    }

    fun read16(segment: Int, offset: Int): Int = read8(segment, offset) or (read8(segment, offset + 1) shl 8)

    fun write16(segment: Int, offset: Int, value: Int) {
        write8(segment, offset, value)
        write8(segment, offset + 1, value shr 8)
    }

    // La tabella dei vettori sta all'indirizzo 0: per ogni interrupt l'offset e poi il segmento.
    fun vector(number: Int): FarPointer = FarPointer(read16(0, 4 * number + 2), read16(0, 4 * number))

    fun setVector(number: Int, segment: Int, offset: Int) {
        write16(0, 4 * number, offset)
        write16(0, 4 * number + 2, segment)
    }

    private fun linear(segment: Int, offset: Int): Int = segment * 16 + unsigned16(offset)
}
