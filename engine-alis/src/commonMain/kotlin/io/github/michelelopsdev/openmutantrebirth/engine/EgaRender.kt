package io.github.michelelopsdev.openmutantrebirth.engine

import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo.Companion.BYTES_PER_ROW
import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo.Companion.PAGE_DISPLAY
import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo.Companion.PAGE_LAYER
import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo.Companion.PAGE_WORK

// Portato da metal-mutant-web, engine/render.js, parte EGA/VGA (MIT).
// Le routine di disegno che la fine del frame chiama sul percorso EGA/VGA (cs:[0x422] = 1), con tutte le
// scritture nelle variabili del motore e i pixel in un EgaVideo:
// 0x9709 cancella, 0x9886 disegna un nodo, 0x9772 copia sullo schermo, 0x97fd copia dalla pagina di sfondo,
// 0xbf28 / 0xbfe6 puntatore del mouse.
//
// Le bitmap in memoria sono già convertite dal caricatore delle classi: intestazione +0 tipo, +1 flag,
// +2 larghezza - 1, +4 altezza - 1, pixel da +6. Tipo 0 (con maschera): righe di gruppi di 4 byte, i bit 3,
// 2, 1, 0 di 8 pixel, colore 0 trasparente. Tipo 2 (opaca): quattro blocchi di piano, prima il bit 3.
// Tipo 1 (riempimento): il colore è il byte +1.
object EgaRender {
    const val EDGE_MASKS = 0x90B4 // tabella di parole: maschere sinistra e destra di un intervallo
    const val BIT_REVERSE = 0x91B4 // tabella di byte con i bit rovesciati, per le bitmap specchiate

    // Il record grafico a cui punta il puntatore a 32 bit relativo scritto a seg:off, normalizzato come fa
    // il motore (0x31c5, 0x372b, 0x9892...): segmento e offset da 0 a 15.
    fun follow(memory: Memory, segment: Int, offset: Int): FarPointer {
        val address = segment * 16 + offset
        val low = memory.read16(address)
        var high = memory.read16(address + 2)
        var total = offset + low
        if (total > 0xFFFF) high += 1
        high = high and 0xFFFF
        total = total and 0xFFFF
        val swapped = ((high and 0xFF) shl 8) or (high shr 8)
        val result = (segment + ((swapped shl 4) and 0xFFFF) + (total shr 4)) and 0xFFFF
        return FarPointer(result, total and 0xF)
    }

    fun linear(pointer: FarPointer): Int = pointer.segment * 16 + pointer.offset

    // ------------------------------------------------------------------ bitmap

    // Come sono disposti i pixel di una bitmap convertita: tipo, altezza, larghezza (al massimo 8 per gruppo),
    // gruppi per riga, inizio dei pixel e grandezza di un blocco di piano (tipo 2).
    class BitmapLayout(memory: Memory, record: Int) {
        val kind = memory.read8(record) and 3
        private val widthMinus1 = memory.read16(record + 2)
        private val heightMinus1 = memory.read16(record + 4)
        val height = heightMinus1 + 1
        val groups = ((((widthMinus1 or 7) + 1) and 0xFFFF) shr 1) / 4
        val width = minOf(widthMinus1 + 1, 8 * groups)
        val data = record + 6
        val block = ((((widthMinus1 + 1) and 0xFFFF) shr 3) and 0xFF) * (((heightMinus1 + 1) and 0xFFFF) and 0xFF)
    }

    // Le colonne da first a last - 1 della riga row in output[first until last]; i byte oltre la fine della
    // memoria valgono 0.
    fun bitmapRow(memory: Memory, layout: BitmapLayout, row: Int, first: Int, last: Int, output: IntArray) {
        val bytes = memory.bytes
        fun byteAt(address: Int): Int = if (address < bytes.size) bytes[address].toInt() and 0xFF else 0
        for (group in (first shr 3) until ((last + 7) shr 3)) {
            val addresses = if (layout.kind == 0) {
                val start = layout.data + (row * layout.groups + group) * 4
                intArrayOf(start, start + 1, start + 2, start + 3)
            } else {
                val start = layout.data + row * layout.groups + group
                intArrayOf(start, start + layout.block, start + 2 * layout.block, start + 3 * layout.block)
            }
            val plane3 = byteAt(addresses[0])
            val plane2 = byteAt(addresses[1])
            val plane1 = byteAt(addresses[2])
            val plane0 = byteAt(addresses[3])
            for (column in maxOf(8 * group, first) until minOf(8 * group + 8, last)) {
                val shift = 7 - (column and 7)
                output[column] = (((plane3 shr shift) and 1) shl 3) or (((plane2 shr shift) and 1) shl 2) or
                    (((plane1 shr shift) and 1) shl 1) or ((plane0 shr shift) and 1)
            }
        }
    }

