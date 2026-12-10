package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/render.js, classe EGAVideo (MIT).
// I 64 KB della memoria EGA a A000 come un indice di colore per pixel: il pixel p del byte b è l'elemento
// 8 * b + p (p = 0 è il pixel a sinistra, il bit 7 dei piani). Il gioco ci tiene tre pagine da 40 byte
// per riga: quella mostrata a 0, quella di lavoro a 0x2000 e quella di sfondo a 0x4000.
class EgaVideo {
    val pixels = ByteArray(0x10000 * 8)

    // I 200 x 320 indici di colore della pagina che comincia al byte offset, riga per riga.
    fun page(offset: Int, rows: Int = 200): ByteArray {
        val start = offset * 8
        return pixels.copyOfRange(start, start + rows * 320)
    }

    companion object {
        const val PAGE_DISPLAY = 0
        const val PAGE_WORK = 0x2000
        const val PAGE_LAYER = 0x4000
        const val BYTES_PER_ROW = 40
    }
}

// L'intervallo [start, stop) di una sequenza lunga length con le regole di Python che il riferimento
// conserva: un estremo negativo conta dalla fine, uno oltre i bordi si accorcia, stop < start è vuoto.
fun pixelRange(start: Int, stop: Int, length: Int): Pair<Int, Int> {
    fun clamp(value: Int): Int = when {
        value < 0 -> maxOf(value + length, 0)
        value > length -> length
        else -> value
    }
    val from = clamp(start)
    val to = clamp(stop)
    return Pair(from, if (to < from) from else to)
}
