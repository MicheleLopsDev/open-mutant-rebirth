package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/render.js, parte CGA (MIT).
// Sul percorso CGA (cs:[0x422] = 0) le pagine stanno nella memoria normale, con la disposizione della
// memoria CGA: 2 bit per pixel, il pixel a sinistra nei bit 7-6, 80 byte per riga, righe pari da 0 e dispari
// da 0x2000. La pagina di lavoro è al segmento cs:[0x3ff], quella di sfondo a cs:[0x657]:[0x655], quella
// mostrata a B800. Una bitmap convertita per CGA (0x80d4) ha, ogni 4 pixel, un byte di pixel (tipo 2)
// o una parola: byte della maschera (3 per un pixel trasparente) e byte dei pixel (tipo 0).
// Routine: 0xd12c cancella, 0xc199 disegna un nodo, 0xd074 copia sullo schermo, 0xd1ce copia dallo sfondo.
object CgaRender {
    const val FILL_BYTES = 0xC160 // colore 0-3 -> byte di quattro pixel
    const val REVERSE = 0xC060 // byte con i suoi quattro pixel in ordine inverso
    const val SCREEN = 0xB8000

    // Il byte del pixel (x, y) in una pagina CGA: 80 * (y >> 1) + (x >> 2), + 0x2000 sulle righe dispari
    // (0xd135, 0xc287).
    fun rowOffset(x: Int, y: Int): Int {
        val offset = (80 * (y shr 1) + (x shr 2)) and 0xFFFF
        return if ((y and 1) != 0) offset xor 0x2000 else offset
    }

    // Il passo di riga dei cicli CGA: aggiunge il salto e cambia 0x2000; torna indietro di 80 byte se il
    // risultato è una riga dispari.
    fun nextRow(offset: Int, skip: Int): Int {
        val next = ((offset + skip) and 0xFFFF) xor 0x2000
        return if ((next and 0x2000) != 0) (next - 0x50) and 0xFFFF else next
    }

    // Il ciclo delle righe di 0xd12c / 0xd074: righe y0..y1, words parole per riga dal byte x >> 2.
    private fun rows(x: Int, y0: Int, y1: Int, words: Int, write: (offset: Int, count: Int) -> Unit) {
        var offset = rowOffset(x, y0)
        val count = ((y1 - y0 + 1) and 0xFFFF).let { if (it == 0) 0x10000 else it }
        val skip = (80 - 2 * words) and 0xFFFF
        repeat(count) {
            write(offset, 2 * words)
            offset = nextRow((offset + 2 * words) and 0xFFFF, skip)
        }
    }

    // 0xd12c: azzera il rettangolo cs:[0x497..0x49d] della pagina di lavoro, cs:[0x49f] parole per riga.
    fun clear(vm: ScriptVm) {
        val base = vm.global16(0x3FF) * 16
        val bytes = vm.memory.bytes
        rows(vm.global16(0x497), vm.global16(0x499), vm.global16(0x49D), vm.global16(0x49F)) { offset, count ->
            for (index in 0 until count) bytes[base + ((offset + index) and 0xFFFF)] = 0
        }
    }

    // 0xd074: copia il rettangolo dalla pagina di lavoro a quella mostrata a B800, agli stessi offset.
    fun copyToScreen(vm: ScriptVm) {
        val source = vm.global16(0x3FF) * 16
        val bytes = vm.memory.bytes
        rows(vm.global16(0x497), vm.global16(0x499), vm.global16(0x49D), vm.global16(0x49F)) { offset, count ->
            for (index in 0 until count) {
                val at = (offset + index) and 0xFFFF
                bytes[SCREEN + at] = bytes[source + at]
            }
        }
    }

    // 0xd1ce: copia le righe cs:[0x4bf..0x4c3] del rettangolo di ritaglio dalla pagina di sfondo a quella di
    // lavoro, dal byte [0x4bd] >> 2 ma per cs:[0x49f] parole per riga (la larghezza del rettangolo da
    // ridisegnare, non di quello di ritaglio). Il passo di riga si decide sull'offset della sorgente.
    fun copyLayer(vm: ScriptVm) {
        val destinationBase = vm.global16(0x3FF) * 16
        val sourceBase = vm.global16(0x657) * 16
        val bytes = vm.memory.bytes
        var destination = rowOffset(vm.global16(0x4BD), vm.global16(0x4BF))
        var source = (destination + vm.global16(0x655)) and 0xFFFF
        val words = vm.global16(0x49F)
        val count = ((vm.global16(0x4C3) - vm.global16(0x4BF) + 1) and 0xFFFF).let { if (it == 0) 0x10000 else it }
        val skip = (80 - 2 * words) and 0xFFFF
        repeat(count) {
            for (index in 0 until 2 * words) {
                bytes[destinationBase + ((destination + index) and 0xFFFF)] = bytes[sourceBase + ((source + index) and 0xFFFF)]
            }
            source = ((source + 2 * words + skip) and 0xFFFF) xor 0x2000
            destination = ((destination + 2 * words + skip) and 0xFFFF) xor 0x2000
            if ((source and 0x2000) != 0) {
                source = (source - 0x50) and 0xFFFF
                destination = (destination - 0x50) and 0xFFFF
            }
        }
    }

