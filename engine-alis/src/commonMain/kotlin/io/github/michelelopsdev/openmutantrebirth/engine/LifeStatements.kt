package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_life.js (MIT).
// Il caricamento di un livello, che serve all'avvio: DOS del caricatore, tabella delle classi, decompressione,
// conversione di grafica e suoni, tabella degli oggetti, oggetto 0. Delle istruzioni, per ora solo quelle che usa
// l'introduzione: crea un oggetto (0x40) e carica una classe o un livello (0x45).
object LifeStatements {
    // I tre buffer delle stringhe: cs:[0x4d3], cs:[0x4d5], cs:[0x4d7] all'inizio di ogni livello.
    val STRING_BUFFERS = listOf(0x81, 0x181, 0x281)

    // destroyObject: l'oggetto distrutto era quello in esecuzione (un valore che non è un record).
    const val TURN_OVER = -1

    // Il nome del file del livello, "main.io", nei dati del motore.
    const val LEVEL_FILE = 0x6442

    // Il buffer di lettura dei file compressi si riempie a blocchi di questa dimensione;
    // la stessa dimensione hanno i quattro buffer dei piani di bit.
    const val READ_BUFFER_SIZE = 0x1F40

    // I display a 2 bit (cs:[0x24]): CGA, Tandy, Amstrad, Hercules.
    private val twoBitDisplays = listOf(1, 2, 0x80, 0x81, 0x82)

    private const val ENGINE_SEGMENT = MemoryLayout.ENGINE_SEGMENT

    // ------------------------------------------------------------------ memoria segmento:offset

    fun read8(vm: ScriptVm, segment: Int, offset: Int): Int = vm.memory.read8(segment * 16 + (offset and 0xFFFF))

    fun read16(vm: ScriptVm, segment: Int, offset: Int): Int = vm.memory.read16(segment * 16 + (offset and 0xFFFF))

    fun write8(vm: ScriptVm, segment: Int, offset: Int, value: Int) {
        vm.memory.write8(segment * 16 + (offset and 0xFFFF), value)
    }

    fun write16(vm: ScriptVm, segment: Int, offset: Int, value: Int) {
        vm.memory.write16(segment * 16 + (offset and 0xFFFF), value)
    }

    // segmento:offset più l'offset a 32 bit high:low, normalizzato come fa il motore (0x39a5, 0x7f49):
    // il riporto della somma bassa va in high, i byte di high si scambiano e si spostano di 4 bit (a 16 bit),
    // l'offset tiene solo il nibble basso.
    fun farAdd(segment: Int, offset: Int, low: Int, high: Int): FarPointer {
        var sum = offset + low
        var carriedHigh = high
        if (sum > 0xFFFF) carriedHigh += 1
        sum = sum and 0xFFFF
        carriedHigh = carriedHigh and 0xFFFF
        val paragraphs = (swapBytes(carriedHigh) shl 4) and 0xFFFF
        return FarPointer((segment + paragraphs + (sum shr 4)) and 0xFFFF, sum and 0xF)
    }

    fun swapBytes(word: Int): Int = ((word and 0xFF) shl 8) or ((word shr 8) and 0xFF)

    // ------------------------------------------------------------------ file

    // 0x6ff1 con AX = 2: l'handle va in cs:[0x435]; se il file manca, il codice d'errore 2 va lì
    // e segue l'errore fatale 1.
    fun openFile(vm: ScriptVm, name: String): LoaderFile {
        val file = vm.loaderDos.open(name)
        if (file == null) {
            vm.setGlobal16(0x435, 2)
            throw FatalError(1)
        }
        vm.setGlobal16(0x435, Dos.HANDLE)
        return file
    }

    // 0x7073: int 21h AH=3Fh. Dai file in memoria la lettura non può fallire.
    fun readFile(vm: ScriptVm, file: LoaderFile, segment: Int, offset: Int, count: Int): Int =
        file.read(vm, segment, offset, count)

    // ------------------------------------------------------------------ tabella delle classi

    // 0x6c75: la classe caricata con quell'id, o null. La tabella a cs:[0x439] ha cs:[0x445] puntatori far
    // ordinati per id; la ricerca si ferma al primo id non più basso. after è la voce dopo quella trovata.
    fun findClass(vm: ScriptVm, classId: Int): LoadedClass? {
        var di = vm.global16(0x439)
        val end = (vm.global16(0x445) * 4 + di) and 0xFFFF
        while (true) {
            val offset = vm.global16(di)
            val segment = vm.global16((di + 2) and 0xFFFF)
            di = (di + 4) and 0xFFFF
            if (di > end) return null
            val id = read16(vm, segment, offset)
            if (classId > id) continue
            return if (classId == id) LoadedClass(segment, offset, di) else null
        }
    }

    // 0x6cf1: cs:[0x441] = cs:[0x393] + (cx >> 4) + 1, il prossimo segmento libero (oltre cs:[0x40b] errore
    // fatale 0xb); la classe entra nella tabella in ordine di id, cs:[0x447] += 4, cs:[0x445]++ (oltre
    // cs:[0x443] errore fatale 4); poi si convertono la grafica (0x7f49) e i suoni (0x7df0).
    fun registerClass(vm: ScriptVm, segment: Int, offset: Int, cx: Int) {
        vm.setGlobal16(0x441, ((cx shr 4) + 1 + vm.global16(0x393)) and 0xFFFF)
        if (vm.global16(0x441) > vm.global16(0x40B)) throw FatalError(0xB)
        val classId = read16(vm, segment, offset)
        var di = vm.global16(0x439)
        while (true) {
            val entryOffset = vm.global16(di)
            val entrySegment = vm.global16((di + 2) and 0xFFFF)
            di = (di + 4) and 0xFFFF
            if (di > vm.global16(0x447)) break
            if (classId > read16(vm, entrySegment, entryOffset)) continue
            // Si fa posto spostando in avanti di una voce tutte quelle che seguono.
            var si = vm.global16(0x447)
            while (true) {
                vm.setGlobal16(si, vm.global16((si - 4) and 0xFFFF))
                vm.setGlobal16((si + 2) and 0xFFFF, vm.global16((si - 2) and 0xFFFF))
                si = (si - 4) and 0xFFFF
                if (si < di) break
            }
            break
        }
        di = (di - 4) and 0xFFFF
        vm.setGlobal16(di, offset)
        vm.setGlobal16((di + 2) and 0xFFFF, segment)
        vm.setGlobal16(0x447, (vm.global16(0x447) + 4) and 0xFFFF)
        vm.setGlobal16(0x445, (vm.global16(0x445) + 1) and 0xFFFF)
        if (signed16(vm.global16(0x445)) > signed16(vm.global16(0x443))) throw FatalError(4)
        convertGraphics(vm, segment, offset)
        convertSounds(vm, segment, offset)
    }

    // ------------------------------------------------------------------ istruzioni

    fun register(statements: Array<Handler?>) {
        statements[0x40] = ::create
        statements[0x3C] = ::createAtHotspot
        statements[0x45] = ::load
        statements[0x41] = ::destroy
        statements[0xDE] = ::destroyNow
        statements[0x44] = ::destroySelf
        statements[0x3D] = ::unload
    }

    // 0x40: crea un oggetto alla posizione dell'oggetto in esecuzione, senza spostamento.
    fun create(vm: ScriptVm): Boolean {
        for (global in listOf(0x4E5, 0x4E7, 0x4E9)) vm.setGlobal16(global, 0)
        return spawn(vm)
    }

    // 0x1c66: id della classe, poi una destinazione. Crea un oggetto della classe subito dopo quello in esecuzione,
    // alla sua posizione più (cs:[0x4e5], cs:[0x4e7], cs:[0x4e9]), e scrive il suo handle (-1 se la classe non è
    // caricata). CX resta come lo lasciano 0x6c75 / 0x6d8b.
    // 0x3c: crea un oggetto nel punto caldo di una scatola dell'oggetto corrente (relativo alla sua posizione).
    private fun createAtHotspot(vm: ScriptVm): Boolean {
        val position = hotspot(vm)
        listOf(0x4E5, 0x4E7, 0x4E9).forEachIndexed { k, global -> vm.setGlobal16(global, position[k]) }
        return spawn(vm)
    }

