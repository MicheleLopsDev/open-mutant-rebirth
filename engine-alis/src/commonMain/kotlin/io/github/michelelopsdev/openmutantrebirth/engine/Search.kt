package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_search.js (MIT).
// Ricerche di oggetti e collisioni: collisione tra scatole (0x53-0x56, 0x8e, 0x8f, 0xa3-0xa5, ricerca 0x3d1c), ricerche
// per distanza (0x59-0x5e, 0xcb, 0xcc), per maschera, classe, tipo o su tutti gli oggetti (0x93, 0x94, 0xca, 0x9c) e
// lo spostamento di una forma 0xa2 (0x3a1b).
//
// Ogni ricerca scrive gli handle trovati nella lista dei risultati a cs:0x96a, chiusa da 0xffff, e finisce con
// 0x3d13: il cursore cs:[0x4f9] torna all'inizio e il primo risultato va in una destinazione. I valori intermedi
// stanno nelle variabili del motore dove li tiene l'originale (cs:[0x391..0x3af], cs:[0x4e5..0x50d], la lista delle
// distanze a cs:0x0f6c), scritti nello stesso ordine con gli stessi valori.
//
// Tabelle delle scatole: la parte grafica del file della classe (offset a 32 bit a classe+0xe) ha a +6 l'offset a
// 32 bit di una tabella di parole (relative alla tabella) che puntano ai record delle scatole. Parola +0 di un record:
// byte basso il tipo, byte alto il numero. Tipo 0: +2 maschera, +4..+6 angolo s8, +7..+9 dimensioni s8; tipo 1: +2
// maschera, +4..+8 angolo a parole, +0xa..+0xe dimensioni a parole; tipi 2..0x7f: un punto a +2..+6; un tipo con il
// bit 7 acceso è un gruppo di count indici (quelli negativi si saltano).
object Search {
    const val RESULTS = ObjectStatements.RESULTS
    const val DISTANCES = 0xF6C
    private const val STACK_LEVELS = 100 // gruppi annidati che esauriscono la pila di circa 1 KB dell'originale

    fun register(statements: Array<Handler?>) {
        statements[0xA2] = ::moveByShape
        statements[0x53] = { vm -> pointQuery(vm, relative = true, box = false) }
        statements[0x54] = { vm -> pointQuery(vm, relative = false, box = false) }
        statements[0x55] = { vm -> pointQuery(vm, relative = true, box = true) }
        statements[0x56] = { vm -> pointQuery(vm, relative = false, box = true) }
        statements[0x8E] = { vm -> aheadQuery(vm, box = false) }
        statements[0x8F] = { vm -> aheadQuery(vm, box = true) }
        statements[0xA3] = { vm -> shapeQuery(vm, box = false) }
        statements[0xA4] = { vm -> shapeQuery(vm, box = true) }
        statements[0xA5] = ::queryHere
        statements[0x5B] = { vm -> byMask(vm, front = false) }
        statements[0x5E] = { vm -> byMask(vm, front = true) }
        statements[0x5A] = { vm -> byClass(vm, front = false) }
        statements[0x5D] = { vm -> byClass(vm, front = true) }
        statements[0xCB] = { vm -> byKind(vm, front = false) }
        statements[0xCC] = { vm -> byKind(vm, front = true) }
        statements[0x59] = { vm -> within(vm, front = false) }
        statements[0x5C] = { vm -> within(vm, front = true) }
        statements[0x93] = ::findByMask
        statements[0x94] = ::findByClass
        statements[0xCA] = ::findByKind
        statements[0x9C] = ::allObjects
    }

    // ------------------------------------------------------------------ memoria

    private fun read8(vm: ScriptVm, segment: Int, offset: Int): Int = vm.memory.read8(segment * 16 + (offset and 0xFFFF))

    private fun read16(vm: ScriptVm, segment: Int, offset: Int): Int = vm.memory.read16(segment * 16 + (offset and 0xFFFF))

    private fun record16(vm: ScriptVm, record: Int, offset: Int): Int = read16(vm, vm.es, record + offset)

    private fun record8(vm: ScriptVm, record: Int, offset: Int): Int = read8(vm, vm.es, record + offset)

    // Ogni oggetto della tabella cs:[0x449], dall'handle 0 lungo i collegamenti; action dice se continuare.
    private inline fun forEachObject(vm: ScriptVm, action: (handle: Int, record: Int) -> Boolean) {
        val table = vm.global16(0x449)
        var handle = 0
        while (true) {
            if (!action(handle, vm.global16((table + handle) and 0xFFFF))) return
            handle = vm.global16((table + handle + 4) and 0xFFFF)
            if (handle == 0) return
        }
    }