    // ------------------------------------------------------------------ il blitter 0xc199

    // Registri e memoria del blitter: sorgente DS:SI (la bitmap), destinazione ES:DI (cs:[0x667], la pagina
    // di lavoro o di sfondo), flag di direzione.
    private class Blit(val vm: ScriptVm, segment: Int) {
        val bytes = vm.memory.bytes
        val source = segment * 16
        val destination = vm.global16(0x667) * 16
        var si = 0
        var di = 0
        var down = false

        fun loadByte(): Int {
            val value = bytes[source + si].toInt() and 0xFF
            si = (if (down) si - 1 else si + 1) and 0xFFFF
            return value
        }

        fun loadWord(): Int {
            val value = (bytes[source + si].toInt() and 0xFF) or ((bytes[source + ((si + 1) and 0xFFFF)].toInt() and 0xFF) shl 8)
            si = (if (down) si - 2 else si + 2) and 0xFFFF
            return value
        }

        fun target(): Int = bytes[destination + di].toInt() and 0xFF

        // Ogni scrittura dei blitter avviene con il flag di direzione azzerato (cld prima di stosb).
        fun store(value: Int) {
            bytes[destination + di] = value.toByte()
            di = (di + 1) and 0xFFFF
        }

        fun reverse(byte: Int): Int = vm.global8(REVERSE + byte)

        fun nextRow(sourceSkip: Int) {
            si = (si + vm.global16(sourceSkip)) and 0xFFFF
            di = nextRow(di, vm.global16(0x8E5))
        }

        // Conta all'indietro le righe rimaste in cs:[0x3a3]; true quando non ne resta nessuna.
        fun rowDone(): Boolean {
            val left = (vm.global16(0x3A3) - 1) and 0xFFFF
            vm.setGlobal16(0x3A3, left)
            return left == 0
        }
    }