    // 0x3a1b: il centro della scatola index della classe dell'oggetto: angolo + metà delle dimensioni (tipo 0 a byte,
    // tipo 1 a parole) o il punto a +2 (tipi 2..0x7f); un gruppo è l'errore fatale 0x14. x cambia segno se
    // es:[bp-0x2e] >= 0x15 e l'oggetto è specchiato. Un codice di fine come indice torna al chiamante con AX = 0x3a,
    // BX e CX come li lascia il valutatore.
    private fun hotspot(vm: ScriptVm): List<Int> {
        if (vm.evaluate() == SKIP) return listOf(0x3A, vm.bx, vm.cx)
        val table = Search.boxTable(vm, vm.bp)
        val segment = table.segment
        val si = (table.offset + read16(vm, segment, (vm.dx * 2 + table.offset) and 0xFFFF)) and 0xFFFF
        val kind = read8(vm, segment, si)
        var position = when {
            kind == 0 -> {
                val b = (0 until 6).map { signed8(read8(vm, segment, si + 4 + it)) }
                (0 until 3).map { b[it] + (b[it + 3] shr 1) }
            }
            kind == 1 -> {
                val w = (0 until 6).map { signed16(read16(vm, segment, si + 4 + 2 * it)) }
                (0 until 3).map { w[it] + (w[it + 3] shr 1) }
            }
            kind < 0x80 -> (0 until 3).map { read16(vm, segment, si + 2 + 2 * it) }
            else -> throw FatalError(0x14)
        }
        if (signed8(vm.object8(-0x2E)) >= 0x15 && vm.object8(-3) != 0) position = listOf(-position[0], position[1], position[2])
        return position.map { it and 0xFFFF }
    }

    fun spawn(vm: ScriptVm): Boolean {
        vm.cx = (vm.global16(0x445) * 4 + vm.global16(0x439)) and 0xFFFF
        val found = findClass(vm, vm.fetch16())
        if (found == null) {
            vm.dx = 0xFFFF
            return FlowStatements.destination(vm, FlowStatements.destinationStore)
        }
        val created = createObject(vm, found.segment, found.offset)
        vm.dx = vm.global16(0x385)
        val es = vm.es
        val current = vm.bp
        for (k in listOf(0, 2, 4)) write16(vm, es, created + k, vm.object16(k))
        for (k in listOf(9, 0xA, 0xB)) write8(vm, es, created + k, vm.object8(k))
        write16(vm, es, created - 0x28, vm.object16(-0xE))
        for ((k, global) in listOf(0 to 0x4E5, 2 to 0x4E7, 4 to 0x4E9)) {
            write16(vm, es, created + k, read16(vm, es, created + k) + vm.global16(global))
        }
        write16(vm, es, created - 0x16, read16(vm, es, current - 0x16))
        write16(vm, es, created - 0x22, read16(vm, es, current - 0x22))
        write16(vm, es, created - 0x2A, read16(vm, es, created - 0xE))
        return FlowStatements.destination(vm, FlowStatements.destinationStore)
    }

    // 0x1d2c: id della classe. Se non è 0: il nome del file nello script, carica la classe (0x668c) e continua
    // dopo il nome. Se è 0: un'espressione di stringa (0x574c: buffer scambiati, pila dei valori non svuotata),
    // cambio di livello (0x63ee) e lo scheduler riparte dall'oggetto 0 (0x156c).
    fun load(vm: ScriptVm): Boolean {
        val classId = vm.fetch16()
        if (classId != 0) {
            vm.setGlobal16(0x383, classId)
            vm.dx = vm.si
            loadClass(vm, FlowStatements.latin1(FlowStatements.cstring(vm.memory, vm.linear())))
            while (vm.fetch8() != 0) { } // salta il nome
            return CONTINUE
        }
        vm.bx = 0x45 * 2
        FlowStatements.swapBuffers(vm, 0x4D3, 0x4D5)
        if (vm.evalItem() == SKIP) return CONTINUE
        changeLevel(vm)
        listOf(0x4D3, 0x4D5, 0x4D7).forEachIndexed { index, global -> vm.setGlobal16(global, STRING_BUFFERS[index]) }
        vm.setGlobal16(0x381, 0)
        vm.restartPass = true
        return SKIP
    }

    // 0x63ee: scrive '<cartella base cs:0x60b>\<stringa nel buffer cs:[0x4d3]>' nel buffer cs:[0x4d5] (un solo
    // separatore cs:[0x609] in mezzo), entra in quella cartella (int 21h AH=3Bh, errore ignorato) e carica il
    // livello da main.io (cs:[0x383] = 0, 0x668c).
    fun changeLevel(vm: ScriptVm) {
        var di = vm.global16(0x4D5)
        var k = 0
        while (true) {
            val c = vm.global8(0x60B + k)
            vm.setGlobal8(di, c)
            di = (di + 1) and 0xFFFF
            k += 1
            if (c == 0) break
        }
        val separator = vm.global8(0x609)
        if (vm.global8((di - 2) and 0xFFFF) == separator) di = (di - 1) and 0xFFFF
        vm.setGlobal8((di - 1) and 0xFFFF, separator)
        var si = vm.global16(0x4D3)
        if (vm.global8(si) != 0) {
            while (true) {
                val c = vm.global8(si)
                si = (si + 1) and 0xFFFF
                vm.setGlobal8(di, c)
                di = (di + 1) and 0xFFFF
                if (c == 0) break
            }
            vm.setGlobal8((di - 1) and 0xFFFF, 0)
        }
        vm.setGlobal8(di, 0)
        val path = FlowStatements.latin1(FlowStatements.cstring(vm.memory, MemoryLayout.ENGINE_BASE + vm.global16(0x4D5)))
        vm.loaderDos.changeDirectory(path)
        vm.setGlobal16(0x383, 0)
        loadClass(vm, FlowStatements.latin1(FlowStatements.cstring(vm.memory, MemoryLayout.ENGINE_BASE + LEVEL_FILE)))
    }

    // ------------------------------------------------------------------ distruzione

    // Copia in avanti n byte tra indirizzi lineari, con dst < src (MOVS).
    fun copyBytes(vm: ScriptVm, destination: Int, source: Int, count: Int) {
        vm.memory.bytes.copyInto(vm.memory.bytes, destination, source, source + count)
    }

    // Codice 0x2a26: toglie tutti i nodi di visualizzazione dell'oggetto a es:record (lista a es:[record-0x18],
    // collegamenti a nodo+4), poi azzera cs:[0x470]. Con cs:[0x470] a 0 un nodo già disegnato (stato < 0x80) passa
    // solo allo stato 1 e lo libera la fine del frame; altrimenti torna subito alla lista libera cs:[0x463] e lascia
    // la lista della sua vista.
    fun removeObjectNodes(vm: ScriptVm, record: Int) {
        val nodes = vm.global16(0x461)
        var node = read16(vm, vm.es, record - 0x18)
        while (node != 0) {
            val next = read16(vm, nodes, node + 4)
            write16(vm, vm.es, record - 0x18, next)
            if (vm.global8(0x470) == 0 && read8(vm, nodes, node) < 0x80) {
                write8(vm, nodes, node, 1)
            } else {
                write16(vm, nodes, node + 4, vm.global16(0x463))
                vm.setGlobal16(0x463, node)
                DisplayNodes.unlinkFromView(vm, node)
            }
            node = read16(vm, vm.es, record - 0x18)
        }
        vm.setGlobal8(0x470, 0)
    }