    // ------------------------------------------------------------------ indirizzi e maschere

    // Usata da 0x9972, 0xbb66, 0xbc68: byte interi in mezzo, maschera sinistra e destra di un intervallo di
    // widthMinus1 + 1 pixel che comincia a x = left, dalla tabella cs:0x90b4.
    fun edges(vm: ScriptVm, left: Int, widthMinus1: Int): Triple<Int, Int, Int> {
        var middle = 0
        val dx = left and 7
        val ax = 8 - dx
        var bx = widthMinus1
        if (ax < signed16(bx)) {
            bx = (bx - ax) and 0xFFFF
            middle = bx shr 3
            bx = ((bx and 7) + ax) and 0xF
        }
        val index = ((((bx shl 3) and 0xFFFF) or dx) shl 1) and 0xFFFF
        val word = vm.global16((EDGE_MASKS + index) and 0xFFFF)
        return Triple(middle, word and 0xFF, word shr 8)
    }

    // 0xbae7: il byte del pixel (x, y) in una pagina: (320 * y + x) >> 3 a 16 bit.
    fun address(x: Int, y: Int): Int = ((((y * 320) and 0xFFFF) + x) and 0xFFFF) shr 3

    // ------------------------------------------------------------------ cancellazione e copie

    // 0x9709: azzera cs:[0x497..0x49d] della pagina di lavoro, a byte interi da [0x497] >> 3; niente se
    // [0x49b] == [0x497]. Scrive cs:[0x403] = 0x2000.
    fun clear(vm: ScriptVm, video: EgaVideo?) {
        vm.setGlobal16(0x403, PAGE_WORK)
        val x0 = vm.global16(0x497)
        val y0 = vm.global16(0x499)
        val span = (vm.global16(0x49B) - x0) and 0xFFFF
        if (span == 0 || video == null) return
        val byteCount = (span shr 3) + 1
        val rows = ((vm.global16(0x49D) - y0 + 1) and 0xFFFF).let { if (it == 0) 0x10000 else it }
        val start = (address(x0, y0) + PAGE_WORK) and 0xFFFF
        val pixels = video.pixels
        for (row in 0 until rows) {
            val from = ((start + row * BYTES_PER_ROW) and 0xFFFF) * 8
            pixels.fill(0, from, minOf(from + byteCount * 8, pixels.size))
        }
    }

    // Copia byte per byte le righe y0..y1 (almeno una), i byte da x0 >> 3 per ((x1 - x0) >> 3) + 1, dalla pagina
    // source alla pagina destination, con lo XOR xor (modo di scrittura 0, set/reset e XOR sui latch).
    fun copyRectangle(video: EgaVideo?, x0: Int, y0: Int, x1: Int, y1: Int, source: Int, destination: Int, xor: Int) {
        if (video == null) return
        val count = ((((x1 - x0) and 0xFFFF) shr 3) + 1) * 8
        val difference = signed16(y1 - y0)
        val rows = if (difference >= 0) difference + 1 else 1
        val base = address(x0, y0)
        val pixels = video.pixels
        val end = pixels.size
        for (row in 0 until rows) {
            val from = ((base + source + row * BYTES_PER_ROW) and 0xFFFF) * 8
            val to = ((base + destination + row * BYTES_PER_ROW) and 0xFFFF) * 8
            val fromLength = minOf(from + count, end) - from
            val toLength = minOf(to + count, end) - to
            when {
                fromLength == toLength -> {
                    pixels.copyInto(pixels, to, from, from + fromLength)
                    if (xor != 0) for (index in to until to + toLength) pixels[index] = (pixels[index].toInt() xor xor).toByte()
                }
                fromLength == 1 -> pixels.fill((pixels[from].toInt() xor xor).toByte(), to, to + toLength)
                else -> throw IllegalStateException("cannot copy $fromLength pixels into a range of $toLength")
            }
        }
    }