    // 0xc199: disegna il nodo nel segmento cs:[0x667] (pagina di lavoro o di sfondo), ritagliato a
    // cs:[0x4bd..0x4c3]. In orizzontale il ritaglio è a byte interi (4 pixel); i byte dei bordi di una bitmap
    // che comincia o finisce dentro il ritaglio a x & 3 != 0 si fondono con quello che c'è. A differenza di
    // 0x9886 il byte dello specchio +0x22 deve essere esattamente 0 o 1 (con altri valori non si disegna nulla)
    // e un record di tipo diverso da 0, 1, 2 si disegna solo specchiato, come tipo 0.
    fun draw(vm: ScriptVm, node: Int) {
        val memory = vm.memory
        val nodeAddress = vm.global16(0x461) * 16 + node
        val graphic = EgaRender.follow(memory, memory.read16(nodeAddress + 0xA), memory.read16(nodeAddress + 8))
        val record = EgaRender.linear(graphic)
        vm.setGlobal16(0x8F5, graphic.offset)
        val mirror = memory.read8(nodeAddress + 0x22)
        vm.setGlobal8(0x4B3, mirror)
        val kind = memory.read8(record)
        vm.setGlobal8(0x4B5, kind)
        vm.setGlobal8(0x4B6, vm.global8(FILL_BYTES + (memory.read8(record + 1) and 3)))
        val widthMinus1 = memory.read16(record + 2)
        val heightMinus1 = memory.read16(record + 4)
        vm.setGlobal16(0x8F9, signed16((widthMinus1 + 1) and 0xFFFF) shr 1)
        val x = memory.read16(nodeAddress + 0xC)
        val y = memory.read16(nodeAddress + 0xE)
        if (signed16(x) > signed16(vm.global16(0x4C1)) || signed16(y) > signed16(vm.global16(0x4C3))) return
        val right = (x + widthMinus1) and 0xFFFF
        if (signed16(right) < signed16(vm.global16(0x4BD))) return
        val bottom = (y + heightMinus1) and 0xFFFF
        if (signed16(bottom) < signed16(vm.global16(0x4BF))) return
        vm.setGlobal16(0x4A9, if (signed16(x) >= signed16(vm.global16(0x4BD))) x else vm.global16(0x4BD))
        vm.setGlobal16(0x4AB, if (signed16(y) >= signed16(vm.global16(0x4BF))) y else vm.global16(0x4BF))
        vm.setGlobal16(0x4AD, if (signed16(right) <= signed16(vm.global16(0x4C1))) right else vm.global16(0x4C1))
        vm.setGlobal16(0x4AF, if (signed16(bottom) <= signed16(vm.global16(0x4C3))) bottom else vm.global16(0x4C3))
        vm.setGlobal16(0x8E1, vm.global16(0x49D) - vm.global16(0x499) + 1)
        vm.setGlobal16(0x8F1, rowOffset(vm.global16(0x4A9), vm.global16(0x4AB)))
        val byteCount = (((vm.global16(0x4AD) or 3) - (vm.global16(0x4A9) and 0xFFFC) + 1) and 0xFFFF) shr 2
        vm.setGlobal16(0x8E9, byteCount)
        vm.setGlobal16(0x8E5, 80 - byteCount)
        val blit = Blit(vm, graphic.segment)
        if (kind == 2) {
            if (mirror == 0 || mirror == 1) {
                setupOpaque(vm, blit, nodeAddress, record, graphic.offset, byteCount, mirror == 1)
                if (vm.global16(0x8ED) == 0) opaqueAligned(vm, blit, mirror == 1) else opaqueShifted(vm, blit, mirror == 1)
            }
            return
        }
        if (kind == 1 || mirror == 0) {
            setupMasked(vm, blit, nodeAddress, record, graphic.offset, byteCount, false)
            if (kind == 0) {
                if (vm.global16(0x8ED) == 0) maskedAligned(vm, blit, false) else maskedShifted(vm, blit, false)
            } else if (kind == 1) {
                fill(vm, blit)
            }
            return
        }
        if (mirror == 1) {
            setupMasked(vm, blit, nodeAddress, record, graphic.offset, byteCount, true)
            if (vm.global16(0x8ED) == 0) maskedAligned(vm, blit, true) else maskedShifted(vm, blit, true)
        }
    }

    // Comune alle preparazioni: cs:[0x4b1] = 1 quando la bitmap comincia dentro il ritaglio a x & 3 != 0,
    // cs:[0x4b2] = 1 quando ci finisce anche (allora un byte in meno in cs:[0x8e9]); ognuno aggiunge step
    // al salto tra le righe della sorgente cs:[0x8e3].
    private fun edges(vm: ScriptVm, x: Int, record: Int, step: Int) {
        vm.setGlobal8(0x4B1, 0)
        vm.setGlobal8(0x4B2, 0)
        val shift = x and 3
        vm.setGlobal16(0x8ED, shift)
        if (shift != 0) {
            if (signed16(x) > signed16(vm.global16(0x4BD))) {
                vm.setGlobal8(0x4B1, 1)
                vm.setGlobal16(0x8E3, vm.global16(0x8E3) + step)
            }
            if (signed16(x + vm.memory.read16(record + 2)) < signed16(vm.global16(0x4C1))) {
                vm.setGlobal8(0x4B2, 1)
                vm.setGlobal16(0x8E9, vm.global16(0x8E9) - 1)
                vm.setGlobal16(0x8E3, vm.global16(0x8E3) + step)
            }
        }
        vm.setGlobal16(0x3A3, vm.global16(0x4AF) - vm.global16(0x4AB) + 1)
    }