    // 0x6ee4: distrugge l'oggetto handle (anche in cs:[0x385]). Un handle negativo o una voce libera azzerano solo
    // cs:[0x470] (null). Altrimenti: toglie i nodi, sposta in basso il resto della memoria degli oggetti sopra il
    // suo record, abbassa cs:[0x44f] e le voci della tabella sopra il record, toglie la voce dalla lista, la mette
    // sulla lista libera cs:[0x455] e cs:[0x453]--. Se era l'oggetto in esecuzione, cs:[0x381] passa al precedente
    // e il turno finisce (TURN_OVER); altrimenti restituisce il record dell'oggetto in esecuzione (anche cs:[0x391]).
    fun destroyObject(vm: ScriptVm, handle: Int): Int? {
        val table = vm.global16(0x449)
        val record = vm.global16((handle + table) and 0xFFFF)
        if (handle and 0x8000 != 0 || record == 0) {
            vm.setGlobal8(0x470, 0)
            return null
        }
        removeObjectNodes(vm, record)
        val classSegment = read16(vm, vm.es, record - 0x12)
        val classOffset = read16(vm, vm.es, record - 0x14)
        fun classWord(k: Int) = read16(vm, classSegment, classOffset + k)
        val below = (classWord(0x12) + classWord(0x16) + 0x34) and 0xFFFF
        val start = (record - below) and 0xFFFF
        val size = (below + classWord(0x14)) and 0xFFFF
        val source = (start + size) and 0xFFFF
        val end = vm.global16(0x44F)
        val words = ((end - source) and 0xFFFF) shr 1
        val es = vm.es * 16
        if (start + 2 * words <= 0x10000 && source + 2 * words <= 0x10000) {
            copyBytes(vm, es + start, es + source, 2 * words)
        } else {
            for (k in 0 until words) {
                vm.memory.write16(es + ((start + 2 * k) and 0xFFFF), vm.memory.read16(es + ((source + 2 * k) and 0xFFFF)))
            }
        }
        vm.setGlobal16(0x44F, end - size)
        var previous = 0
        var bx = 0
        while (true) {
            val next = vm.global16((bx + table + 4) and 0xFFFF)
            if (vm.global16(0x385) == next) previous = bx
            bx = next
            if (bx == 0) break
            val other = vm.global16((bx + table) and 0xFFFF)
            if (record <= other) vm.setGlobal16((bx + table) and 0xFFFF, other - size)
        }
        val destroyed = vm.global16(0x385)
        vm.setGlobal16((previous + table + 4) and 0xFFFF, vm.global16((destroyed + table + 4) and 0xFFFF))
        vm.setGlobal16((destroyed + table) and 0xFFFF, 0)
        vm.setGlobal16((destroyed + table + 4) and 0xFFFF, vm.global16(0x455))
        vm.setGlobal16(0x455, destroyed)
        vm.setGlobal16(0x453, vm.global16(0x453) - 1)
        if (vm.global16(0x381) == destroyed) {
            vm.setGlobal16(0x381, previous)
            return TURN_OVER
        }
        val running = vm.global16((vm.global16(0x381) + table) and 0xFFFF)
        vm.setGlobal16(0x391, running)
        return running
    }

    // Il turno dell'oggetto finisce: l'originale riprende lo scheduler a 0x1590.
    private fun endTurn(vm: ScriptVm): Boolean {
        vm.objectGone = true
        return SKIP
    }

    // 0x1cef: valuta un handle a 0x573d (la pila dei valori non riparte: BX è ancora il codice * 2); se è > 0,
    // cs:[0x385] = handle e lo distrugge.
    private fun destroyStatement(vm: ScriptVm): Boolean {
        if (vm.evalNext() == SKIP) return CONTINUE
        val handle = vm.dx
        if (handle and 0x8000 != 0 || handle == 0) return CONTINUE
        vm.setGlobal16(0x385, handle)
        val result = destroyObject(vm, handle)
        if (result == TURN_OVER) return endTurn(vm)
        if (result != null) vm.bp = result
        return CONTINUE
    }

    // 0x41: distrugge un oggetto.
    fun destroy(vm: ScriptVm): Boolean {
        vm.bx = 0x41 * 2
        return destroyStatement(vm)
    }

    // 0x1ce5 (0xde): come 0x41 con cs:[0x470] = 1, cioè i nodi si liberano subito.
    fun destroyNow(vm: ScriptVm): Boolean {
        vm.setGlobal8(0x470, 1)
        vm.bx = 0xDE * 2
        return destroyStatement(vm)
    }

    // 0x1d16 (0x44): l'oggetto 0 esce dal programma; ogni altro oggetto distrugge se stesso.
    fun destroySelf(vm: ScriptVm): Boolean {
        val current = vm.global16(0x381)
        if (current == 0) throw ProgramExit("statement 0x44 in object 0")
        vm.setGlobal16(0x385, current)
        if (destroyObject(vm, current) == TURN_OVER) return endTurn(vm)
        return CONTINUE
    }

    // ------------------------------------------------------------------ scaricamento

    // 0x6b26-0x6b6d: copia la memoria delle classi dal segmento source al segmento destination a blocchi di 64 KB.
    // AX = paragraphs >> 4 conta unità da 256 byte; un blocco è di 64 KB finché AX - 0x100 non è negativo,
    // altrimenti (paragraphs & 0xfff) * 16 byte (0 vale 64 KB); si ferma quando AX <= 0 dopo un blocco (un resto
    // sotto i 256 byte dopo blocchi interi non si copia).
    fun moveParagraphs(vm: ScriptVm, destination: Int, source: Int, paragraphs: Int) {
        var ax = paragraphs shr 4
        var to = destination
        var from = source
        while (true) {
            ax = (ax - 0x100) and 0xFFFF
            val cx = if (ax and 0x8000 == 0) 0 else ((paragraphs and 0xFFF) shl 4) and 0xFFFF
            val count = ((cx - 1) and 0xFFFF) + 1
            copyBytes(vm, to * 16, from * 16, count)
            if (signed16(ax) <= 0) return
            to = (to + 0x1000) and 0xFFFF
            from = (from + 0x1000) and 0xFFFF
        }
    }

    // 0x3d: scarica la classe con l'id nello script.
    fun unload(vm: ScriptVm): Boolean {
        vm.setGlobal16(0x383, vm.fetch16())
        return unloadClass(vm)
    }

