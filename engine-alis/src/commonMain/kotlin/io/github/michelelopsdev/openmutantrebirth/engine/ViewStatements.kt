package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_view.js (MIT).
// Le istruzioni su viste, palette, pagina di sfondo e testo. La grafica nei nodi di visualizzazione sta in
// DisplayNodes.
//
// I record delle viste stanno nelle variabili dell'oggetto 0: la vista v è il record a es:[cs:[0x473] + v]
// (+0 flag, +1 modo, +2 nodo della finestra, +4 vista dopo, +6..+0x25 dati di creazione, +0x26..+0x28 asse
// della profondità, +0x2a..+0x2e spostamento della telecamera in sospeso). La lista delle viste parte da
// cs:[0x493]. I nodi di visualizzazione (0x26 byte) stanno nel segmento cs:[0x461]; la lista libera parte da
// cs:[0x463] ed è collegata dal campo +4.
object ViewStatements {
    const val MAIN_RECORD = 0x473
    const val VIEW_LIST = 0x493
    const val POOL = 0x45F // puntatore far; la parola del segmento è a 0x461
    const val FREE = 0x463
    const val PALETTE = 0x5A9 // 16 parole: R, G<<4|B
    const val BASE_PALETTE = 0x5E9

    fun register(statements: Array<Handler?>) {
        statements[0x46] = ::defineView
        statements[0xBC] = ::basePalette
        statements[0xCF] = ::priority
        statements[0xD7] = ::paletteLock
        statements[0x4E] = ::showView
        statements[0x68] = ::palette
        statements[0xBA] = ::font
        statements[0xBE] = ::paletteRecord
        statements[0x69] = ::paletteEntry
        statements[0x4F] = ::hideView
        statements[0xC0] = { vm -> viewPair(vm, 0xA, addView = true) }
        statements[0xC1] = { vm -> viewPair(vm, 0xE, addView = false) }
        statements[0xC2] = { vm -> viewPair(vm, 0x12, addView = false) }
        statements[0xC3] = { vm -> axis(vm, 0x20, recompute = false) }
        statements[0xC4] = { vm -> axis(vm, 0x23, recompute = true) }
        statements[0xC5] = ::perspective
        statements[0xC6] = ::scaleShift
        statements[0xD1] = ::windowMode
        statements[0xD2] = ::unusedWords
        statements[0xE0] = ::viewFlag5
        statements[0xDF] = ::backgroundLayer
        statements[0xC7] = ::depthShift
        statements[0xD0] = ::snapping
        statements[0xB6] = { vm -> printNumber(vm, 1) }
        statements[0xB7] = { vm -> printString(vm, 1) }
        statements[0xB8] = { vm -> printNumber(vm, 2) }
        statements[0xB9] = { vm -> printString(vm, 2) }
        statements[0xBF] = ::textPosition
    }

    const val LAYER_ON = 0x64B
    const val LAYER_MARKER = 0x64F
    const val LAYER_DEPTH = 0x659

    // n valori di seguito, o null se un codice di fine interrompe.
    private fun evaluateAll(vm: ScriptVm, count: Int): List<Int>? {
        val values = mutableListOf<Int>()
        repeat(count) {
            if (vm.evaluate() == SKIP) return null
            values += vm.dx
        }
        return values
    }

    // L'offset in ES del record della vista corrente dell'oggetto (es:[bp-0x16]).
    private fun viewOffset(vm: ScriptVm): Int = (vm.global16(MAIN_RECORD) + vm.object16(-0x16)) and 0xFFFF

    private fun setBits(vm: ScriptVm, address: Int, bits: Int) = vm.memory.write8(address, vm.memory.read8(address) or bits)