    // 0xc2fc (e tipo 1) / 0xc3e4 (specchiata): puntatore della sorgente e salto tra le righe di una bitmap con
    // maschera (una parola ogni 4 pixel).
    private fun setupMasked(vm: ScriptVm, blit: Blit, nodeAddress: Int, record: Int, offset: Int, byteCount: Int, mirror: Boolean) {
        val widthMinus1 = vm.memory.read16(record + 2)
        val x = vm.memory.read16(nodeAddress + 0xC)
        val y = vm.memory.read16(nodeAddress + 0xE)
        vm.setGlobal16(0x8E3, ((((((widthMinus1 + 1) and 0xFFFF) shr 2) - byteCount) and 0xFFFF) shl 1) - 2)
        edges(vm, x, record, 2)
        var si = offset
        var ax = (((vm.global16(0x4AB) - y) and 0xFFFF) * (((widthMinus1 + 1) and 0xFFFF) shr 1)) and 0xFFFF
        if (!mirror) {
            ax = (ax + (((vm.global16(0x4A9) - x) and 0xFFFF) shr 1)) and 0xFFFF
            if ((ax and 0x8000) == 0) si = (si + (ax and 0xFFFE)) and 0xFFFF
            si = (si + 6) and 0xFFFF
        } else {
            ax = (ax + ((((x + widthMinus1 - vm.global16(0x4AD)) and 0xFFFF) and 0xFFFC) shr 1)) and 0xFFFF
            if ((ax and 0x8000) == 0) si = (si + ax) and 0xFFFF
            si = (si + 6) and 0xFFFF
            if (vm.global8(0x4B1) == 0) si = (si + 2) and 0xFFFF
            si = (si + ((vm.global16(0x8E9) shl 1) and 0xFFFF) - 2) and 0xFFFF
            vm.setGlobal16(0x8E3, -vm.global16(0x8E3) + 2 * vm.global16(0x8F9))
        }
        blit.si = si
        blit.di = vm.global16(0x8F1)
    }

    // 0xc4ff / 0xc5cc (specchiata): lo stesso per una bitmap opaca (un byte ogni 4 pixel).
    private fun setupOpaque(vm: ScriptVm, blit: Blit, nodeAddress: Int, record: Int, offset: Int, byteCount: Int, mirror: Boolean) {
        val widthMinus1 = vm.memory.read16(record + 2)
        val x = vm.memory.read16(nodeAddress + 0xC)
        val y = vm.memory.read16(nodeAddress + 0xE)
        vm.setGlobal16(0x8E3, (((widthMinus1 + 1) and 0xFFFF) shr 2) - byteCount - 1)
        edges(vm, x, record, 1)
        var si = offset
        var ax = (((vm.global16(0x4AB) - y) and 0xFFFF) * (((widthMinus1 + 1) and 0xFFFF) shr 1)) and 0xFFFF
        if (!mirror) {
            ax = (ax + (((vm.global16(0x4A9) - x) and 0xFFFF) shr 1)) and 0xFFFF
            if ((ax and 0x8000) == 0) si = (si + (ax shr 1)) and 0xFFFF
            si = (si + 6) and 0xFFFF
        } else {
            ax = (ax + ((((x + widthMinus1 - vm.global16(0x4AD)) and 0xFFFF) and 0xFFFC) shr 1)) and 0xFFFF
            if ((ax and 0x8000) == 0) si = (si + (ax shr 1)) and 0xFFFF
            si = (si + 6) and 0xFFFF
            if (vm.global8(0x4B1) == 0) si = (si + 1) and 0xFFFF
            si = (si - 1 + vm.global16(0x8E9)) and 0xFFFF
            vm.setGlobal16(0x8E3, -vm.global16(0x8E3) + vm.global16(0x8F9))
        }
        blit.si = si
        blit.di = vm.global16(0x8F1)
    }

    // 0xca7a / 0xcab4 (specchiata): bitmap con maschera a x & 3 == 0: destinazione = destinazione AND maschera
    // OR pixel, una parola per byte (specchiata: letta all'indietro, i due byte dalla tabella dei rovesciati).
    private fun maskedAligned(vm: ScriptVm, blit: Blit, mirror: Boolean) {
        if (!mirror) {
            vm.setGlobal16(0x8E3, vm.global16(0x8E3) + 2)
        } else {
            vm.setGlobal16(0x8E3, vm.global16(0x8E3) - 2)
            blit.si = (blit.si - 2) and 0xFFFF
            blit.down = true
        }
        while (true) {
            repeat(vm.global16(0x8E9)) {
                val word = blit.loadWord()
                val mask = word and 0xFF
                val pixels = word shr 8
                if (mirror) blit.store((blit.reverse(mask) and blit.target()) or blit.reverse(pixels))
                else blit.store((mask and blit.target()) or pixels)
            }
            if (blit.rowDone()) return
            blit.nextRow(0x8E3)
        }
    }