    // 0x9772: copia cs:[0x497..0x49d] dalla pagina di lavoro a quella mostrata. La copia passa dai latch con
    // set/reset 0x0d (0 su VGA, cs:[0x423] = 1) e la funzione XOR: il colore mostrato è quello di lavoro
    // XOR 0x0d. Scrive cs:[0x401] = 0x2000 e [0x403] = 0.
    fun copyToScreen(vm: ScriptVm, video: EgaVideo?) {
        vm.setGlobal16(0x401, PAGE_WORK)
        vm.setGlobal16(0x403, PAGE_DISPLAY)
        val xor = if (vm.global8(0x423) == 1) 0 else 0x0D
        copyRectangle(
            video, vm.global16(0x497), vm.global16(0x499), vm.global16(0x49B), vm.global16(0x49D),
            PAGE_WORK, PAGE_DISPLAY, xor,
        )
    }

    // 0x97fd: copia il rettangolo di ritaglio cs:[0x4bd..0x4c3] dalla pagina di sfondo a quella di lavoro
    // (solo se cs:[0x657] != 0). Scrive cs:[0x401] = 0x4000 e [0x403] = 0x2000.
    fun copyLayer(vm: ScriptVm, video: EgaVideo?) {
        if (vm.global16(0x657) == 0) return
        vm.setGlobal16(0x401, PAGE_LAYER)
        vm.setGlobal16(0x403, PAGE_WORK)
        copyRectangle(
            video, vm.global16(0x4BD), vm.global16(0x4BF), vm.global16(0x4C1), vm.global16(0x4C3),
            PAGE_LAYER, PAGE_WORK, 0,
        )
    }

    // ------------------------------------------------------------------ disegno di un nodo

    // 0x9886: disegna il nodo di visualizzazione (offset nel segmento cs:[0x461]) nella pagina cs:[0x667]
    // (di lavoro, o di sfondo mentre si ridisegna lo sfondo).
    fun draw(vm: ScriptVm, video: EgaVideo?, node: Int) {
        vm.setGlobal16(0x403, vm.global16(0x667))
        drawAt(vm, video, node)
    }

    // 0x988e: la grafica del nodo (puntatore far +8/+0xa alla voce dell'elenco) a +0xc, +0xe, specchiata se il
    // bit 0 di +0x22 è acceso, ritagliata a cs:[0x4bd..0x4c3], nella pagina cs:[0x403].
    fun drawAt(vm: ScriptVm, video: EgaVideo?, node: Int) {
        val memory = vm.memory
        val nodeAddress = vm.global16(0x461) * 16 + node
        val graphic = follow(memory, memory.read16(nodeAddress + 0xA), memory.read16(nodeAddress + 8))
        val record = linear(graphic)
        val x = memory.read16(nodeAddress + 0xC)
        vm.setGlobal16(0x9070, x)
        if (signed16(x) > signed16(vm.global16(0x4C1))) return
        val y = memory.read16(nodeAddress + 0xE)
        vm.setGlobal16(0x9072, y)
        if (signed16(y) > signed16(vm.global16(0x4C3))) return
        var right = (x + memory.read16(record + 2)) and 0xFFFF
        if (signed16(right) < signed16(vm.global16(0x4BD))) return
        var bottom = (y + memory.read16(record + 4)) and 0xFFFF
        if (signed16(bottom) < signed16(vm.global16(0x4BF))) return
        val left = if (signed16(x) >= signed16(vm.global16(0x4BD))) x else vm.global16(0x4BD)
        val top = if (signed16(y) >= signed16(vm.global16(0x4BF))) y else vm.global16(0x4BF)
        right = if (signed16(right) <= signed16(vm.global16(0x4C1))) right else vm.global16(0x4C1)
        bottom = if (signed16(bottom) <= signed16(vm.global16(0x4C3))) bottom else vm.global16(0x4C3)
        vm.setGlobal16(0x4A9, left)
        vm.setGlobal16(0x4AB, top)
        vm.setGlobal16(0x4AD, right)
        vm.setGlobal16(0x4AF, bottom)
        vm.setGlobal16(0x9074, (right - left) and 0xFFFF)
        val rows = (bottom - top + 1) and 0xFF
        vm.setGlobal8(0x907A, rows)
        val mirror = (memory.read8(nodeAddress + 0x22) and 1) != 0
        val kind = memory.read8(record) and 3
        vm.setGlobal16(0x9088, 0)
        val clip = Clip(signed16(left), signed16(top), signed16(right), if (rows == 0) 256 else rows)
        when (kind) {
            1 -> fill(vm, video, record, left, top, if (rows == 0) 256 else rows)
            0, 2 -> {
                if (mirror) setupMirrored(vm, graphic, left, top) else setup(vm, graphic, left, top)
                val destination = ((((top * BYTES_PER_ROW) and 0xFFFF) + (left shr 3) + vm.global16(0x403))) and 0xFFFF
                if (kind == 2) {
                    if (vm.global8(0x9085) != 0) vm.setGlobal8(0x9078, vm.global8(0x9078) + 1)
                    vm.setGlobal16(0x9097, vm.global16(0x9082))
                    vm.setGlobal16(0x9099, destination)
                } else {
                    vm.setGlobal8(0x907A, 0)
                }
                if (video != null) {
                    if (kind == 2 && (x and 7) == 0) {
                        opaqueBytes(vm, video, graphic.segment, destination, mirror)
                    } else {
                        bitmap(vm, video, record, signed16(x), signed16(y), mirror, kind == 0, clip)
                    }
                }
            }
            // La tabella dei salti manda il tipo 3 a varianti del tipo 2 senza preparazione; la proiezione
            // sostituisce un record di tipo 3 prima di disegnare, quindi qui non si arriva.
            else -> throw NotPortedYet("record type 3 reached the blitter (0x9886)")
        }
    }

