package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.MemoryLayout
import io.github.michelelopsdev.openmutantrebirth.engine.ProgramData
import io.github.michelelopsdev.openmutantrebirth.engine.hex
import java.io.File

// La prima differenza fra la memoria del riferimento e la nostra.
data class MemoryDifference(val address: Int, val expected: Int, val found: Int, val differentBytes: Int) {
    fun describe(): String {
        val engineOffset = address - MemoryLayout.ENGINE_BASE
        val place = if (engineOffset in 0..0xFFFF) {
            val table = ProgramData.tables().firstOrNull { engineOffset in it.offset until it.offset + it.bytes.size }
            "${hex(MemoryLayout.ENGINE_SEGMENT, 4)}:${hex(engineOffset, 4)}" + (table?.let { " (${it.name})" } ?: "")
        } else {
            "${hex(address shr 4, 4)}:${hex(address and 0xF, 4)}"
        }
        return "Primo byte diverso a ${hex(address, 6)}, $place: atteso ${hex(expected, 2)}, trovato ${hex(found, 2)}. " +
            "Byte diversi in tutto: $differentBytes."
    }
}

// Un'immagine della memoria salvata dal motore di riferimento (tools-extractor/reference/dump-reference.mjs).
class ReferenceImage(private val bytes: ByteArray) {
    // null se le due memorie sono identiche byte per byte.
    fun firstDifference(ours: ByteArray): MemoryDifference? {
        require(ours.size == bytes.size) { "Dimensioni diverse: riferimento ${bytes.size} byte, nostra ${ours.size}" }
        var first = -1
        var count = 0
        for (address in bytes.indices) {
            if (bytes[address] != ours[address]) {
                if (first < 0) first = address
                count++
            }
        }
        if (first < 0) return null
        return MemoryDifference(first, bytes[first].toInt() and 0xFF, ours[first].toInt() and 0xFF, count)
    }

    companion object {
        fun read(file: File): ReferenceImage = ReferenceImage(file.readBytes())
    }
}