    // ------------------------------------------------------------------ tabelle delle scatole

    // Un offset a 32 bit (parola alta, offset a 16 bit) nel segmento, tenendo i 4 bit bassi dell'offset (0x3d4a).
    private fun normalize(segment: Int, offset: Int, high: Int): FarPointer {
        val hi = high and 0xFFFF
        val paragraphs = ((((hi and 0xFF) shl 8) or (hi shr 8)) shl 4) and 0xFFFF
        return FarPointer((segment + paragraphs + (offset shr 4)) and 0xFFFF, offset and 0xF)
    }

    private fun add32(segment: Int, offset: Int, low: Int, high: Int): FarPointer {
        val sum = offset + low
        return normalize(segment, sum and 0xFFFF, if (sum > 0xFFFF) high + 1 else high)
    }

    // La tabella delle scatole della classe del record come la trovano 0x3d38/0x3dc1: l'offset della parte grafica
    // si prende come parola (classe+0xe, senza riporto), quello della tabella a 32 bit.
    private fun boxTableShort(vm: ScriptVm, record: Int): FarPointer {
        val segment = record16(vm, record, -0x12)
        var offset = record16(vm, record, -0x14)
        offset = (offset + read16(vm, segment, offset + 0xE)) and 0xFFFF
        return add32(segment, offset, read16(vm, segment, offset + 6), read16(vm, segment, offset + 8))
    }

    // La tabella delle scatole come la trovano 0x39a5 e 0x4110 (tutti e due gli offset a 32 bit).
    fun boxTable(vm: ScriptVm, record: Int): FarPointer {
        val segment = record16(vm, record, -0x12)
        val offset = record16(vm, record, -0x14)
        val graphics = add32(segment, offset, read16(vm, segment, offset + 0xE), read16(vm, segment, offset + 0x10))
        return add32(
            graphics.segment, graphics.offset,
            read16(vm, graphics.segment, graphics.offset + 6), read16(vm, graphics.segment, graphics.offset + 8),
        )
    }

    // L'offset (nel segmento) del record della scatola index.
    private fun boxEntry(vm: ScriptVm, segment: Int, table: Int, index: Int): Int =
        (table + read16(vm, segment, table + 2 * index)) and 0xFFFF

    // ------------------------------------------------------------------ spostamento di una forma (0x3a1b)

    // Codice 0x3a1b: valuta l'indice di una scatola e restituisce lo spostamento [x, y, z] che descrive nella
    // tabella dell'oggetto: il centro di una scatola (angolo + dimensioni / 2) o un punto; x cambia segno se
    // es:[bp-0x2e] >= 0x15 e l'oggetto è specchiato (es:[bp-3]). Un gruppo è l'errore fatale 0x14. Un codice di fine
    // come indice fa proseguire il chiamante con i registri del valutatore: l'ultimo byte letto, BX, CX.
    private fun shapeOffset(vm: ScriptVm): List<Int> {
        if (vm.evaluate() == SKIP) return listOf(vm.memory.read8(vm.linear() - 1), vm.bx, vm.cx)
        val table = boxTable(vm, vm.bp)
        val segment = table.segment
        vm.dx = (2 * vm.dx) and 0xFFFF
        val si = (table.offset + read16(vm, segment, table.offset + vm.dx)) and 0xFFFF
        val type = read8(vm, segment, si)
        var position: List<Int>
        if (type == 0) {
            val bytes = (4 until 10).map { signed8(read8(vm, segment, si + it)) }
            val half = bytes.drop(3).map { it shr 1 }
            position = (0 until 3).map { bytes[it] + half[it] }
            vm.dx = half[2] and 0xFFFF
        } else if (type and 0x80 != 0) {
            throw FatalError(0x14, "shape offset of a group (0x3ab0)")
        } else if (type == 1) {
            val words = (4 until 0x10 step 2).map { read16(vm, segment, si + it) }
            val half = words.drop(3).map { signed16(it) shr 1 }
            position = (0 until 3).map { words[it] + half[it] }
            vm.dx = half[2] and 0xFFFF
        } else {
            position = listOf(2, 4, 6).map { read16(vm, segment, si + it) }
        }
        if (signed8(vm.object8(-0x2E)) >= 0x15 && vm.object8(-3) != 0) {
            position = listOf(-position[0], position[1], position[2])
        }
        return position.map { it and 0xFFFF }
    }