    // Il rettangolo dove si disegna, con segno, e il numero di righe.
    class Clip(val left: Int, val top: Int, val right: Int, val rows: Int)

    // 0x9972: un rettangolo pieno del colore del byte +1 (set/reset), con le maschere sui byte dei bordi.
    private fun fill(vm: ScriptVm, video: EgaVideo?, record: Int, left: Int, top: Int, rows: Int) {
        val (middle, leftMask, rightMask) = edges(vm, left, vm.global16(0x9074))
        vm.setGlobal8(0x9085, leftMask)
        vm.setGlobal8(0x9087, rightMask)
        if (video == null) return
        val colour = (vm.memory.read8(record + 1) and 0x0F).toByte()
        val start = (address(left, top) + vm.global16(0x403)) and 0xFFFF
        val pixels = video.pixels
        fun put(byteAddress: Int, mask: Int) {
            val first = (byteAddress and 0xFFFF) * 8
            for (bit in 0 until 8) if ((mask and (0x80 shr bit)) != 0) pixels[first + bit] = colour
        }
        for (row in 0 until rows) {
            val rowStart = (start + row * BYTES_PER_ROW) and 0xFFFF
            var column = 0
            if (leftMask != 0) put(rowStart + column++, leftMask)
            repeat(middle) { put(rowStart + column++, 0xFF) }
            if (rightMask != 0) put(rowStart + column, rightMask)
        }
    }

    // 0xbb66: la preparazione del blitter per le bitmap non specchiate. Scrive cs:[0x9082] (inizio dei blocchi
    // di piano di una bitmap di tipo 2), [0x9080] (grandezza di un blocco), [0x9076] (byte per riga di una
    // bitmap di tipo 0), [0x9078] (byte in mezzo), [0x9085]/[0x9087] (maschere dei bordi), [0x907c] (salto
    // tra le righe della destinazione), [0x907e] (salto tra le righe della sorgente).
    private fun setup(vm: ScriptVm, graphic: FarPointer, left: Int, top: Int) {
        val rowBytes = commonSetup(vm, graphic)
        var ax = (signed16(left) shr 1) and 0xFFFC
        val dx = (signed16(vm.global16(0x9070)) shr 1) and 0xFFFC
        ax = (ax - dx) and 0xFFFF
        if ((ax and 0x8000) == 0) vm.setGlobal16(0x9082, vm.global16(0x9082) + (ax shr 2))
        ax = (((top - vm.global16(0x9072)) and 0xFFFF) * rowBytes) and 0xFFFF
        vm.setGlobal16(0x9082, vm.global16(0x9082) + (ax shr 2) + 6)
        edgesInto(vm, left, rowBytes, -1)
    }

    // 0xbc68: come 0xbb66 per le bitmap specchiate (la sorgente si legge all'indietro dalla fine della prima
    // riga visibile).
    private fun setupMirrored(vm: ScriptVm, graphic: FarPointer, left: Int, top: Int) {
        val rowBytes = commonSetup(vm, graphic)
        var ax = (signed16(left) shr 1) and 0xFFFC
        val dx = (signed16(vm.global16(0x9070)) shr 1) and 0xFFFC
        ax = (ax - dx) and 0xFFFF
        if ((ax and 0x8000) == 0) vm.setGlobal16(0x9082, vm.global16(0x9082) - (ax shr 2))
        ax = (((top - vm.global16(0x9072) + 1) and 0xFFFF) * rowBytes) and 0xFFFF
        vm.setGlobal16(0x9082, vm.global16(0x9082) + (ax shr 2) + 5)
        edgesInto(vm, left, rowBytes, 1)
    }

