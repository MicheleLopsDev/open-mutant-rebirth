package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/render.js, palette e pagina CGA (MIT).
// Una palette è un IntArray di 48 valori da 0 a 255: rosso, verde e blu del colore 0, poi del colore 1...
object Palette {
    const val EGA_PALETTE_TABLE = 0x9494 // i colori impostati al cambio di modo (0x93cc -> 0x94b4)

    // Un valore di attributo a 6 bit come lo mostra un monitor EGA nei modi a 200 righe: bit 0-2 blu, verde,
    // rosso; bit 4 intensità; il colore 6 è marrone.
    fun egaRgb(value: Int): IntArray {
        val intensity = if ((value and 0x10) != 0) 0x55 else 0
        val red = (if ((value and 4) != 0) 0xAA else 0) + intensity
        val blue = (if ((value and 1) != 0) 0xAA else 0) + intensity
        var green = (if ((value and 2) != 0) 0xAA else 0) + intensity
        if ((value and 0x17) == 0x06) green = 0x55
        return intArrayOf(red, green, blue)
    }

    // 0x94b4: i 16 valori del controller degli attributi calcolati da 16 parole di palette (byte 0 rosso,
    // byte 1 verde << 4 | blu, livelli 0-7): un rosso qualsiasi -> 4, verde -> 2, blu -> 1, un livello da 4
    // in su -> intensità 0x10; 0x111 / 0x222 -> 0x10 (grigio scuro), 0x444 -> 7, 0x420 -> 6 (marrone).
    fun egaAttributes(memory: Memory, table: Int = EGA_PALETTE_TABLE): IntArray = IntArray(16) { index ->
        val high = memory.read8(MemoryLayout.ENGINE_BASE + table + 2 * index)
        val low = memory.read8(MemoryLayout.ENGINE_BASE + table + 2 * index + 1)
        val word = (high shl 8) or low
        var attribute = 0
        if ((high and 7) != 0) attribute = attribute or 4
        if ((high and 4) != 0) attribute = attribute or 0x10
        if ((low and 0x70) != 0) attribute = attribute or 2
        if ((low and 0x40) != 0) attribute = attribute or 0x10
        if ((low and 7) != 0) attribute = attribute or 1
        if ((low and 4) != 0) attribute = attribute or 0x10
        when (word) {
            0x111, 0x222 -> attribute = 0x10
            0x444 -> attribute = 7
            0x420 -> attribute = 6
        }
        attribute
    }

    // Una parola di palette (byte 0 rosso, byte 1 verde << 4 | blu, livelli 0-7) come la mostra il DAC VGA
    // (0x9592: livello * 8 nel DAC a 6 bit).
    fun vgaRgb(first: Int, second: Int): IntArray =
        intArrayOf(first and 7, (second shr 4) and 7, second and 7).map { level -> (level * 8 * 255 + 31) / 63 }.toIntArray()

    // I 16 colori mostrati. EGA (cs:[0x423] = 0): gli attributi impostati una volta al cambio di modo dalla
    // tabella cs:0x9494; il gioco non li cambia mai. VGA (cs:[0x423] = 1): il DAC, dall'ultima palette inviata
    // (vm.palette); senza, da cs:[0x5a9], e se è tutta zero dalla tabella del cambio di modo.
    fun colours(memory: Memory, sent: ByteArray? = null): IntArray {
        val output = IntArray(48)
        if (memory.read8(MemoryLayout.ENGINE_BASE + 0x423) == 1) {
            val words = sent ?: run {
                val start = MemoryLayout.ENGINE_BASE + 0x5A9
                val current = memory.bytes.copyOfRange(start, start + 32)
                if (current.any { it.toInt() != 0 }) current
                else memory.bytes.copyOfRange(MemoryLayout.ENGINE_BASE + EGA_PALETTE_TABLE, MemoryLayout.ENGINE_BASE + EGA_PALETTE_TABLE + 32)
            }
            for (index in 0 until 16) {
                vgaRgb(words[2 * index].toInt() and 0xFF, words[2 * index + 1].toInt() and 0xFF).copyInto(output, 3 * index)
            }
            return output
        }
        val attributes = egaAttributes(memory)
        for (index in 0 until 16) egaRgb(attributes[index]).copyInto(output, 3 * index)
        return output
    }

    // I colori del modo CGA 4 ad alta intensità: sfondo nero, poi la palette 0 (verde, rosso, giallo chiari) o 1
    // (ciano, magenta chiari, bianco); fino a 16 colori.
    fun cgaRgb(which: Int = 1): IntArray {
        val foreground = if (which == 0) {
            intArrayOf(0x55, 0xFF, 0x55, 0xFF, 0x55, 0x55, 0xFF, 0xFF, 0x55)
        } else {
            intArrayOf(0x55, 0xFF, 0xFF, 0xFF, 0x55, 0xFF, 0xFF, 0xFF, 0xFF)
        }
        val output = IntArray(48)
        foreground.copyInto(output, 3)
        return output
    }

    // Gli indici di colore (200 righe di 320) di una pagina con la disposizione CGA all'indirizzo lineare base.
    fun cgaPage(memory: Memory, base: Int = CgaRender.SCREEN): ByteArray {
        val output = ByteArray(64000)
        for (y in 0 until 200) {
            val row = base + (if ((y and 1) != 0) 0x2000 else 0) + 80 * (y shr 1)
            for (column in 0 until 80) {
                val byte = memory.read8(row + column)
                val first = 320 * y + 4 * column
                for (pixel in 0 until 4) output[first + pixel] = ((byte shr (6 - 2 * pixel)) and 3).toByte()
            }
        }
        return output
    }
}