    // 0xa2: sposta l'oggetto dello spostamento di una forma; CX resta com'era (0x2b19).
    fun moveByShape(vm: ScriptVm): Boolean {
        val cx = vm.cx
        val offset = shapeOffset(vm)
        listOf(0, 2, 4).forEachIndexed { k, at -> vm.setObject16(at, vm.object16(at) + offset[k]) }
        vm.cx = cx
        return CONTINUE
    }

    // ------------------------------------------------------------------ ricerca delle collisioni (0x3d1c)

    // Passo di 0x3f43 / 0x4096: se cs:[global] non è maggiore di value (con segno), si scambiano; restituisce value.
    private fun sortPair(vm: ScriptVm, global: Int, value: Int): Int {
        if (signed16(vm.global16(global)) > signed16(value)) return value
        val old = vm.global16(global)
        vm.setGlobal16(global, value)
        return old
    }

    // Angolo [bx, cx, dx] e angolo opposto (cs:[0x399], [0x39b], [0x39d]) di una scatola di tipo 0 o 1 messa a
    // (x0, y0, z0), con x specchiata; si punta ai campi dell'angolo.
    private fun boxCoordinates(vm: ScriptVm, word: Int, segment: Int, si: Int, mirror: Int, x0: Int, y0: Int, z0: Int): List<Int> {
        val corner = if (word and 0xFF == 0) {
            (0 until 6).map { signed8(read8(vm, segment, si + it)) }
        } else {
            (0 until 6).map { read16(vm, segment, si + 2 * it) }
        }
        var bx = corner[0]
        if (mirror != 0) bx = -bx
        bx = (bx + x0) and 0xFFFF
        val cx = (corner[1] + y0) and 0xFFFF
        val dx = (corner[2] + z0) and 0xFFFF
        listOf(0x399, 0x39B, 0x39D).forEachIndexed { k, global -> vm.setGlobal16(global, corner[3 + k]) }
        if (mirror != 0) vm.setGlobal16(0x399, -vm.global16(0x399))
        for ((global, value) in listOf(0x399 to bx, 0x39B to cx, 0x39D to dx)) {
            vm.setGlobal16(global, vm.global16(global) + value)
        }
        return listOf(bx, cx, dx)
    }

    // 0x3e8e: mette una scatola dell'oggetto nel punto della ricerca (cs:[0x4e5..0x4e9], specchiata da cs:[0x4eb]),
    // ne scrive l'intervallo in cs:[0x503..0x50d] e la prova contro la scatola dell'altro.
    private fun ownLeaf(vm: ScriptVm, word: Int, segment: Int, start: Int, other: FarPointer): Boolean {
        val si = (start + 2) and 0xFFFF // la maschera della propria scatola non si usa
        val type = word and 0xFF
        if (type > 1) return false
        if (type == 0) vm.setGlobal16(0x39F, word)
        val corner = boxCoordinates(
            vm, word, segment, si, vm.global8(0x4EB), vm.global16(0x4E5), vm.global16(0x4E7), vm.global16(0x4E9),
        )
        val cx = sortPair(vm, 0x39B, corner[1])
        val dx = sortPair(vm, 0x39D, corner[2])
        val bx = sortPair(vm, 0x399, corner[0])
        val range = listOf(
            0x503 to bx, 0x505 to cx, 0x507 to dx,
            0x509 to vm.global16(0x399), 0x50B to vm.global16(0x39B), 0x50D to vm.global16(0x39D),
        )
        for ((global, value) in range) vm.setGlobal16(global, value)
        val otherWord = read16(vm, other.segment, other.offset)
        if (otherWord and 0x80 != 0) return otherGroup(vm, other.segment, (other.offset + 2) and 0xFFFF, otherWord shr 8, 0)
        return otherLeaf(vm, otherWord, other.segment, (other.offset + 2) and 0xFFFF)
    }

    // 0x3e5c: colpisce se colpisce un figlio del proprio gruppo.
    private fun ownGroup(vm: ScriptVm, segment: Int, start: Int, count: Int, other: FarPointer, depth: Int): Boolean {
        if (depth > STACK_LEVELS) throw OriginalCrash("collision search: nested box groups overflow the machine stack")
        var si = start
        repeat(count) {
            val index = read16(vm, segment, si)
            si = (si + 2) and 0xFFFF
            if (index and 0x8000 != 0) return@repeat
            val ownSegment = vm.global16(0x4FD)
            val entry = boxEntry(vm, ownSegment, vm.global16(0x4FB), index)
            val word = read16(vm, ownSegment, entry)
            val hit = if (word and 0x80 != 0) {
                ownGroup(vm, ownSegment, (entry + 2) and 0xFFFF, word shr 8, other, depth + 1)
            } else {
                ownLeaf(vm, word, ownSegment, (entry + 2) and 0xFFFF, other)
            }
            if (hit) return true
        }
        return false
    }