    private fun commonSetup(vm: ScriptVm, graphic: FarPointer): Int {
        val record = linear(graphic)
        vm.setGlobal16(0x9082, graphic.offset)
        val widthMinus1 = vm.memory.read16(record + 2)
        val heightMinus1 = vm.memory.read16(record + 4)
        vm.setGlobal16(0x9080, ((((widthMinus1 + 1) and 0xFFFF) shr 3) and 0xFF) * (((heightMinus1 + 1) and 0xFFFF) and 0xFF))
        val rowBytes = (((widthMinus1 or 7) + 1) and 0xFFFF) shr 1
        vm.setGlobal16(0x9076, rowBytes)
        return rowBytes
    }

    private fun edgesInto(vm: ScriptVm, left: Int, rowBytes: Int, sign: Int) {
        val (middle, leftMask, rightMask) = edges(vm, left, vm.global16(0x9074))
        vm.setGlobal8(0x9085, leftMask)
        vm.setGlobal8(0x9087, rightMask)
        vm.setGlobal16(0x9078, middle)
        val written = middle + (if (leftMask != 0) 1 else 0) + (if (rightMask != 0) 1 else 0)
        vm.setGlobal16(0x907C, BYTES_PER_ROW - written)
        vm.setGlobal16(0x907E, (rowBytes + sign * 4 * written) and 0xFFFF)
    }

    // 0x9a2d / 0xa4ff (tipo 2 a x & 7 == 0): byte interi per riga, [0x9078] + 1 (uno in più dell'intervallo
    // quando manca il byte del bordo destro), copiati piano per piano dai blocchi di piano (specchiata: letti
    // all'indietro attraverso la tabella dei bit rovesciati cs:0x91b4).
    private fun opaqueBytes(vm: ScriptVm, video: EgaVideo, segment: Int, firstDestination: Int, mirror: Boolean) {
        val memory = vm.memory
        val count = (vm.global8(0x9078) + 1) and 0xFF
        val rows = vm.global8(0x907A).let { if (it == 0) 256 else it }
        val sourceSkip = signed16(vm.global16(0x907E)) shr 2
        val destinationSkip = vm.global16(0x907C)
        val block = vm.global16(0x9080)
        val base = segment * 16
        val pixels = video.pixels
        for ((index, plane) in listOf(3, 2, 1, 0).withIndex()) {
            val keep = (1 shl plane).inv()
            var source = (vm.global16(0x9097) + index * block) and 0xFFFF
            var destination = firstDestination
            repeat(rows) {
                repeat(count) {
                    var byte = memory.read8(base + source)
                    if (mirror) {
                        byte = vm.global8(BIT_REVERSE + byte)
                        source = (source - 1) and 0xFFFF
                    } else {
                        source = (source + 1) and 0xFFFF
                    }
                    val first = destination * 8
                    for (bit in 0 until 8) {
                        val old = pixels[first + bit].toInt()
                        pixels[first + bit] = ((old and keep) or (((byte shr (7 - bit)) and 1) shl plane)).toByte()
                    }
                    destination = (destination + 1) and 0xFFFF
                }
                source = (source + sourceSkip) and 0xFFFF
                destination = (destination + destinationSkip) and 0xFFFF
            }
        }
    }