    // 0x6ab6: scarica la classe cs:[0x383], se non è -1, non è la classe dell'oggetto in esecuzione ed è caricata.
    // Le classi caricate sopra scendono (memoria e segmenti nella tabella), la sua voce si toglie (cs:[0x447] -= 4,
    // cs:[0x445]--), cs:[0x441] scende della memoria liberata, i suoi oggetti si distruggono (0x6ee4), ogni altro
    // oggetto sopra abbassa il segmento della classe es:[rec-0x12] e dello script es:[rec-6], e così i segmenti
    // della grafica (nodo+0xa, nodo+0x14) dei nodi di ogni vista, tranne lo stato 0xff a +0x21. Scende anche il
    // segmento dello script DS, se sta sopra.
    //
    // Stranezza dell'originale, tenuta: 0x6ee4 lascia in BP il record dell'oggetto in esecuzione, mentre questo
    // ciclo tiene in BP l'id della classe; dopo una distruzione confronta i record con quel valore e prosegue dal
    // collegamento della voce liberata, cioè lungo la lista libera. Il BP dell'oggetto in esecuzione torna com'era.
    fun unloadClass(vm: ScriptVm): Boolean {
        val classId = vm.global16(0x383)
        if (classId == 0xFFFF || classId == vm.object16(-0x10)) return CONTINUE
        val found = findClass(vm, classId) ?: return CONTINUE
        val segment = found.segment
        vm.setGlobal16(0x393, found.after - 4)
        vm.setGlobal16(0x397, segment)
        var next = 0xFFFF
        var bx = (vm.global16(0x439) - 4) and 0xFFFF
        while (true) {
            bx = (bx + 4) and 0xFFFF
            if (bx == vm.global16(0x447)) break
            val other = vm.global16((bx + 2) and 0xFFFF)
            if (other <= segment || other >= next) continue
            next = other
        }
        vm.setGlobal16(0x399, next)
        if (next == 0xFFFF) {
            vm.setGlobal16(0x399, vm.global16(0x441))
        } else {
            moveParagraphs(vm, segment, next, (vm.global16(0x441) - next) and 0xFFFF)
        }
        var distance = (vm.global16(0x399) - vm.global16(0x397)) and 0xFFFF
        vm.setGlobal16(0x441, vm.global16(0x441) - distance)
        vm.setGlobal16(0x395, distance)
        var di = vm.global16(0x393)
        var si = (di + 4) and 0xFFFF
        val count = (vm.global16(0x447) - si) and 0xFFFF
        if (count != 0) copyBytes(vm, MemoryLayout.ENGINE_BASE + di, MemoryLayout.ENGINE_BASE + si, 2 * (count shr 1))
        vm.setGlobal16(0x447, vm.global16(0x447) - 4)
        vm.setGlobal16(0x445, vm.global16(0x445) - 1)
        val low = vm.global16(0x397)
        distance = vm.global16(0x395)
        di = vm.global16(0x439)
        while (true) {
            di = (di + 4) and 0xFFFF
            val other = vm.global16((di - 2) and 0xFFFF)
            if (other >= low) vm.setGlobal16((di - 2) and 0xFFFF, other - distance)
            if (di >= vm.global16(0x447)) break
        }

        val savedEs = vm.es
        val es = vm.global16(0x44D)
        vm.es = es
        var bp = classId
        val table = vm.global16(0x449)
        bx = 0
        while (true) {
            bx = vm.global16((bx + table + 4) and 0xFFFF)
            if (bx == 0) break
            si = vm.global16((bx + table) and 0xFFFF)
            if (read16(vm, es, si - 0x10) == bp) {
                vm.setGlobal16(0x385, bx)
                val result = destroyObject(vm, bx)
                if (result == TURN_OVER) {
                    vm.es = es
                    return endTurn(vm)
                }
                if (result != null) bp = result
                continue
            }
            if (read16(vm, es, si - 0x12) < low) continue
            write16(vm, es, si - 0x12, read16(vm, es, si - 0x12) - distance)
            write16(vm, es, si - 6, read16(vm, es, si - 6) - distance)
        }

        var view = vm.global16(0x493)
        if (view != 0) {
            val main = vm.global16(0x473)
            val nodes = vm.global16(0x461)
            while (true) {
                var node = read16(vm, es, view + main + 2)
                while (true) {
                    node = read16(vm, nodes, node + 6)
                    if (node == 0) break
                    if (read8(vm, nodes, node + 0x21) == 0xFF) continue
                    for (k in listOf(0xA, 0x14)) {
                        val value = read16(vm, nodes, node + k)
                        if (value >= low) write16(vm, nodes, node + k, value - distance)
                    }
                }
                view = read16(vm, es, view + main + 4)
                if (view == 0) break
            }
        }
        vm.es = savedEs
        if (vm.ds >= vm.global16(0x397)) vm.ds = (vm.ds - vm.global16(0x395)) and 0xFFFF
        return CONTINUE
    }

    // ------------------------------------------------------------------ creazione

    // 0x6d8b: prende la prima voce della lista libera cs:[0x455], la collega nella lista degli oggetti subito dopo
    // l'oggetto in esecuzione cs:[0x381] (CX = il suo vecchio collegamento), la conta (cs:[0x453]; oltre il massimo
    // cs:[0x451] errore fatale 5) e ne fa il record (0x6dcf). Restituisce l'offset del record; l'handle è cs:[0x385].
    fun createObject(vm: ScriptVm, segment: Int, offset: Int): Int {
        val table = vm.global16(0x449)
        val current = vm.global16(0x381)
        val after = vm.global16((current + table + 4) and 0xFFFF)
        vm.cx = after
        val handle = vm.global16(0x455)
        vm.setGlobal16((current + table + 4) and 0xFFFF, handle)
        vm.setGlobal16(0x455, vm.global16((handle + table + 4) and 0xFFFF))
        vm.setGlobal16((handle + table + 4) and 0xFFFF, after)
        vm.setGlobal16(0x453, vm.global16(0x453) + 1)
        if (signed16(vm.global16(0x453)) > signed16(vm.global16(0x451))) throw FatalError(5)
        vm.setGlobal16(0x385, handle)
        return initRecord(vm, segment, offset)
    }

    // ------------------------------------------------------------------ record di un oggetto

    // 0x6dcf: il record dell'oggetto cs:[0x385] della classe a segment:offset, dalla fine dello heap:
    // [classe+0x12] byte di pila delle chiamate, [classe+0x16] byte di coda dei messaggi, l'intestazione di
    // 0x34 byte, poi [classe+0x14] byte di variabili azzerate. Oltre il segmento limite cs:[0x459] errore
    // fatale 0xc (cs:[0x44f] e la voce della tabella sono già scritti). Restituisce l'offset del record.
    fun initRecord(vm: ScriptVm, segment: Int, offset: Int): Int {
        fun classWord(at: Int): Int = read16(vm, segment, offset + at)

        val table = vm.global16(0x449)
        val top = (vm.global16(0x44F) + classWord(0x12)) and 0xFFFF
        vm.setGlobal16(0x38B, top)
        val record = (top + classWord(0x16) + 0x34) and 0xFFFF
        val handle = vm.global16(0x385)
        vm.setGlobal16((table + handle) and 0xFFFF, record)
        vm.setGlobal16(0x38D, record)
        val variableBytes = classWord(0x14)
        val end = (record + variableBytes) and 0xFFFF
        vm.setGlobal16(0x44F, end)
        if ((((end shr 4) + 1 + vm.global16(0x44D)) and 0xFFFF) >= vm.global16(0x459)) throw FatalError(0xC)
        val es = vm.es
        check((variableBytes and 1) == 0) { "odd variable size: the original's clearing loop never ends" }
        // Come l'originale: si azzera dall'ultima parola verso la prima; con 0 byte il giro fa tutto il segmento.
        var remaining = variableBytes
        while (true) {
            write16(vm, es, remaining + record - 2, 0)
            remaining = (remaining - 2) and 0xFFFF
            if (remaining == 0) break
        }

        fun word(at: Int, value: Int) = write16(vm, es, record + at, value)
        fun byte(at: Int, value: Int) = write8(vm, es, record + at, value)

        val stackPointer = (vm.global16(0x38B) - record) and 0xFFFF
        word(-0xA, stackPointer)
        word(-0x1C, stackPointer)
        word(-0x1E, stackPointer)
        word(-8, offset + 2 + classWord(2))
        word(-6, segment)
        word(-0x10, classWord(0))
        word(-0x14, 0)
        word(-0x12, segment)
        byte(-0x2E, read8(vm, segment, offset + 5))
        byte(-2, 1)
        byte(-1, 1)
        byte(-4, 0xFF)
        word(-0x1A, 0xFFFF)
        word(-0xE, handle)
        byte(-0x24, 2)
        word(-0x18, 0)
        word(-0xC, 0)
        word(-0x22, 0)
        word(-0x20, 0)
        byte(-3, 0)
        byte(-0x25, 0)
        byte(-0x26, 0xFF)
        byte(-0x2A, 0)
        byte(-0x28, 0)
        byte(-0x2C, 0)
        byte(-0x2D, 0)
        byte(-0x2F, 0)
        word(-0x32, 0)
        word(-0x34, 0)
        byte(-0x30, 0)
        return record
    }

    // ------------------------------------------------------------------ lettura del corpo di un file