    // Codice 0x4a88: su VGA (cs:[0x423] == 1) la parola index della palette = il colore 0x0RGB scritto big-endian,
    // poi inviata; nessun controllo dell'indice.
    private fun paletteEntry(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP || vm.evaluateKeep() == SKIP) return CONTINUE
        if (vm.global8(0x423) == 1) {
            vm.dx = (vm.dx * 2) and 0xFFFF
            vm.cx = ((vm.cx and 0xFF) shl 8) or (vm.cx shr 8)
            vm.setGlobal16((PALETTE + vm.dx) and 0xFFFF, vm.cx)
            programPalette(vm)
        }
        return CONTINUE
    }

    // 0x4f: nasconde una vista (bit 6).
    private fun hideView(vm: ScriptVm): Boolean {
        setBits(vm, esAddress(vm, vm.fetch16() + vm.global16(MAIN_RECORD)), 0x40)
        return CONTINUE
    }

    // 0xc0 (vista +0xa/+0xc), e 0xc1/0xc2, che dimenticano lo spostamento della vista (errore dell'originale) e
    // scrivono nel record dell'oggetto 0 a +0xe/+0x10 e +0x12/+0x14.
    private fun viewPair(vm: ScriptVm, offset: Int, addView: Boolean): Boolean {
        if (vm.evaluate() == SKIP || vm.evaluateKeep() == SKIP) return CONTINUE
        val view = vm.object16(-0x16)
        if (view == 0) return CONTINUE
        val base = (vm.global16(MAIN_RECORD) + (if (addView) view else 0)) and 0xFFFF
        vm.memory.write16(esAddress(vm, base + offset), vm.dx)
        vm.memory.write16(esAddress(vm, base + offset + 2), vm.cx)
        setBits(vm, esAddress(vm, base), 0x80)
        return CONTINUE
    }

    // 0xc3 (asse u a +0x20) / 0xc4 (asse v a +0x23, poi w = u x v). Il controllo guarda solo il byte basso della
    // vista e viene prima degli operandi, che allora non si leggono.
    private fun axis(vm: ScriptVm, offset: Int, recompute: Boolean): Boolean {
        if (vm.object8(-0x16) == 0) return CONTINUE
        val values = evaluateAll(vm, 3) ?: return CONTINUE
        val record = viewOffset(vm)
        for (k in listOf(2, 1, 0)) vm.memory.write8(esAddress(vm, record + offset + k), values[k])
        vm.dx = values[0]
        if (recompute) vm.dx = crossProduct(vm, record)
        setBits(vm, esAddress(vm, record), 0x80)
        return CONTINUE
    }

    // Codice 0x1f91: vista +0x1d = a, +0x1e = b - 1, +0x1f = c; senza vista il terzo operando non si legge.
    private fun perspective(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP || vm.evaluateKeep() == SKIP) return CONTINUE
        val view = vm.object16(-0x16)
        if (view == 0) return CONTINUE
        val record = (vm.global16(MAIN_RECORD) + view) and 0xFFFF
        vm.memory.write8(esAddress(vm, record + 0x1D), vm.dx)
        vm.cx = (vm.cx and 0xFF00) or ((vm.cx - 1) and 0xFF)
        vm.memory.write8(esAddress(vm, record + 0x1E), vm.cx)
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.memory.write8(esAddress(vm, record + 0x1F), vm.dx)
        setBits(vm, esAddress(vm, record), 0x80)
        return CONTINUE
    }

    // Codice 0x1fbe (errori dell'originale): scrive nel record dell'oggetto 0 +0x1c il valore e al byte +0 CL | 0x80,
    // invece che nella vista.
    private fun scaleShift(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        if (vm.object16(-0x16) == 0) return CONTINUE
        val base = vm.global16(MAIN_RECORD)
        vm.memory.write8(esAddress(vm, base + 0x1C), vm.dx)
        vm.memory.write8(esAddress(vm, base), (vm.cx and 0xFF) or 0x80)
        return CONTINUE
    }

    // Codice 0x4b2f: sei parole cs:[0x4b1f..0x4b29] che nessuno legge, cs:[0x4b2b] = 0; i bit 3 e 4 del modo della
    // vista = primo valore diverso da 0 (della vista si guarda solo il segno).
    private fun windowMode(vm: ScriptVm): Boolean {
        val values = evaluateAll(vm, 6) ?: return CONTINUE
        values.forEachIndexed { k, value -> vm.setGlobal16(0x4B1F + 2 * k, value) }
        vm.setGlobal16(0x4B2B, 0)
        val view = vm.object16(-0x16)
        if (view and 0x8000 != 0) return CONTINUE
        val address = esAddress(vm, view + vm.global16(MAIN_RECORD) + 1)
        vm.memory.write8(address, vm.memory.read8(address) and 0xE7)
        if (vm.global16(0x4B1F) != 0) setBits(vm, address, 0x18)
        return CONTINUE
    }

    // 0xd2: otto parole che nessuno legge.
    private fun unusedWords(vm: ScriptVm): Boolean {
        val values = evaluateAll(vm, 8) ?: return CONTINUE
        values.forEachIndexed { k, value -> vm.setGlobal16(0x4B1F + 2 * k, value) }
        return CONTINUE
    }

    // Codice 0x1fdc: quattro valori che nessuno legge, cs:[0x67d] (byte), [0x67f], [0x681], [0x683]; il bit 5 della
    // vista se il primo non è 0 (senza controllare la vista).
    private fun viewFlag5(vm: ScriptVm): Boolean {
        val values = evaluateAll(vm, 4) ?: return CONTINUE
        vm.setGlobal8(0x67D, values[0])
        for (k in 1 until 4) vm.setGlobal16(0x67D + 2 * k, values[k])
        if (vm.global8(0x67D) != 0) setBits(vm, esAddress(vm, viewOffset(vm)), 0x20)
        return CONTINUE
    }

    // Codice 0x756a: prende size byte (più un paragrafo di intestazione) dalla cima della memoria libera
    // (cs:[0x40b] il primo paragrafo usato, cs:[0x441] il più basso permesso); il segmento del blocco, 0 se non c'è.
    private fun allocateTop(vm: ScriptVm, size: Int): Int {
        val paragraphs = (((size + 0x10) and 0xFFFF) shr 4) + 1
        val segment = (vm.global16(0x40B) - paragraphs) and 0xFFFF
        if (segment < vm.global16(0x441)) return 0
        vm.setGlobal16(0x40B, segment)
        vm.memory.write16(segment * 16, paragraphs)
        return (segment + 1) and 0xFFFF
    }

    // Codice 0x75a6: restituisce il blocco se è il più basso in uso.
    private fun freeTop(vm: ScriptVm, blockSegment: Int) {
        val segment = (blockSegment - 1) and 0xFFFF
        if (segment == vm.global16(0x40B)) vm.setGlobal16(0x40B, segment + vm.memory.read16(segment * 16))
    }

    // Codice 0x2014: la pagina di sfondo. Accendendola il rettangolo diventa lo schermo intero (0, 0, 319, 199, 80
    // byte per riga), si prende un buffer (CGA: 80*200+16 byte dalla cima della memoria, altrimenti serve
    // cs:[0x41f]) e il nodo segnaposto cs:[0x64f] entra nella lista della vista per profondità; i nodi prima di lui
    // diventano cambiati. Spegnendola il buffer si libera e il segnaposto esce dalla lista. Nessun controllo della vista.
    private fun backgroundLayer(vm: ScriptVm): Boolean {
        val old = vm.global8(LAYER_ON)
        for (k in 0 until 6) { // acceso, profondità, x0, y0, x1, y1
            if (vm.evaluate() == SKIP) return CONTINUE
            if (k == 0) vm.setGlobal8(LAYER_ON, vm.dx) else vm.setGlobal16(LAYER_DEPTH + 2 * (k - 1), vm.dx)
        }
        vm.dx = old
        val marker = vm.global16(LAYER_MARKER)
        val record = viewOffset(vm)
        val mode = esAddress(vm, record + 1)
        val on = vm.global8(LAYER_ON)
        if (old == on) return CONTINUE
        val frame = FrameEnd.Frame(vm)
        if (on == 0) {
            if (vm.global8(0x422) == 0) freeTop(vm, vm.global16(0x657))
            vm.setGlobal8(0x64E, 0)
            vm.setGlobal8(0x64D, 0)
            vm.memory.write8(mode, vm.memory.read8(mode) and 0xFB)
            var node = vm.memory.read16(esAddress(vm, record + 2))
            while (node != 0) {
                if (frame.node16(node, 6) == marker) {
                    frame.setNode16(node, 6, frame.node16(marker, 6))
                    break
                }
                node = frame.node16(node, 6)
            }
            return CONTINUE
        }
        val settings = listOf(
            0x663 to ((((vm.memory.read16(esAddress(vm, record + 0x12)) + 1) and 0xFFFF) shr 4) * 4),
            0x65B to 0, 0x65D to 0, 0x65F to 0x13F, 0x661 to 0xC7, 0x663 to 0x50,
        )
        for ((global, value) in settings) vm.setGlobal16(global, value)
        if (vm.global8(0x422) == 0) {
            val size = (vm.global16(0x663) * ((vm.global16(0x661) - vm.global16(0x65D) + 1) and 0xFFFF) + 0x10) and 0xFFFF
            val segment = allocateTop(vm, size)
            if (segment == 0) {
                vm.setGlobal8(LAYER_ON, 0)
                return CONTINUE
            }
            vm.setGlobal16(0x657, segment)
            vm.setGlobal16(0x655, 0)
        } else if (vm.global8(0x41F) == 0) {
            vm.setGlobal8(LAYER_ON, 0)
            return CONTINUE
        }
        frame.setNode16(marker, 2, vm.object16(-0x16))
        frame.setNode16(marker, 0xC, vm.global16(0x65B))
        frame.setNode16(marker, 0xE, vm.global16(0x65D))
        frame.setNode16(marker, 0x10, vm.global16(LAYER_DEPTH))
        frame.setNode8(marker, 0x20, 0x80)
        frame.setNode8(marker, 1, 0x80)
        frame.setNode16(marker, 0x1E, 0xFFFF)
        frame.setNode16(marker, 0x21, 0xFFFF)
        frame.setNode8(marker, 0, 0)
        setBits(vm, mode, 4)
        vm.setGlobal8(0x64C, 0)
        val window = vm.memory.read16(esAddress(vm, record + 2))
        FrameEnd.insert(frame, marker, window)
        var node = frame.node16(window, 6)
        while (node != marker) {
            frame.setNode8(node, 0, 2)
            node = frame.node16(node, 6)
            if (node == 0) break
        }
        return CONTINUE
    }

    // 0xc7: i byte -0x26 e -0x27 dell'oggetto.
    private fun depthShift(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setObject8(-0x26, vm.dx)
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setObject8(-0x27, vm.dx)
        return CONTINUE
    }

    // 0xd0: il passo della griglia (byte -0x2c, da 1 a 4 secondo il bit più alto tra 0x10 e 2) e il byte -0x2d.
    private fun snapping(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        val value = vm.dx
        val shift = listOf(4 to 0x10, 3 to 8, 2 to 4, 1 to 2).firstOrNull { (_, bit) -> value and bit != 0 }?.first ?: 0
        vm.setObject8(-0x2C, shift)
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setObject8(-0x2D, vm.dx)
        return CONTINUE
    }

    // Il numero della grafica del carattere c nel font (cs:[0x41d] primo carattere, cs:[0x41b] quanti,
    // cs:[0x415] prima grafica), o null fuori dal font.
    private fun glyph(vm: ScriptVm, character: Int): Int? {
        val distance = (character - vm.global16(0x41D)) and 0xFFFF
        if (distance and 0x8000 != 0 || distance >= vm.global16(0x41B)) return null
        return (distance + vm.global16(0x415)) and 0xFFFF
    }

    // Codice 0x1a7d: un carattere nel modo di uscita cs:[0x421]: 0 console DOS, 1 solo il cursore
    // cs:[0x40d]/[0x40f], 2 grafiche dei caratteri allo spostamento cs:[0x47f..].
    private fun outputChar(vm: ScriptVm, character: Int) {
        when (vm.global8(0x421)) {
            0 -> vm.consoleOutput += character.toChar()
            1 -> {
                if (character == 0x0A || character == 0x0D) {
                    if (character == 0x0D) vm.setGlobal16(0x40D, vm.global16(0x417) shr 1)
                    vm.setGlobal16(0x40F, vm.global16(0x40F) + vm.global8(0x419))
                    return
                }
                if (character != 0x20) {
                    if (vm.global16(0x415) and 0x8000 != 0) return
                    if (glyph(vm, character) != null) {
                        vm.setGlobal8(DisplayNodes.SOURCE, 1)
                        vm.setGlobal8(DisplayNodes.MIRROR, 0)
                    }
                }
                vm.setGlobal16(0x40D, vm.global16(0x40D) + vm.global8(0x417))
            }
            2 -> {
                if (character == 0x0A) {
                    vm.setGlobal16(DisplayNodes.OFFSET + 4, vm.global16(DisplayNodes.OFFSET + 4) - vm.global8(0x419))
                    return
                }
                if (character == 0x0D) {
                    vm.setGlobal16(DisplayNodes.OFFSET, 0)
                    return
                }
                if (character != 0x20) {
                    if (vm.global16(0x415) and 0x8000 != 0) return
                    val graphic = glyph(vm, character)
                    if (graphic != null) {
                        vm.setGlobal8(DisplayNodes.SOURCE, 1)
                        vm.setGlobal8(DisplayNodes.MIRROR, 0)
                        vm.setGlobal8(DisplayNodes.ADD_GLYPH, 1)
                        val saved = vm.dx
                        vm.dx = graphic
                        DisplayNodes.showGraphic(vm)
                        vm.dx = saved
                    }
                }
                vm.setGlobal16(DisplayNodes.OFFSET, vm.global16(DisplayNodes.OFFSET) + vm.global8(0x417))
            }
        }
    }

    // Codice 0x1be0: scrive la stringa terminata da zero a cs:[at].
    private fun outputString(vm: ScriptVm, start: Int) {
        var at = start
        while (true) {
            val character = vm.global8(at)
            at = (at + 1) and 0xFFFF
            if (character == 0) return
            outputChar(vm, character)
        }
    }

    // 0xb6 / 0xb8: scrive un numero nel modo 1 o 2.
    private fun printNumber(vm: ScriptVm, mode: Int): Boolean {
        vm.setGlobal8(0x421, mode)
        if (vm.evaluate() == SKIP) return CONTINUE
        val buffer = vm.global16(0x4D3)
        FlowStatements.formatNumber(vm, vm.dx, buffer)
        outputString(vm, buffer)
        return CONTINUE
    }

    // 0xb7 / 0xb9: scrive una stringa nel modo 1 o 2.
    private fun printString(vm: ScriptVm, mode: Int): Boolean {
        vm.setGlobal8(0x421, mode)
        vm.bx = ScriptVm.VALUE_STACK
        FlowStatements.swapBuffers(vm, 0x4D3, 0x4D5)
        if (vm.evalItem() == SKIP) return CONTINUE
        outputString(vm, vm.global16(0x4D3))
        return CONTINUE
    }

    // 0xbf: lo spostamento del testo cs:[0x47f..0x483] e lo slot cs:[0x48b].
    private fun textPosition(vm: ScriptVm): Boolean {
        val values = evaluateAll(vm, 4) ?: return CONTINUE
        for (k in 0 until 3) vm.setGlobal16(DisplayNodes.OFFSET + 2 * k, values[k])
        vm.setGlobal8(DisplayNodes.SLOT, values[3])
        return CONTINUE
    }

    private fun esAddress(vm: ScriptVm, offset: Int): Int = vm.es * 16 + (offset and 0xFFFF)

    private fun nodeAddress(vm: ScriptVm, node: Int, offset: Int): Int =
        vm.global16(POOL + 2) * 16 + ((node + offset) and 0xFFFF)

    // Codice 0x1d59: il record della vista, il suo nodo della finestra (dalla lista libera), la voce nella lista
    // delle viste e l'asse della profondità.
    fun defineView(vm: ScriptVm): Boolean {
        val view = vm.fetch16()
        val record = (view + vm.global16(MAIN_RECORD)) and 0xFFFF
        fun at(offset: Int): Int = esAddress(vm, record + offset)

        vm.memory.write8(at(0), vm.memory.read8(at(0)) or 0x40)
        vm.memory.write8(at(1), vm.fetch8())
        for (index in 0 until 32) vm.memory.write8(at(6 + index), vm.fetch8())
        vm.cx = 0
        val node = (vm.global16(POOL) + vm.global16(FREE)) and 0xFFFF
        if (node == 0) throw FatalError(0xA)
        vm.setGlobal16(FREE, vm.memory.read16(nodeAddress(vm, node, 4)))
        vm.memory.write16(at(2), node)
        vm.memory.write16(nodeAddress(vm, node, 6), 0)
        vm.memory.write16(at(4), 0)
        vm.memory.write8(nodeAddress(vm, node, 1), vm.memory.read8(at(1)))
        val x = vm.memory.read16(at(0xE))
        val y = vm.memory.read16(at(0x10))
        vm.memory.write16(nodeAddress(vm, node, 0xC), x and 0xFFF0)
        vm.memory.write16(nodeAddress(vm, node, 0xE), y)
        vm.memory.write16(nodeAddress(vm, node, 0x10), 0x7FFF)
        vm.memory.write16(nodeAddress(vm, node, 0x16), ((x + vm.memory.read16(at(0x12))) and 0xFFFF) or 0xF)
        vm.memory.write16(nodeAddress(vm, node, 0x18), (y + vm.memory.read16(at(0x14))) and 0xFFFF)
        for (offset in listOf(0x2A, 0x2C, 0x2E)) vm.memory.write16(at(offset), 0)
        appendView(vm, view)
        vm.dx = crossProduct(vm, record)
        return CONTINUE
    }

    // Mette la vista in fondo alla lista delle viste.
    fun appendView(vm: ScriptVm, view: Int) {
        val main = vm.global16(MAIN_RECORD)
        vm.memory.write16(esAddress(vm, view + main + 4), 0)
        var previous = vm.global16(VIEW_LIST)
        if (previous == 0) {
            vm.setGlobal16(VIEW_LIST, view)
            return
        }
        while (true) {
            val next = vm.memory.read16(esAddress(vm, previous + main + 4))
            if (next == 0) break
            previous = next
        }
        vm.memory.write16(esAddress(vm, previous + main + 4), view)
    }

    // Toglie la vista dalla lista delle viste, se c'è.
    fun unlinkView(vm: ScriptVm, view: Int) {
        val main = vm.global16(MAIN_RECORD)
        var previous = vm.global16(VIEW_LIST)
        if (previous == 0) return
        if (previous == view) {
            vm.setGlobal16(VIEW_LIST, vm.memory.read16(esAddress(vm, view + main + 4)))
            return
        }
        while (true) {
            val next = vm.memory.read16(esAddress(vm, previous + main + 4))
            if (next == view) {
                vm.memory.write16(esAddress(vm, previous + main + 4), vm.memory.read16(esAddress(vm, view + main + 4)))
                return
            }
            if (next == 0) return
            previous = next
        }
    }

    // Codice 0x21aa: la vista non è più nascosta (bit 6), è cambiata (bit 7) e va in fondo alla lista.
    fun showView(vm: ScriptVm): Boolean {
        val view = vm.fetch16()
        val address = esAddress(vm, view + vm.global16(MAIN_RECORD))
        vm.memory.write8(address, (vm.memory.read8(address) and 0xBF) or 0x80)
        unlinkView(vm, view)
        appendView(vm, view)
        return CONTINUE
    }

    // L'asse della profondità: il prodotto vettoriale dei due assi della vista (byte con segno a +0x20..+0x25)
    // nelle parole +0x26, +0x27, +0x28. Le parole si sovrappongono, come nell'originale.
    fun crossProduct(vm: ScriptVm, record: Int): Int {
        fun axis(offset: Int): Int = signed8(vm.memory.read8(esAddress(vm, record + offset)))
        var dx = 0
        val terms = listOf(
            0x26 to listOf(0x21, 0x25, 0x24, 0x22),
            0x27 to listOf(0x22, 0x23, 0x25, 0x20),
            0x28 to listOf(0x20, 0x24, 0x23, 0x21),
        )
        for ((destination, factors) in terms) {
            val (a1, b1, a2, b2) = factors
            dx = (axis(a1) * axis(b1) - axis(a2) * axis(b2)) and 0xFFFF
            vm.memory.write16(esAddress(vm, record + destination), dx)
        }
        return dx
    }

    // La palette cs:0x5a9 inviata alla scheda video (0x4a6a): qui si tiene la copia che si vedrà sullo schermo.
    fun programPalette(vm: ScriptVm) {
        val start = MemoryLayout.ENGINE_BASE + PALETTE
        vm.palette = vm.memory.bytes.copyOfRange(start, start + 32)
    }

    // Codice 0x4a28: su VGA (cs:[0x423]) e se non è bloccata da cs:[0x471], copia le 16 parole da linear + 2 nella
    // palette cs:0x5a9 e la invia; poi toglie il blocco.
    fun loadPaletteRecord(vm: ScriptVm, linear: Int) {
        if (vm.global8(0x423) != 0 && vm.global8(0x471) == 0) {
            for (index in 0 until 32) vm.setGlobal8(PALETTE + index, vm.memory.read8(linear + 2 + index))
            programPalette(vm)
        }
        vm.setGlobal8(0x471, 0)
    }

    // Codice 0x49eb: la palette da una grafica della classe dell'oggetto. Un valore negativo su CGA sceglie una
    // palette CGA con il BIOS, che qui non serve: la palette della CGA è fissa.
    fun palette(vm: ScriptVm): Boolean {
        vm.setGlobal8(DisplayNodes.SOURCE, 0)
        if (vm.evaluate() == SKIP) return CONTINUE
        if (vm.dx and 0x8000 != 0) {
            vm.setGlobal8(0x471, 0)
            return CONTINUE
        }
        paletteFromRecord(vm)
        return CONTINUE
    }

    // 0xbe: come 0x68, con un secondo valore che resta sulla pila.
    fun paletteRecord(vm: ScriptVm): Boolean {
        vm.setGlobal8(DisplayNodes.SOURCE, 0)
        if (vm.evaluate() == SKIP || vm.evaluateKeep() == SKIP) return CONTINUE
        paletteFromRecord(vm)
        return CONTINUE
    }

    // La parte finale di 0x68 e 0xbe: con cs:[0x422] acceso carica la grafica DX se è un record di palette
    // (tipo 0xfe); in ogni caso toglie il blocco cs:[0x471].
    private fun paletteFromRecord(vm: ScriptVm) {
        if (vm.global8(0x422) != 0) {
            val entry = DisplayNodes.graphicEntry(vm, vm.dx)
            val record = EgaRender.follow(vm.memory, entry.segment, entry.offset) // codice 0x2940
            vm.cx = ((entry.offset + vm.memory.read16(EgaRender.linear(entry))) and 0xFFFF) shr 4
            val address = EgaRender.linear(record)
            if (vm.memory.read8(address) == 0xFE) loadPaletteRecord(vm, address)
        }
        vm.setGlobal8(0x471, 0)
    }

    // 0xba: il carattere del testo, cinque valori in cs:[0x41d], [0x415], [0x417] (byte), [0x419] (byte), [0x41b].
    fun font(vm: ScriptVm): Boolean {
        val values = mutableListOf<Int>()
        repeat(5) {
            if (vm.evaluate() == SKIP) return CONTINUE
            values += vm.dx
        }
        vm.setGlobal16(0x41D, values[0])
        vm.setGlobal16(0x415, values[1])
        vm.setGlobal8(0x417, values[2])
        vm.setGlobal8(0x419, values[3])
        vm.setGlobal16(0x41B, values[4])
        return CONTINUE
    }

    // Codice 0x4adb: se non è bloccata, rimette la palette di base cs:0x5e9 (solo VGA).
    fun basePalette(vm: ScriptVm): Boolean {
        if (vm.evaluateKeep() == SKIP) return CONTINUE
        if (vm.global8(0x423) != 0 && vm.global8(0x471) == 0) {
            for (index in 0 until 32) vm.setGlobal8(PALETTE + index, vm.global8(BASE_PALETTE + index))
            programPalette(vm)
        }
        vm.setGlobal8(0x471, 0)
        return CONTINUE
    }

    fun priority(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setObject8(-0x2B, vm.dx)
        return CONTINUE
    }

    fun paletteLock(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(0x471, vm.dx)
        vm.setGlobal8(0x472, 1)
        return CONTINUE
    }
}