    // 0x3fd5: la scatola dell'altro oggetto (record cs:[0x3a9], specchiato dal suo byte -3, alla sua posizione) deve
    // avere un bit della maschera in comune con cs:[0x4ef] e toccare l'intervallo proprio (estremi compresi; y, poi z,
    // poi x).
    private fun otherLeaf(vm: ScriptVm, word: Int, segment: Int, si: Int): Boolean {
        val record = vm.global16(0x3A9)
        val recordSegment = vm.global16(0x3AB)
        val type = word and 0xFF
        if (type > 1) return false
        val mask = read16(vm, segment, si) and vm.global16(0x4EF)
        if (mask == 0) return false
        if (type == 0) vm.setGlobal16(0x39F, mask)
        val position = listOf(0, 2, 4).map { read16(vm, recordSegment, record + it) }
        val corner = boxCoordinates(
            vm, word, segment, (si + 2) and 0xFFFF, read8(vm, recordSegment, record - 3),
            position[0], position[1], position[2],
        )
        val cx = sortPair(vm, 0x39B, corner[1])
        if (signed16(vm.global16(0x39B)) < signed16(vm.global16(0x505)) || signed16(cx) > signed16(vm.global16(0x50B))) return false
        val dx = sortPair(vm, 0x39D, corner[2])
        if (signed16(vm.global16(0x39D)) < signed16(vm.global16(0x507)) || signed16(dx) > signed16(vm.global16(0x50D))) return false
        val bx = sortPair(vm, 0x399, corner[0])
        if (signed16(vm.global16(0x399)) < signed16(vm.global16(0x503)) || signed16(bx) > signed16(vm.global16(0x509))) return false
        return true
    }

    // 0x3fa3: colpisce se colpisce un figlio del gruppo dell'altro oggetto.
    private fun otherGroup(vm: ScriptVm, segment: Int, start: Int, count: Int, depth: Int): Boolean {
        if (depth > STACK_LEVELS) throw OriginalCrash("collision search: nested box groups overflow the machine stack")
        var si = start
        repeat(count) {
            val index = read16(vm, segment, si)
            si = (si + 2) and 0xFFFF
            if (index and 0x8000 != 0) return@repeat
            val otherSegment = vm.global16(0x501)
            val entry = boxEntry(vm, otherSegment, vm.global16(0x4FF), index)
            val word = read16(vm, otherSegment, entry)
            val hit = if (word and 0x80 != 0) {
                otherGroup(vm, otherSegment, (entry + 2) and 0xFFFF, word shr 8, depth + 1)
            } else {
                otherLeaf(vm, word, otherSegment, (entry + 2) and 0xFFFF)
            }
            if (hit) return true
        }
        return false
    }

    // Codice 0x3d1c: gli oggetti la cui scatola tocca la propria scatola cs:[0x4ed] messa a (cs:[0x4e5], [0x4e7],
    // [0x4e9]). Candidati: stesso piano (variabile +6), scatola >= 0, non l'oggetto corrente, dall'handle 0. Si ferma
    // al primo trovato, a meno che cs:[0x50f] sia acceso.
    fun collisionSearch(vm: ScriptVm) {
        vm.setGlobal16(0x4F9, RESULTS)
        val own = vm.global16(0x4ED)
        if (own and 0x8000 == 0) {
            val table = boxTableShort(vm, vm.bp)
            vm.setGlobal16(0x4FB, table.offset)
            vm.setGlobal16(0x4FD, table.segment)
            val ownEntry = boxEntry(vm, table.segment, table.offset, own)
            vm.setGlobal16(0x3BD, ownEntry)
            vm.setGlobal16(0x3BF, table.segment)
            forEachObject(vm) { handle, record ->
                if (record16(vm, record, 6) != vm.object16(6)) return@forEachObject true
                val box = record16(vm, record, -0x1A)
                if (box and 0x8000 != 0 || record == vm.bp) return@forEachObject true
                vm.setGlobal16(0x3A9, record)
                vm.setGlobal16(0x3AB, vm.es)
                val otherTable = boxTableShort(vm, record)
                vm.setGlobal16(0x4FF, otherTable.offset)
                vm.setGlobal16(0x501, otherTable.segment)
                val other = FarPointer(otherTable.segment, boxEntry(vm, otherTable.segment, otherTable.offset, box))
                val word = read16(vm, table.segment, ownEntry)
                val hit = if (word and 0x80 != 0) {
                    ownGroup(vm, table.segment, (ownEntry + 2) and 0xFFFF, word shr 8, other, 0)
                } else {
                    ownLeaf(vm, word, table.segment, (ownEntry + 2) and 0xFFFF, other)
                }
                if (!hit) return@forEachObject true
                vm.setGlobal16(vm.global16(0x4F9), handle)
                vm.setGlobal16(0x4F9, vm.global16(0x4F9) + 2)
                vm.global8(0x50F) != 0
            }
        }
        vm.setGlobal16(vm.global16(0x4F9), 0xFFFF)
        vm.setGlobal16(0x4F9, vm.global16(0x4F9) + 2)
    }

