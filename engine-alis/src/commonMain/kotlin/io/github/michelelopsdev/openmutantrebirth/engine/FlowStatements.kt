package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_flow.js (MIT).
// Per ora solo le funzioni che servono all'avvio: le istruzioni di flusso arrivano nella fase 2.
object FlowStatements {
    // I byte della stringa che comincia all'indirizzo lineare, fino allo zero escluso.
    fun cstring(memory: Memory, linear: Int): ByteArray {
        var length = 0
        while (memory.read8(linear + length) != 0) length += 1
        return ByteArray(length) { memory.read8(linear + it).toByte() }
    }

    // Ogni byte diventa il carattere con lo stesso codice (Latin-1).
    fun latin1(bytes: ByteArray): String = buildString {
        for (byte in bytes) append((byte.toInt() and 0xFF).toChar())
    }

    // Codice 0x1b80: il numero con segno in decimale a cs:[di], terminato da zero, senza zeri a sinistra.
    // cs:[0x38f] diventa 1 alla prima cifra diversa da zero. Restituisce il testo senza lo zero finale.
    fun formatNumber(vm: ScriptVm, value: Int, di: Int): ByteArray {
        vm.setGlobal16(0x38F, 0)
        val digits = mutableListOf<Int>()
        var dx = value and 0xFFFF
        if ((dx and 0x8000) != 0) {
            digits.add(0x2D)
            dx = -dx and 0xFFFF
        }
        for (position in 0 until 5) {
            // La tabella delle potenze di dieci a cs:0x1c04: 10000, 1000, 100, 10, 1.
            val step = vm.global16(0x1C04 + 2 * position)
            var digit = 0x30
            while (true) {
                dx = (dx - step) and 0xFFFF
                if ((dx and 0x8000) != 0) {
                    dx = (dx + step) and 0xFFFF
                    break
                }
                digit += 1
            }
            digit = digit and 0xFF
            if (digit == 0x30) {
                if (vm.global16(0x38F) == 0 && position != 4) continue
            } else {
                vm.setGlobal16(0x38F, 1)
            }
            digits.add(digit)
        }
        digits.add(0)
        digits.forEachIndexed { index, byte -> vm.setGlobal8((di + index) and 0xFFFF, byte) }
        return ByteArray(digits.size - 1) { digits[it].toByte() }
    }
}