    // 0x6751 con il codec di tipo 0xa0 (0x68ed): decomprime il resto del file a segment:offset finché l'uscita
    // arriva a segment:offset + high:low. Il controllo si fa solo dopo una serie di byte letterali e dopo una
    // copia, quindi l'ultimo pezzo può scrivere oltre. Il file si legge a blocchi di 0x1f40 byte nel buffer
    // far cs:[0x3d9]; i suoi primi 8 byte (i bit delle distanze) vanno a cs:0x6a1f.
    // Alla fine cs:[0x393] = segmento finale, cs:[0x395] = offset finale, che è anche il risultato.
    fun decompress(vm: ScriptVm, file: LoaderFile, segment: Int, offset: Int, high: Int, low: Int): Int {
        var di = low + offset
        var ax = high
        if (di > 0xFFFF) ax = (ax + 1) and 0xFFFF
        di = di and 0xFFFF
        vm.setGlobal16(0x3BD, offset)
        vm.setGlobal16(0x3BF, segment)
        ax = (swapBytes(ax) shl 4) and 0xFFFF
        val endSegment = (segment + ax + (di shr 4)) and 0xFFFF
        di = di and 0xF
        vm.setGlobal16(0x674F, endSegment)
        if ((vm.global8(0x3D6) and 0xF0) != 0xA0) {
            throw NotPortedYet("compression type 0x${hex(vm.global8(0x3D6), 2)} (0x6846/0x686e)")
        }
        vm.setGlobal16(0x399, di)
        val bufferSegment = vm.global16(0x3DB)
        val bufferOffset = vm.global16(0x3D9)
        vm.setGlobal16(0x3B9, (bufferOffset + READ_BUFFER_SIZE) and 0xFFFF)
        readFile(vm, file, bufferSegment, bufferOffset, READ_BUFFER_SIZE)
        for (index in 0 until 8) vm.setGlobal8(0x6A1F + index, read8(vm, bufferSegment, bufferOffset + index))
        val bits = BitReader(vm, file, bufferSegment, bufferOffset)
        var ds = segment
        var si = offset

        fun done(): Boolean {
            val paragraph = (ds + (si shr 4)) and 0xFFFF
            if (paragraph != endSegment) return paragraph > endSegment
            return (si and 0xF) >= vm.global16(0x399)
        }

        while (!done()) {
            if (bits.read(1) != 0) {
                // Una serie di byte letterali: la lunghezza a gruppi di 2 bit, finché un gruppo non vale 3.
                var count = 0
                while (true) {
                    val group = bits.read(2)
                    count += group
                    if (group != 3) break
                }
                count = (count + 1) and 0xFFFF
                if (count + si > 0xFFFF) {
                    ds = (ds + (si shr 4)) and 0xFFFF
                    si = si and 0xF
                }
                repeat(count) {
                    write8(vm, ds, si, bits.read(8))
                    si = (si + 1) and 0xFFFF
                }
                if (done()) break
            }
            // Una copia da più indietro nell'uscita: 3 bit dicono quanti bit ha la distanza.
            val index = bits.read(3)
            val distanceBits = vm.global8(0x6A1F + index)
            var count: Int
            val distance: Int
            if ((index and 3) == 0) {
                distance = bits.read(distanceBits)
                count = 0
                while (true) {
                    val group = bits.read(3)
                    count += group
                    if (group != 7) break
                }
                count += 4
            } else {
                count = index and 3
                distance = bits.read(distanceBits)
            }
            count = (count + 1) and 0xFFFF
            val back = (-distance) and 0xFFFF
            if (si <= distance) {
                val adjust = ((((distance + 1) and 0xFFFF) or 0xF) + 1) and 0xFFFF
                si = (si + adjust) and 0xFFFF
                ds = (ds - (adjust shr 4)) and 0xFFFF
            }
            if (count + si > 0xFFFF) {
                val adjust = ((((count + si) and 0xFFFF) or 0xF) + 1) and 0xFFFF
                si = (si - adjust) and 0xFFFF
                ds = (ds + (adjust shr 4)) and 0xFFFF
            }
            repeat(count) {
                write8(vm, ds, si, read8(vm, ds, back + si - 1))
                si = (si + 1) and 0xFFFF
            }
        }
        vm.setGlobal16(0x393, endSegment)
        vm.setGlobal16(0x395, vm.global16(0x399))
        return vm.global16(0x395)
    }

    // 0x670d: legge high:low byte (un prestito della sottrazione del chiamante abbassa high) a segment:offset,
    // a blocchi di 0xffff byte, avanzando il segmento di 0xfff e l'offset di 0xf per blocco.
    // Restituisce l'ultimo conteggio più l'offset finale, e il segmento finale.
    fun readPlain(
        vm: ScriptVm,
        file: LoaderFile,
        segment: Int,
        offset: Int,
        high: Int,
        low: Int,
        borrow: Boolean,
    ): Pair<Int, Int> {
        var ax = if (borrow) (high - 1) and 0xFFFF else high
        var cx = low
        var dx = offset
        var currentSegment = segment
        if (signed16(ax) > 0) {
            vm.setGlobal16(0x391, cx)
            ax = ax and 0xF
            while (true) {
                readFile(vm, file, currentSegment, dx, 0xFFFF)
                currentSegment = (currentSegment + 0xFFF) and 0xFFFF
                dx = (dx + 0xF) and 0xFFFF
                vm.setGlobal16(0x391, vm.global16(0x391) + 1)
                if (vm.global16(0x391) != 0) ax = (ax - 1) and 0xFFFF
                if (signed16(ax) <= 0) break
            }
            cx = vm.global16(0x391)
        }
        if (cx != 0) readFile(vm, file, currentSegment, dx, cx)
        return Pair((cx + dx) and 0xFFFF, currentSegment)
    }

    // 0x66c2 / 0x6589: carica il resto del file aperto a cs:[0x441]:cs:[0x43f] secondo l'intestazione a cs:0xf6c
    // (dimensione a 24 bit; nel byte dei flag il bit 7 vuol dire compresso; cs:[0x3d6] = flag senza il bit 0).
    // La dimensione conta anche gli headerSize byte già letti. Restituisce segmento, offset e CX per 0x6cf1.
    fun loadBody(vm: ScriptVm, file: LoaderFile, headerSize: Int): Triple<Int, Int, Int> {
        val segment = vm.global16(0x441)
        val offset = vm.global16(0x43F)
        val ax = vm.global16(0xF6E)
        val cx = vm.global16(0xF6C)
        val flags = (ax shr 8) and 0xFE
        vm.setGlobal8(0x3D6, flags)
        val low = (cx - headerSize) and 0xFFFF
        val end: Int
        if ((flags and 0x80) != 0) {
            end = decompress(vm, file, segment, offset, ax and 0xFF, low)
        } else {
            val (plainEnd, lastSegment) =
                readPlain(vm, file, segment, offset, (flags shl 8) or (ax and 0xFF), low, cx < headerSize)
            end = plainEnd
            vm.setGlobal16(0x393, lastSegment)
        }
        return Triple(segment, offset, end)
    }

    // ------------------------------------------------------------------ conversione della grafica e dei suoni