    // La fine comune delle istruzioni di collisione: la maschera (e la scatola), la ricerca, il primo risultato.
    private fun query(vm: ScriptVm, box: Boolean): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal16(0x4EF, vm.dx)
        if (box) {
            if (vm.evaluate() == SKIP) return CONTINUE
            vm.setGlobal16(0x4ED, vm.dx)
        } else {
            vm.setGlobal16(0x4ED, vm.object16(-0x1A))
        }
        collisionSearch(vm)
        return ObjectStatements.firstResult(vm)
    }

    // 0x53-0x56: il punto da tre espressioni, relativo alla posizione (0x53, 0x55) o assoluto (0x54, 0x56); la
    // propria scatola da es:[bp-0x1a] o da un'espressione.
    private fun pointQuery(vm: ScriptVm, relative: Boolean, box: Boolean): Boolean {
        vm.setGlobal8(0x4EB, vm.object8(-3))
        listOf(0x4E5, 0x4E7, 0x4E9).forEachIndexed { k, global ->
            if (vm.evaluate() == SKIP) return CONTINUE
            if (relative) vm.dx = (vm.dx + vm.object16(2 * k)) and 0xFFFF
            vm.setGlobal16(global, vm.dx)
        }
        return query(vm, box)
    }

    // 0x8e / 0x8f: il punto è la posizione più la velocità (variabili s8 +9, +0xa, +0xb).
    private fun aheadQuery(vm: ScriptVm, box: Boolean): Boolean {
        vm.setGlobal8(0x4EB, vm.object8(-3))
        listOf(0x4E5, 0x4E7, 0x4E9).forEachIndexed { k, global ->
            vm.setGlobal16(global, vm.object16(2 * k) + signed8(vm.object8(9 + k)))
        }
        return query(vm, box)
    }

    // 0xa3 / 0xa4: il punto è la posizione più lo spostamento di una forma.
    private fun shapeQuery(vm: ScriptVm, box: Boolean): Boolean {
        vm.setGlobal8(0x4EB, vm.object8(-3))
        val offset = shapeOffset(vm)
        listOf(0x4E5, 0x4E7, 0x4E9).forEachIndexed { k, global -> vm.setGlobal16(global, offset[k] + vm.object16(2 * k)) }
        return query(vm, box)
    }

    // 0xa5: il punto è la posizione dell'oggetto.
    fun queryHere(vm: ScriptVm): Boolean {
        vm.setGlobal8(0x4EB, vm.object8(-3))
        listOf(0x4E5, 0x4E7, 0x4E9).forEachIndexed { k, global -> vm.setGlobal16(global, vm.object16(2 * k)) }
        return query(vm, true)
    }

    // ------------------------------------------------------------------ prova della maschera (0x40f8)

    // Codice 0x40f8: il record non è l'oggetto corrente, ha una scatola (es:[rec-0x1a] >= 0) e la maschera della
    // scatola AND cs:[0x4ef] non è 0; per un gruppo, uno dei suoi figli. Errori dell'originale tenuti: un gruppo
    // visita count + 1 figli, e un figlio conta come gruppo quando il bit 15 della sua parola di tipo è spento.
    private fun maskTest(vm: ScriptVm, record: Int): Boolean {
        val box = record16(vm, record, -0x1A)
        if (box and 0x8000 != 0 || record == vm.bp) return false
        val table = boxTable(vm, record)
        val entry = boxEntry(vm, table.segment, table.offset, box)
        val word = read16(vm, table.segment, entry)
        if (word and 0x80 != 0) return maskGroup(vm, table.segment, table.offset, (entry + 2) and 0xFFFF, word shr 8, 0)
        return read16(vm, table.segment, entry + 2) and vm.global16(0x4EF) != 0
    }

    // 0x4198 (con il passo dei figli 0x41c1).
    private fun maskGroup(vm: ScriptVm, segment: Int, table: Int, start: Int, count: Int, depth: Int): Boolean {
        if (depth > STACK_LEVELS) throw OriginalCrash("mask test 0x40f8: nested box groups overflow the machine stack")
        if (count == 0) return false
        var dl = count
        var di = start
        while (true) {
            dl = (dl - 1) and 0xFF
            val index = read16(vm, segment, di)
            di = (di + 2) and 0xFFFF
            if (index and 0x8000 == 0) {
                val child = boxEntry(vm, segment, table, index)
                val word = read16(vm, segment, child)
                val hit = if (word and 0x8000 == 0) {
                    maskGroup(vm, segment, table, (child + 2) and 0xFFFF, word shr 8, depth + 1)
                } else {
                    read16(vm, segment, child + 2) and vm.global16(0x4EF) != 0
                }
                if (hit) return true
            }
            if (dl == 0xFF) return false
        }
    }

    // ------------------------------------------------------------------ prova della distanza (0x4706)

    // Confronto a 32 bit dell'originale: parole alte con segno, parole basse senza (a e b senza segno).
    private fun above(a: Long, b: Long): Boolean {
        val ah = signed16((a ushr 16).toInt())
        val bh = signed16((b ushr 16).toInt())
        return ah > bh || (ah == bh && (a and 0xFFFF) > (b and 0xFFFF))
    }

    private fun global32(vm: ScriptVm, low: Int, high: Int): Long = vm.global16(low) + vm.global16(high) * 0x10000L

    // Codice 0x4706: il quadrato della distanza d2 dall'oggetto corrente al record (variabili +0, +2, +4) entro il
    // quadrato del raggio cs:[0x4f3]; con cs:[0x4f1] anche d2 <= k * (v . d), v la velocità (byte +9..+0xb),
    // k = cs:[0x4f7]: l'oggetto sta in una sfera davanti lungo v.
    private fun distanceTest(vm: ScriptVm, record: Int): Boolean {
        val delta = mutableListOf<Int>()
        for ((offset, global) in listOf(0 to 0x393, 2 to 0x395, 4 to 0x397)) {
            val value = (record16(vm, record, offset) - vm.object16(offset)) and 0xFFFF
            vm.setGlobal16(global, value)
            delta += signed16(value)
        }
        val d2 = (delta.sumOf { it.toLong() * it }) and 0xFFFFFFFFL
        vm.setGlobal16(0x3A9, d2.toInt())
        vm.setGlobal16(0x3AB, (d2 ushr 16).toInt())
        if (above(d2, global32(vm, 0x4F3, 0x4F5))) return false
        if (vm.global8(0x4F1) == 0) return true
        var sum = 0L
        for (k in 0 until 3) sum += signed8(vm.object8(9 + k)).toLong() * delta[k]
        val dot = sum and 0xFFFFFFFFL
        vm.setGlobal16(0x399, dot.toInt())
        vm.setGlobal16(0x39B, (dot ushr 16).toInt())
        val factor = vm.global16(0x4F7).toLong()
        val low = (dot and 0xFFFF) * factor
        vm.setGlobal16(0x39D, low.toInt())
        vm.setGlobal16(0x39F, (low / 0x10000 + (dot ushr 16) * factor).toInt())
        return !above(d2, global32(vm, 0x39D, 0x39F))
    }

    // ------------------------------------------------------------------ ordinamento (0x42e6)

    // Codice 0x42e6: ordina a bolle la lista delle distanze (cs:0x0f6c, voci a 32 bit) in ordine crescente, spostando
    // con loro gli handle della lista dei risultati; cx / dx puntano dopo la chiusura della lista / l'ultima distanza.
    private fun sortResults(vm: ScriptVm, cxEnd: Int, dxEnd: Int) {
        val dx = (dxEnd - 4) and 0xFFFF
        val cx = (cxEnd - 4) and 0xFFFF
        val bx = (dx - DISTANCES) and 0xFFFF
        if (bx == 0) return
        if (bx and 0x8000 != 0) {
            // Nessun risultato: il conteggio gira a 0x3ffe coppie e l'originale ordina il proprio codice, poi va in crash.
            throw OriginalCrash("sort 0x42e6 of an empty collect-all result overwrites the engine code")
        }
        vm.setGlobal16(0x397, (bx shr 2) - 1)
        vm.setGlobal16(0x391, cx)
        vm.setGlobal16(0x393, dx)
        fun g(offset: Int) = vm.global16(offset and 0xFFFF)
        fun set(offset: Int, value: Int) = vm.setGlobal16(offset and 0xFFFF, value)
        while (true) {
            var si = g(0x391)
            var di = g(0x393)
            var n = g(0x397)
            var swapped = false
            while (true) {
                si = (si - 2) and 0xFFFF
                val high = g(di + 2)
                val low = g(di)
                di = (di - 4) and 0xFFFF
                if (signed16(high) < signed16(g(di + 2)) || (high == g(di + 2) && low < g(di))) {
                    val previousHigh = g(di + 2)
                    val previousLow = g(di)
                    set(di + 2, high)
                    set(di, low)
                    set(di + 6, previousHigh)
                    set(di + 4, previousLow)
                    val a = g(si)
                    val b = g(si + 2)
                    set(si, b)
                    set(si + 2, a)
                    swapped = true
                }
                n = (n - 1) and 0xFFFF
                if (n == 0xFFFF) break
            }
            if (!swapped) return
        }
    }

    // ------------------------------------------------------------------ ricerche per distanza

    // Il corpo comune di 0x4398 / 0x4472 / 0x455a: l'oggetto più vicino che passa accept(record, dx) (dx = il
    // puntatore nella lista delle distanze, che 0x455a confronta per errore) o, con cs:[0x50f], tutti ordinati per
    // distanza. La forma "più vicino" parte con una distanza sentinella 0x7fffffff e tiene una voce, sostituita da
    // un oggetto più vicino.
    private fun nearest(vm: ScriptVm, accept: (record: Int, dx: Int) -> Boolean): Boolean {
        var cx = RESULTS
        var dx = DISTANCES
        val nearestOnly = vm.global8(0x50F) == 0
        if (nearestOnly) {
            vm.setGlobal16(dx, 0xFFFF)
            vm.setGlobal16(dx + 2, 0x7FFF)
            dx += 4
            vm.setGlobal16(cx, 0xFFFF)
            cx += 2
        }
        forEachObject(vm) { handle, record ->
            if (!accept(record, dx)) return@forEachObject true
            if (vm.global8(0x50F) == 0) {
                val best = global32(vm, (dx - 4) and 0xFFFF, (dx - 2) and 0xFFFF)
                if (!above(best, global32(vm, 0x3A9, 0x3AB))) return@forEachObject true
                cx -= 2
                dx -= 4
            }
            vm.setGlobal16(dx, vm.global16(0x3A9))
            vm.setGlobal16(dx + 2, vm.global16(0x3AB))
            dx += 4
            vm.setGlobal16(cx, handle)
            cx += 2
            true
        }
        vm.setGlobal16(cx, 0xFFFF)
        cx += 2
        if (vm.global8(0x50F) != 0) sortResults(vm, cx, dx)
        vm.setGlobal8(0x50F, 0)
        vm.cx = cx
        return ObjectStatements.firstResult(vm)
    }

    // cs:[0x4f1] = la prova davanti; il raggio al quadrato (senza segno) in cs:[0x4f3]; DX tiene la parola alta del
    // prodotto, come la lascia MUL. Con la prova davanti, k in cs:[0x4f7]. false se un codice di fine l'ha interrotta.
    private fun radius(vm: ScriptVm, front: Boolean): Boolean {
        vm.setGlobal8(0x4F1, if (front) 1 else 0)
        if (vm.evaluate() == SKIP) return false
        val square = vm.dx.toLong() * vm.dx
        vm.setGlobal16(0x4F3, square.toInt())
        vm.setGlobal16(0x4F5, (square ushr 16).toInt())
        vm.dx = (square ushr 16).toInt() and 0xFFFF
        if (front) {
            if (vm.evaluate() == SKIP) return false
            vm.setGlobal16(0x4F7, vm.dx)
        }
        return true
    }

    // 0x5b / 0x5e (0x4398): l'oggetto più vicino nello stesso piano che passa la prova della maschera entro il
    // raggio. Della maschera cs:[0x4ef] si scrive solo il byte basso (errore dell'originale).
    private fun byMask(vm: ScriptVm, front: Boolean): Boolean {
        if (!radius(vm, front)) return CONTINUE
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(0x4EF, vm.dx)
        return nearest(vm) { record, _ ->
            record16(vm, record, 6) == vm.object16(6) && maskTest(vm, record) && distanceTest(vm, record)
        }
    }

    // 0x5a / 0x5d (0x4472): l'oggetto più vicino di una classe (operando a 16 bit, tenuto in cs:[0x3a1]) nello
    // stesso piano entro il raggio, non l'oggetto corrente.
    private fun byClass(vm: ScriptVm, front: Boolean): Boolean {
        if (!radius(vm, front)) return CONTINUE
        vm.dx = vm.fetch16()
        vm.setGlobal16(0x3A1, vm.dx)
        return nearest(vm) { record, _ ->
            vm.global16(0x3A1) == record16(vm, record, -0x10) && record16(vm, record, 6) == vm.object16(6) &&
                record != vm.bp && distanceTest(vm, record)
        }
    }

    // 0xcb / 0xcc (0x455a): l'oggetto più vicino di un tipo (byte +0xc) nello stesso piano entro il raggio. Errore
    // dell'originale: il tipo si perde; si confronta il byte basso del puntatore nella lista delle distanze.
    private fun byKind(vm: ScriptVm, front: Boolean): Boolean {
        if (!radius(vm, front)) return CONTINUE
        vm.dx = vm.fetch16()
        return nearest(vm) { record, dx ->
            (dx and 0xFF) == record8(vm, record, 0xC) && record16(vm, record, 6) == vm.object16(6) &&
                record != vm.bp && distanceTest(vm, record)
        }
    }

    // 0x59 / 0x5c (0x4639): l'oggetto di un handle se è nello stesso piano entro il raggio (l'handle non si
    // controlla; anche l'oggetto corrente può passare).
    private fun within(vm: ScriptVm, front: Boolean): Boolean {
        if (!radius(vm, front)) return CONTINUE
        if (vm.evaluate() == SKIP) return CONTINUE
        var cx = RESULTS
        val handle = vm.dx
        val record = vm.global16((vm.global16(0x449) + handle) and 0xFFFF)
        if (record16(vm, record, 6) == vm.object16(6) && distanceTest(vm, record)) {
            vm.setGlobal16(cx, handle)
            cx += 2
        }
        vm.setGlobal16(cx, 0xFFFF)
        vm.setGlobal8(0x50F, 0)
        vm.cx = cx
        return ObjectStatements.firstResult(vm)
    }

    // ------------------------------------------------------------------ liste senza distanza

    // Il corpo comune di 0x41e1 / 0x422a / 0x4273: gli oggetti dall'handle 0 che passano accept, solo il primo a meno
    // che cs:[0x50f] sia acceso; poi cs:[0x50f] = 0 e il primo risultato.
    private fun collect(vm: ScriptVm, accept: (record: Int) -> Boolean): Boolean {
        var cx = RESULTS
        forEachObject(vm) { handle, record ->
            if (!accept(record)) return@forEachObject true
            vm.setGlobal16(cx, handle)
            cx += 2
            vm.global8(0x50F) != 0
        }
        vm.setGlobal16(cx, 0xFFFF)
        vm.setGlobal8(0x50F, 0)
        vm.cx = cx
        return ObjectStatements.firstResult(vm)
    }

    // 0x93: gli oggetti che passano la prova della maschera (senza piano né distanza); solo il byte basso.
    fun findByMask(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(0x4EF, vm.dx)
        return collect(vm) { record -> maskTest(vm, record) }
    }

    // 0x94: gli oggetti di una classe, tranne quello corrente.
    fun findByClass(vm: ScriptVm): Boolean {
        vm.dx = vm.fetch16()
        return collect(vm) { record -> vm.dx == record16(vm, record, -0x10) && record != vm.bp }
    }

    // 0xca: gli oggetti di un tipo (byte +0xc), tranne quello corrente.
    fun findByKind(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        return collect(vm) { record -> (vm.dx and 0xFF) == record8(vm, record, 0xC) && record != vm.bp }
    }

    // 0x9c: tutti gli oggetti dopo l'handle 0 (anche quello corrente), qualunque cosa dica cs:[0x50f].
    fun allObjects(vm: ScriptVm): Boolean {
        val table = vm.global16(0x449)
        var di = RESULTS
        var handle = 0
        while (true) {
            handle = vm.global16((table + handle + 4) and 0xFFFF)
            if (handle == 0) break
            vm.setGlobal16(di, handle)
            di += 2
        }
        vm.setGlobal16(di, 0xFFFF)
        vm.setGlobal8(0x50F, 0)
        return ObjectStatements.firstResult(vm)
    }
}