    // 0xc6c8, 0xc732, 0xc7ac / 0xc837, 0xc8e8, 0xc9a9 (specchiate): bitmap con maschera a x & 3 = 1, 2, 3: ogni
    // byte viene da due parole vicine spostate di 2 * (x & 3) bit; il byte del bordo sinistro (cs:[0x4b1])
    // parte da una parola trasparente, quello del bordo destro (cs:[0x4b2]) finisce con una. Le specchiate
    // leggono all'indietro (la parola resta in cs:[0x395]) e rovesciano i pixel di ogni byte finito.
    private fun maskedShifted(vm: ScriptVm, blit: Blit, mirror: Boolean) {
        val shift = 2 * vm.global16(0x8ED)
        while (true) {
            val count = vm.global16(0x8E9)
            blit.down = mirror
            var previous = blit.loadWord()
            if (count != 0) {
                if (vm.global8(0x4B1) != 0) {
                    previous = 0x00FF
                    blit.si = (if (mirror) blit.si + 2 else blit.si - 2) and 0xFFFF
                }
                repeat(count) {
                    val current = blit.loadWord()
                    if (mirror) vm.setGlobal16(0x395, current)
                    blit.store(merge(blit, current, previous, shift, mirror))
                    previous = current
                }
            }
            if (vm.global8(0x4B2) != 0) blit.store(merge(blit, 0x00FF, previous, shift, mirror))
            if (blit.rowDone()) {
                blit.down = false
                return
            }
            blit.nextRow(0x8E3)
        }
    }

    // Un byte della destinazione da due parole (maschera, pixel).
    private fun merge(blit: Blit, current: Int, previous: Int, shift: Int, mirror: Boolean): Int {
        val currentMask = current and 0xFF
        val currentPixels = current shr 8
        val previousMask = previous and 0xFF
        val previousPixels = previous shr 8
        if (!mirror) {
            val mask = (((previousMask shl 8) or currentMask) shr shift) and 0xFF
            val pixels = (((previousPixels shl 8) or currentPixels) shr shift) and 0xFF
            return (mask and blit.target()) or pixels
        }
        val mask = ((((currentMask shl 8) or previousMask) shl shift) shr 8) and 0xFF
        val pixels = ((((currentPixels shl 8) or previousPixels) shl shift) shr 8) and 0xFF
        return (blit.reverse(mask) and blit.target()) or blit.reverse(pixels)
    }

    // 0xce0b / 0xce52 (specchiata): bitmap opaca a x & 3 == 0: copia di byte. Non specchiata copia prima un byte
    // da solo quando DI è dispari, poi parole, poi un byte in più quando cs:[0x8e9] è dispari (così un DI
    // dispari dà un byte di meno o di più).
    private fun opaqueAligned(vm: ScriptVm, blit: Blit, mirror: Boolean) {
        val bytes = blit.bytes
        if (!mirror) {
            vm.setGlobal16(0x8E3, vm.global16(0x8E3) + 1)
            fun moveByte() {
                bytes[blit.destination + blit.di] = bytes[blit.source + blit.si]
                blit.si = (blit.si + 1) and 0xFFFF
                blit.di = (blit.di + 1) and 0xFFFF
            }
            while (true) {
                var count = vm.global16(0x8E9)
                if (count != 0) {
                    if ((blit.di and 1) != 0) {
                        moveByte()
                        count = (count - 1) and 0xFFFF
                    }
                    repeat(2 * (count shr 1)) { moveByte() }
                    if ((vm.global16(0x8E9) and 1) != 0) moveByte()
                }
                if (blit.rowDone()) return
                blit.nextRow(0x8E3)
            }
        }
        vm.setGlobal16(0x8E3, vm.global16(0x8E3) - 1)
        blit.si = (blit.si - 1) and 0xFFFF
        blit.down = true
        while (true) {
            repeat(vm.global16(0x8E9)) { blit.store(blit.reverse(blit.loadByte())) }
            if (blit.rowDone()) {
                blit.down = false
                return
            }
            blit.nextRow(0x8E3)
        }
    }

    // 0xcb08, 0xcb6d, 0xcbde / 0xcc5b, 0xccdf, 0xcd6f (specchiate): bitmap opaca a x & 3 = 1, 2, 3: byte spostati
    // di 2 * (x & 3) bit; i byte dei bordi tengono i pixel della destinazione fuori dalla bitmap.
    private fun opaqueShifted(vm: ScriptVm, blit: Blit, mirror: Boolean) {
        val shift = 2 * vm.global16(0x8ED)
        val keepLeft = (0xFF shl (8 - shift)) and 0xFF
        val keepRight = 0xFF shr shift
        while (true) {
            var count = vm.global16(0x8E9)
            blit.down = mirror
            var low = blit.loadByte()
            if (mirror) low = blit.reverse(low)
            var high = low
            var first = true
            while (count != 0) {
                if (first && vm.global8(0x4B1) != 0) {
                    blit.store((blit.target() and keepLeft) or (low shr shift))
                } else {
                    low = blit.loadByte()
                    if (mirror) low = blit.reverse(low)
                    blit.store((((high shl 8) or low) shr shift) and 0xFF)
                    high = low
                }
                first = false
                count -= 1
            }
            if (vm.global8(0x4B2) != 0) blit.store((blit.target() and keepRight) or (((high shl 8) shr shift) and 0xFF))
            if (blit.rowDone()) {
                blit.down = false
                return
            }
            blit.nextRow(0x8E3)
        }
    }