    // I blitter dei tipi 0 (con maschera) e 2 (opaco, x & 7 != 0): copia esatta pixel per pixel del rettangolo
    // ritagliato; nelle bitmap con maschera il colore 0 è trasparente.
    private fun bitmap(vm: ScriptVm, video: EgaVideo, record: Int, x: Int, y: Int, mirror: Boolean, masked: Boolean, clip: Clip) {
        val layout = BitmapLayout(vm.memory, record)
        val height = layout.height
        val width = layout.width
        val row = IntArray(maxOf(width, 1))
        val page = vm.global16(0x403)
        val pixels = video.pixels
        for (rowIndex in 0 until clip.rows) {
            val sourceRow = clip.top - y + rowIndex
            if (sourceRow !in 0 until height) continue
            val sourceStart = clip.left - x
            val (low, high) = pixelRange(sourceStart, sourceStart + (clip.right - clip.left + 1), width)
            val size = high - low
            val start = ((page + address(0, clip.top + rowIndex)) and 0xFFFF) * 8 + clip.left
            val (destinationLow, destinationHigh) = pixelRange(start, start + size, pixels.size)
            val destinationSize = destinationHigh - destinationLow
            if (masked) {
                if (destinationSize != size) throw IndexOutOfBoundsException("mask length $size does not match $destinationSize pixels")
            } else if (destinationSize != size && size != 1) {
                throw IllegalStateException("cannot copy $size pixels into a range of $destinationSize")
            }
            if (size == 0) continue
            // Le colonne low..high-1 della sorgente; nella specchiata la colonna c è la colonna width-1-c.
            if (mirror) bitmapRow(vm.memory, layout, sourceRow, width - high, width - low, row)
            else bitmapRow(vm.memory, layout, sourceRow, low, high, row)
            fun source(column: Int): Int = if (mirror) row[width - 1 - column] else row[column]
            when {
                masked -> for (index in 0 until size) {
                    val value = source(low + index)
                    if (value != 0) pixels[destinationLow + index] = value.toByte()
                }
                destinationSize != size -> pixels.fill(source(low).toByte(), destinationLow, destinationHigh)
                else -> for (index in 0 until size) pixels[destinationLow + index] = source(low + index).toByte()
            }
        }
    }

    // ------------------------------------------------------------------ puntatore del mouse

    // 0x5458 (EGA): 1 se il puntatore 16 x 16 a cs:[0x51f], [0x521] tocca il rettangolo cs:[0x497..0x49d].
    fun pointerOverlaps(vm: ScriptVm): Int {
        val x = signed16(vm.global16(0x51F))
        val y = signed16(vm.global16(0x521))
        if (x > signed16(vm.global16(0x49B)) || y > signed16(vm.global16(0x49D))) return 0
        if (x + 15 < signed16(vm.global16(0x497)) || y + 15 < signed16(vm.global16(0x499))) return 0
        return 1
    }

    // 0xbfe6: ricopia l'area 16 x 16 del puntatore (byte da x & ~7) dalla pagina di lavoro a quella mostrata
    // (0x9772 con un rettangolo temporaneo).
    fun pointerHide(vm: ScriptVm, video: EgaVideo?) {
        val offsets = listOf(0x497, 0x49B, 0x499, 0x49D)
        val saved = offsets.map { vm.global16(it) }
        val x = vm.global16(0x51F)
        val y = vm.global16(0x521)
        vm.setGlobal16(0x497, x and 0xFFF8)
        vm.setGlobal16(0x49B, minOf(signed16(x + 15), 0x13F) or 7)
        vm.setGlobal16(0x499, y)
        vm.setGlobal16(0x49D, minOf(signed16(y + 15), 0xC7))
        copyToScreen(vm, video)
        offsets.forEachIndexed { index, offset -> vm.setGlobal16(offset, saved[index]) }
    }

    // 0xbf28: disegna il nodo del puntatore cs:[0x469] direttamente sulla pagina mostrata a cs:[0x51f], [0x521],
    // ritagliato al suo quadrato 16 x 16; ritaglio, rettangolo ritagliato e cs:[0x403] si rimettono com'erano.
    fun pointerShow(vm: ScriptVm, video: EgaVideo?) {
        val kept = listOf(0x403, 0x4BD, 0x4C1, 0x4BF, 0x4C3, 0x4A9, 0x4AD, 0x4AB, 0x4AF)
        val saved = kept.map { vm.global16(it) }
        vm.setGlobal16(0x403, PAGE_DISPLAY)
        val node = (vm.global16(0x45F) + vm.global16(0x469)) and 0xFFFF
        val nodeAddress = vm.global16(0x461) * 16 + node
        val x = vm.global16(0x51F)
        val y = vm.global16(0x521)
        vm.memory.write8(nodeAddress + 0x22, 0)
        vm.memory.write16(nodeAddress + 0xC, x)
        vm.setGlobal16(0x4BD, x)
        vm.setGlobal16(0x4C1, minOf(signed16(x + 15), 0x13F))
        vm.memory.write16(nodeAddress + 0xE, y)
        vm.setGlobal16(0x4BF, y)
        vm.setGlobal16(0x4C3, minOf(signed16(y + 15), 0xC7))
        drawAt(vm, video, node)
        kept.forEachIndexed { index, offset -> vm.setGlobal16(offset, saved[index]) }
    }
}