    // 0x7f49: adatta la grafica di una classe caricata al display. Su quelli a 2 bit i pixel a 4 bit diventano
    // a 2 bit con un retino (riga più colonna pari o dispari); su EGA e VGA diventano 4 piani di bit.
    fun convertGraphics(vm: ScriptVm, segment: Int, offset: Int) {
        val graphics = farAdd(segment, offset, read16(vm, segment, offset + 0xE), read16(vm, segment, offset + 0x10))
        var es = graphics.segment
        var di = graphics.offset
        val count = (read16(vm, es, di + 4) - 1) and 0xFFFF
        vm.setGlobal16(0x395, count)
        if ((count and 0x8000) != 0) return
        val list = farAdd(es, di, read16(vm, es, di), read16(vm, es, di + 2))
        val ds = list.segment
        var si = list.offset
        // La palette di 16 parole sta a graphics + [graphics+0x12] (32 bit) + 0x20.
        val low = read16(vm, es, di + 0x12)
        var high = read16(vm, es, di + 0x14)
        var paletteOffset = di + low
        if (paletteOffset > 0xFFFF) high += 1
        paletteOffset = ((paletteOffset and 0xFFFF) + 0x20) and 0xFFFF
        high = high and 0xFFFF
        es = (es + ((swapBytes(high) shl 4) and 0xFFFF) + (paletteOffset shr 4)) and 0xFFFF
        di = paletteOffset and 0xF
        val twoBits = vm.global16(0x24) in twoBitDisplays
        for (index in 0 until 16) {
            val word = read16(vm, es, di + 2 * index)
            if (!twoBits) vm.setGlobal8(0x7F44, 1)
            write16(vm, es, di + 2 * index, if (twoBits) word and 0x0F0F else (word shr 4) and 0x0F0F)
        }
        if (twoBits) vm.setGlobal8(0x7F44, 0)
        vm.setGlobal16(0x3A9, read16(vm, es, di))
        while (true) {
            val entry = farAdd(ds, si, read16(vm, ds, si), read16(vm, ds, si + 2))
            val kind = read8(vm, entry.segment, entry.offset)
            if (!twoBits) {
                convertPlanar(vm, es, di, entry.segment, entry.offset)
            } else if (kind == 1) {
                write16(vm, es, di, vm.global16(0x3A9))
                val colour = read8(vm, entry.segment, entry.offset + 1)
                write8(vm, entry.segment, entry.offset + 1, read8(vm, es, di + 2 * colour))
            } else if (kind == 0 || kind == 2) {
                write16(vm, es, di, if (kind != 0) vm.global16(0x3A9) else 0)
                vm.setGlobal8(0x7F43, if (kind != 0) 1 else 0)
                convertSprite(vm, es, di, entry.segment, entry.offset)
            }
            si = (si + 4) and 0xFFFF
            vm.setGlobal16(0x395, vm.global16(0x395) - 1)
            if ((vm.global16(0x395) and 0x8000) != 0) return
        }
    }

    // 0x80d4-0x8166: i pixel a 4 bit da +6 (larghezza a +2, righe - 1 a +4) diventano a 2 bit, sul posto.
    // Il tipo 0 (con maschera) costruisce anche la maschera: 3 per ogni pixel di colore 0.
    fun convertSprite(vm: ScriptVm, es: Int, di: Int, ds: Int, start: Int) {
        val words = ((((read16(vm, ds, start + 2) + 1) and 0xFFFF) shr 2) - 1) and 0xFFFF
        vm.setGlobal16(0x39F, read16(vm, ds, start + 4))
        vm.setGlobal16(0x39D, words)
        var si = (start + 6) and 0xFFFF
        var bp = si
        vm.setGlobal16(0x3C1, words)
        val masked = vm.global8(0x7F43) == 0
        while (true) {
            vm.setGlobal16(0x39D, vm.global16(0x3C1))
            while (true) {
                val word = read16(vm, ds, si)
                si = (si + 2) and 0xFFFF
                var ax = swapBytes(word)
                var dx = 0
                val oddRow = vm.global16(0x39F) and 1
                for (cx in listOf(4, 3, 2, 1)) {
                    var bl = ((ax shr 8) shr 3) and 0x1E
                    if ((cx and 1) != 0) bl = bl or 1
                    if (oddRow != 0) bl = bl xor 1
                    dx = (dx shl 2) and 0xFFFF
                    dx = dx or (read8(vm, es, di + bl) shl 8)
                    if ((bl and 0x1E) == 0) dx = dx or 3
                    ax = (ax shl 4) and 0xFFFF
                }
                if (masked) {
                    write16(vm, ds, bp, dx)
                    bp = (bp + 2) and 0xFFFF
                } else {
                    write8(vm, ds, bp, dx shr 8)
                    bp = (bp + 1) and 0xFFFF
                }
                vm.setGlobal16(0x39D, vm.global16(0x39D) - 1)
                if ((vm.global16(0x39D) and 0x8000) != 0) break
            }
            vm.setGlobal16(0x39F, vm.global16(0x39F) - 1)
            if ((vm.global16(0x39F) and 0x8000) != 0) return
        }
    }

    // 0x8187: un'immagine per i display a 16 colori. Il tipo 1 passa il suo byte di colore per la palette
    // (salvo con cs:[0x423] = 1). I tipi 0 e 2, riga per riga: ogni pixel passa per la palette (saltato con
    // cs:[0x423] = 1), poi ogni 4 byte (8 pixel) diventano un byte per piano. Il tipo 0 mette i piani sul posto;
    // il tipo 2 li scrive in quattro buffer da 0x1f40 byte a far cs:[0x4a1] e alla fine li ricopia, un piano
    // dopo l'altro.
    fun convertPlanar(vm: ScriptVm, es: Int, di: Int, ds: Int, start: Int) {
        vm.setGlobal16(0x7F45, vm.global16(0x4A1))
        vm.setGlobal16(0x7F47, vm.global16(0x4A3))
        val kind = read8(vm, ds, start)
        if (kind == 1) {
            if (vm.global8(0x423) != 1) {
                write16(vm, es, di, vm.global16(0x3A9))
                write8(vm, ds, start + 1, read8(vm, es, di + 2 * read8(vm, ds, start + 1)))
            }
            return
        }
        if (kind != 0 && kind != 2) return
        vm.setGlobal8(0x7F43, if (kind != 0) 1 else 0)
        write16(vm, es, di, if (kind != 0) vm.global16(0x3A9) else 0)
        val words = ((((read16(vm, ds, start + 2) + 1) and 0xFFFF) shr 2) - 1) and 0xFFFF
        vm.setGlobal16(0x39F, read16(vm, ds, start + 4))
        vm.setGlobal16(0x39D, words)
        var si = (start + 6) and 0xFFFF
        val firstRow = si
        vm.setGlobal16(0x3C1, words)
        val planes = IntArray(4)
        while (true) {
            val row = si
            if (vm.global8(0x423) != 1) {
                vm.setGlobal16(0x39D, vm.global16(0x3C1))
                while (true) {
                    val word = read16(vm, ds, si)
                    var ax = swapBytes(word)
                    var dx = 0
                    val oddRow = vm.global16(0x39F) and 1
                    for (cx in listOf(4, 3, 2, 1)) {
                        var bl = ((ax shr 8) shr 3) and 0x1E
                        if ((cx and 1) != 0) bl = bl or 1
                        if (oddRow != 0) bl = bl xor 1
                        dx = (dx shl 4) and 0xFFFF
                        dx = dx or read8(vm, es, di + bl)
                        ax = (ax shl 4) and 0xFFFF
                    }
                    write16(vm, ds, si, swapBytes(dx))
                    si = (si + 2) and 0xFFFF
                    vm.setGlobal16(0x39D, vm.global16(0x39D) - 1)
                    if ((vm.global16(0x39D) and 0x8000) != 0) break
                }
            }
            si = row
            vm.setGlobal16(0x39D, vm.global16(0x3C1))
            while (true) {
                planes.fill(0)
                for (index in 0 until 4) {
                    val byte = read8(vm, ds, si + index)
                    for (bit in 7 downTo 0) {
                        val plane = (3 - bit) and 3
                        planes[plane] = ((planes[plane] shl 1) or ((byte shr bit) and 1)) and 0xFF
                    }
                }
                if (vm.global8(0x7F43) == 1) {
                    val planeSegment = vm.global16(0x7F47)
                    val planeOffset = vm.global16(0x7F45)
                    for (plane in 0 until 4) {
                        write8(vm, planeSegment, planeOffset + READ_BUFFER_SIZE * plane, planes[plane])
                    }
                    vm.setGlobal16(0x7F45, planeOffset + 1)
                } else {
                    write16(vm, ds, si, planes[0] or (planes[1] shl 8))
                    write16(vm, ds, si + 2, planes[2] or (planes[3] shl 8))
                }
                si = (si + 4) and 0xFFFF
                vm.setGlobal16(0x39D, vm.global16(0x39D) - 2)
                if ((vm.global16(0x39D) and 0x8000) != 0) break
            }
            vm.setGlobal16(0x39F, vm.global16(0x39F) - 1)
            if ((vm.global16(0x39F) and 0x8000) != 0) break
        }
        if (vm.global8(0x7F43) == 1) {
            val planeSegment = vm.global16(0x7F47)
            val wordsPerPlane = vm.global16(0x7F45) shr 1
            var destination = firstRow
            for (plane in 0 until 4) {
                for (index in 0 until wordsPerPlane) {
                    write16(vm, ds, destination, read16(vm, planeSegment, READ_BUFFER_SIZE * plane + 2 * index))
                    destination = (destination + 2) and 0xFFFF
                }
            }
        }
    }