    // 0xce96: rettangolo pieno del byte di colore cs:[0x4b6]. I byte dei bordi si fondono con la destinazione
    // (maschere cs:[0x4b7] / [0x4b8], colori [0x4b9] / [0x4ba]) quando il rettangolo finisce dentro un byte e
    // dentro il rettangolo da ridisegnare cs:[0x497..0x49b] (non quello di ritaglio); cs:[0x8e9] byte in
    // mezzo, salto di riga cs:[0x8e5].
    private fun fill(vm: ScriptVm, blit: Blit) {
        val left = vm.global16(0x4A9)
        val right = vm.global16(0x4AD)
        vm.setGlobal8(0x4B1, if (signed16(left) > signed16(vm.global16(0x497)) && (left and 3) != 0) 1 else 0)
        vm.setGlobal8(0x4B2, if (signed16(right) < signed16(vm.global16(0x49B)) && (right and 3) != 3) 1 else 0)
        val colour = vm.global8(0x4B6)
        var mask = (0xFF00 shr ((left and 3) shl 1)) and 0xFF
        vm.setGlobal8(0x4B7, mask)
        vm.setGlobal8(0x4B9, mask.inv() and colour)
        mask = (0xFF shr (((right and 3) + 1) shl 1)) and 0xFF
        vm.setGlobal8(0x4B8, mask)
        vm.setGlobal8(0x4BA, mask.inv() and colour)
        vm.setGlobal16(0x8E5, 0x50)
        val width = (right - left + 1) and 0xFFFF
        vm.setGlobal16(0x8EB, width)
        vm.setGlobal16(0x8E9, width shr 2)
        val leftEdge = vm.global8(0x4B1) != 0
        val rightEdge = vm.global8(0x4B2) != 0
        if (signed16(vm.global16(0x8E9)) <= 0) {
            if (!leftEdge) {
                if (!rightEdge) return
                vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 1)
            } else if (!rightEdge) {
                vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 1)
            } else if ((((right shr 2) - (left shr 2)) and 0xFFFF) != 0) {
                vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 2)
            } else {
                vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 1)
                val both = vm.global8(0x4B7).inv() and vm.global8(0x4B8).inv() and 0xFF
                vm.setGlobal8(0x4BA, colour and both)
                vm.setGlobal8(0x4B8, both.inv() and 0xFF)
                vm.setGlobal8(0x4B1, 0)
            }
        } else {
            vm.setGlobal16(0x8E5, vm.global16(0x8E5) - vm.global16(0x8E9))
            if (!leftEdge) {
                if (rightEdge) vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 1)
            } else if (!rightEdge) {
                vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 1)
            } else {
                val leftPixels = (4 - (left and 3)) and 3
                vm.setGlobal8(0xC164, leftPixels)
                if (((((right and 3) + 1) and 3) + leftPixels) > 3) {
                    vm.setGlobal16(0x8E9, vm.global16(0x8E9) - 1)
                    vm.setGlobal16(0x8E5, vm.global16(0x8E5) + 1)
                }
                vm.setGlobal16(0x8E5, vm.global16(0x8E5) - 2)
            }
        }
        val storeLeft = vm.global8(0x4B1) != 0
        val storeRight = vm.global8(0x4B2) != 0
        var rows = vm.global16(0x3A3)
        while (true) {
            if (storeLeft) blit.store((vm.global8(0x4B7) and blit.target()) or vm.global8(0x4B9))
            repeat(vm.global16(0x8E9)) { blit.store(colour) }
            if (storeRight) blit.store((vm.global8(0x4B8) and blit.target()) or vm.global8(0x4BA))
            rows = (rows - 1) and 0xFFFF
            if (rows == 0) return
            blit.di = nextRow(blit.di, vm.global16(0x8E5))
        }
    }
}