    // 0x7df0 (solo dopo un file compresso, cs:[0x3d6] != 0): espande i suoni a 4 bit codificati per differenze.
    // Un suono di tipo 1 o 2 con il byte +6 = 1 ha (lunghezza [+2] - 0x74) / 2 byte di codice da +0x74:
    // si copiano nel buffer far cs:[0x3d9] e si decodificano sul posto, il primo byte così com'è, poi due
    // campioni per byte, ognuno sommando la voce della tabella cs:0x7de0 di un nibble (prima quello alto).
    // Gli ultimi due campioni si azzerano e la lunghezza scende di 2.
    fun convertSounds(vm: ScriptVm, segment: Int, offset: Int) {
        if (vm.global8(0x3D6) == 0) return
        val graphics = farAdd(segment, offset, read16(vm, segment, offset + 0xE), read16(vm, segment, offset + 0x10))
        val es = graphics.segment
        val di = graphics.offset
        val count = (read16(vm, es, di + 0x10) - 1) and 0xFFFF
        vm.setGlobal16(0x395, count)
        if ((count and 0x8000) != 0) return
        val list = farAdd(es, di, read16(vm, es, di + 0xC), read16(vm, es, di + 0xE))
        val ds = list.segment
        var si = list.offset
        val bufferSegment = vm.global16(0x3DB)
        val bufferOffset = vm.global16(0x3D9)
        while (true) {
            val sound = farAdd(ds, si, read16(vm, ds, si), read16(vm, ds, si + 2))
            val type = read8(vm, sound.segment, sound.offset)
            if ((type == 1 || type == 2) && read8(vm, sound.segment, sound.offset + 6) == 1) {
                expandSound(vm, sound, bufferSegment, bufferOffset)
            }
            si = (si + 4) and 0xFFFF
            vm.setGlobal16(0x395, vm.global16(0x395) - 1)
            if ((vm.global16(0x395) and 0x8000) != 0) return
        }
    }

    private fun expandSound(vm: ScriptVm, sound: FarPointer, bufferSegment: Int, bufferOffset: Int) {
        val segment = sound.segment
        val data = (sound.offset + 0x74) and 0xFFFF
        val codeBytes = ((read16(vm, segment, sound.offset + 2) - 0x74) and 0xFFFF) shr 1
        for (index in 0 until 2 * (codeBytes shr 1)) {
            write8(vm, bufferSegment, bufferOffset + index, read8(vm, segment, data + index))
        }
        var source = bufferOffset
        var destination = data
        var sample = read8(vm, bufferSegment, source)
        source = (source + 1) and 0xFFFF
        write8(vm, segment, destination, sample)
        destination = (destination + 1) and 0xFFFF
        // Come il LOOP dell'originale: un conteggio di 0 fa 0x10000 giri.
        val loops = ((codeBytes - 1) and 0xFFFF).let { if (it == 0) 0x10000 else it }
        repeat(loops) {
            val byte = read8(vm, bufferSegment, source)
            source = (source + 1) and 0xFFFF
            for (nibble in listOf(byte shr 4, byte and 0xF)) {
                sample = (sample + vm.global8(0x7DE0 + nibble)) and 0xFF
                write8(vm, segment, destination, sample)
                destination = (destination + 1) and 0xFFFF
            }
        }
        write8(vm, segment, destination - 1, 0)
        write8(vm, segment, destination - 2, 0)
        write16(vm, segment, sound.offset + 2, read16(vm, segment, sound.offset + 2) - 2)
    }

    // ------------------------------------------------------------------ livello

    // 0x668c: carica la classe cs:[0x383] dal file name, se una classe con quell'id non è già caricata;
    // la classe 0 carica invece un livello (0x644a). L'intestazione di 6 byte va a cs:0xf6c; con la parola +4
    // a zero il file è un livello e si continua come caricamento di livello (0x6459).
    fun loadClass(vm: ScriptVm, name: String) {
        if (vm.global16(0x383) == 0) return loadLevel(vm, name)
        if (findClass(vm, vm.global16(0x383)) != null) {
            vm.cx = (vm.global16(0x445) * 4 + vm.global16(0x439)) and 0xFFFF
            return
        }
        val file = openFile(vm, name)
        readFile(vm, file, ENGINE_SEGMENT, 0xF6C, 6)
        if (vm.global16(0xF70) == 0) return loadLevelBody(vm, file)
        val (segment, offset, cx) = loadBody(vm, file, 6)
        registerClass(vm, segment, offset, cx)
        vm.cx = cx
        vm.dx = offset
    }

    // 0x644a: apre il file principale del livello e lo carica.
    fun loadLevel(vm: ScriptVm, name: String) {
        val file = openFile(vm, name)
        readFile(vm, file, ENGINE_SEGMENT, 0xF6C, 6)
        loadLevelBody(vm, file)
    }

    // 0x6cab: le voci da 0 a massimo - 2 azzerate e concatenate (la voce k punta a k + 6); la voce 0 è da sola
    // nella lista degli oggetti, conteggio 1, lista libera da 6. L'ultima voce non si tocca.
    fun initObjectTable(vm: ScriptVm) {
        val di = vm.global16(0x449)
        var bx = 0
        var cx = 1
        while (true) {
            bx = (bx + 6) and 0xFFFF
            cx += 1
            val si = (bx + di) and 0xFFFF
            vm.setGlobal16((si - 2) and 0xFFFF, bx)
            vm.setGlobal16((si - 6) and 0xFFFF, 0)
            vm.setGlobal16((si - 4) and 0xFFFF, 0)
            if (signed16(cx) >= signed16(vm.global16(0x451))) break
        }
        vm.setGlobal16((di + 4) and 0xFFFF, 0)
        vm.setGlobal16(0x453, 1)
        vm.setGlobal16(0x455, 6)
    }

    // 0x65f2: i nodi di visualizzazione a far cs:[0x457]: tre riservati a +2 (schermo intero, cs:[0x465]),
    // +0x28 (cs:[0x64f]) e +0x4e (stato 0xfe, cs:[0x469]), poi una lista libera da +0x74 (cs:[0x463])
    // di nodi da 0x26 byte fino al segmento cs:[0x45d].
    fun initDisplayPool(vm: ScriptVm) {
        var si = vm.global16(0x457)
        val ds = vm.global16(0x459)
        vm.setGlobal16(0x45F, si)
        vm.setGlobal16(0x461, ds)
        si = (si + 2) and 0xFFFF
        vm.setGlobal16(0x465, si)
        write16(vm, ds, si + 0xC, 0)
        write16(vm, ds, si + 0xE, 0)
        write16(vm, ds, si + 0x16, 0x13F)
        write16(vm, ds, si + 0x18, 0xC7)
        si = (si + 0x26) and 0xFFFF
        write8(vm, ds, si + 1, 0)
        vm.setGlobal16(0x64F, si)
        si = (si + 0x26) and 0xFFFF
        vm.setGlobal16(0x469, si)
        write16(vm, ds, si + 0xC, 0)
        write16(vm, ds, si + 0xE, 0)
        write8(vm, ds, si, 0xFE)
        vm.setGlobal8(0x46B, 0)
        si = (si + 0x26) and 0xFFFF
        vm.setGlobal16(0x463, si)
        var di = si
        while (true) {
            si = (si + 0x26) and 0xFFFF
            if (si > 0xFFD9) break
            write16(vm, ds, di + 4, si)
            di = si
            if ((((di shr 4) + ds) and 0xFFFF) >= vm.global16(0x45D)) break
        }
        write16(vm, ds, di - 0x26 + 4, 0)
    }

    // 0x6459-0x65e9: l'intestazione del livello di 16 byte va a cs:0xf72 (+0 dimensione della tabella delle
    // classi, +2 della tabella degli oggetti, +4 memoria delle classi a 32 bit, +8 heap degli oggetti,
    // +0xc nodi di visualizzazione - 3). Dopo le tabelle si dispongono heap, nodi e memoria delle classi,
    // si azzerano le tabelle, si carica la classe del file e si crea l'oggetto 0 (record in cs:[0x473]/[0x475]).
    fun loadLevelBody(vm: ScriptVm, file: LoaderFile) {
        readFile(vm, file, ENGINE_SEGMENT, 0xF72, 0x10)
        var ax = vm.global16(0xF72)
        vm.setGlobal16(0x443, ax)
        val dx = vm.global16(0x405)
        vm.setGlobal16(0x439, dx)
        vm.setGlobal16(0x447, dx)
        val table = ((((ax shr 2) + 1) shl 4) + dx) and 0xFFFF
        vm.setGlobal16(0x449, table)
        ax = vm.global16(0xF74)
        vm.setGlobal16(0x451, ax)
        ax = (((ax * 6) and 0xFFFF) + table) and 0xFFFF
        val heap = ((ax shr 4) + 1 + ENGINE_SEGMENT) and 0xFFFF
        vm.setGlobal16(0x44B, 0)
        vm.setGlobal16(0x44D, heap)
        vm.es = heap
        vm.setGlobal16(0x44F, 0)
        val limit = (heap + (vm.global16(0xF7A) shr 4) + 1) and 0xFFFF
        vm.setGlobal16(0x457, 0)
        vm.setGlobal16(0x459, limit)
        val nodes = (vm.global16(0xF7E) + 3) and 0xFFFF
        val classes = (limit + (((nodes * 0x26) and 0xFFFF) shr 4) + 1) and 0xFFFF
        vm.setGlobal16(0x45B, 0)
        vm.setGlobal16(0x45D, classes)
        vm.setGlobal16(0x43B, 0)
        vm.setGlobal16(0x43D, classes)
        vm.setGlobal16(0x43F, 0)
        vm.setGlobal16(0x441, classes)
        val size = (((vm.global16(0xF78) and 0xF) shl 12) + (vm.global16(0xF76) shr 4)) and 0xFFFF
        val top = classes + size
        if (top <= 0xFFFF && top <= vm.global16(0x40B)) {
            vm.setGlobal16(0x40B, top)
            vm.setGlobal16(0x409, 0)
        }
        vm.setGlobal16(0x445, 0)
        vm.setGlobal8(0x4B4, 0)
        vm.setGlobal8(0x512, 0)
        vm.setGlobal16(0x493, 0)
        vm.setGlobal16(0x48D, 0)
        vm.setGlobal8(0x46B, 0)
        vm.setGlobal8(0x46C, 0xFF)
        vm.setGlobal16(0x415, 0xFFFF)
        initObjectTable(vm)
        initDisplayPool(vm)
        val (segment, offset, cx) = loadBody(vm, file, 0x16)
        registerClass(vm, segment, offset, cx)
        vm.setGlobal16(0x385, 0)
        val record = initRecord(vm, segment, offset)
        write16(vm, vm.es, record - 0x16, 0)
        vm.setGlobal16(0x473, record)
        vm.setGlobal16(0x475, vm.es)
        vm.cx = cx
        vm.dx = (offset + 2 + read16(vm, segment, offset + 2)) and 0xFFFF
    }
}

// Le funzioni di DOS che usa il caricatore, sulla cartella del gioco presa come radice dell'unità.
// La cartella è piatta: la radice è l'unica cartella. Il gioco tiene aperto un file alla volta,
// quindi l'handle è sempre 5 (0-4 sono i dispositivi standard).
class Dos(private val root: GameFiles) {
    // Le parti del percorso sotto la radice: all'avvio nessuna.
    var currentDirectory: List<String> = emptyList()
        private set

    // int 21h AH=3Bh: false (carry acceso) se la cartella non c'è.
    fun changeDirectory(name: String): Boolean {
        val parts = resolve(name, wantDirectory = true) ?: return false
        currentDirectory = parts
        return true
    }

    // int 21h AH=3Dh: il file aperto, o null (errore 2, file non trovato).
    fun open(name: String): LoaderFile? {
        val parts = resolve(name, wantDirectory = false) ?: return null
        return LoaderFile(root.read(parts.last())!!)
    }

    private fun isDirectory(parts: List<String>): Boolean = parts.isEmpty()

    private fun resolve(name: String, wantDirectory: Boolean): List<String>? {
        var path = name.replace('/', '\\')
        if (path.length > 1 && path[1] == ':') path = path.substring(2)
        val parts = if (path.startsWith("\\")) mutableListOf() else currentDirectory.toMutableList()
        for (component in path.split('\\')) {
            if (component == "" || component == ".") continue
            if (component == "..") {
                if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                continue
            }
            val names = if (isDirectory(parts)) root.names() else emptyList()
            val match = names.firstOrNull { it.uppercase() == component.uppercase() } ?: return null
            parts.add(match)
        }
        if (wantDirectory != isDirectory(parts)) return null
        return parts
    }

    companion object {
        const val HANDLE = 5
    }
}

// Un file aperto dal caricatore: i suoi byte e la posizione di lettura.
class LoaderFile(private val data: ByteArray) {
    private var position = 0

    // int 21h AH=3Fh: legge fino a count byte a segment:offset; restituisce quanti ne ha letti.
    fun read(vm: ScriptVm, segment: Int, offset: Int, count: Int): Int {
        val end = minOf(data.size, position + count)
        if (position >= end) return 0
        data.copyInto(vm.memory.bytes, segment * 16 + offset, position, end)
        val read = end - position
        position = end
        return read
    }
}

// Il lettore di bit 0x6a53: count bit, il più significativo per primo, da parole big endian del buffer.
// A fine buffer lo ricarica tutto con 0x1f40 byte del file, senza azzerare quello che una lettura corta lascia.
class BitReader(
    private val vm: ScriptVm,
    private val file: LoaderFile,
    private val bufferSegment: Int,
    private val bufferOffset: Int,
) {
    private var current = 0
    private var left = 0
    private var di = (bufferOffset + 8) and 0xFFFF
    private val bufferEnd = vm.global16(0x3B9)

    fun read(bitCount: Int): Int {
        if (bitCount !in 1..16) throw NotPortedYet("bit count $bitCount")
        var count = bitCount
        var ax = 0
        if (left != 0) {
            if (left >= count) {
                left -= count
                return take(count)
            }
            val available = left
            count -= available
            ax = take(available)
            left = 0
        }
        if (signed16(di) >= signed16(bufferEnd)) {
            LifeStatements.readFile(vm, file, bufferSegment, bufferOffset, LifeStatements.READ_BUFFER_SIZE)
            di = bufferOffset
        }
        current = LifeStatements.swapBytes(LifeStatements.read16(vm, bufferSegment, di))
        di = (di + 2) and 0xFFFF
        left = 16 - count
        return ((ax shl count) or take(count)) and 0xFFFF
    }

    private fun take(count: Int): Int {
        val value = current shr (16 - count)
        current = (current shl count) and 0xFFFF
        return value
    }
}

// Una classe caricata: il suo file a segment:offset e la voce della tabella delle classi che segue la sua.
class LoadedClass(val segment: Int, val offset: Int, val after: Int)
