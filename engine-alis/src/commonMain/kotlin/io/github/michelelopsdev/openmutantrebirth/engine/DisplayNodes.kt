package io.github.michelelopsdev.openmutantrebirth.engine

import io.github.michelelopsdev.openmutantrebirth.engine.ViewStatements.FREE
import io.github.michelelopsdev.openmutantrebirth.engine.ViewStatements.MAIN_RECORD
import io.github.michelelopsdev.openmutantrebirth.engine.ViewStatements.POOL

// Portato da metal-mutant-web, engine/ops_view.js, parti "show graphics" e "remove nodes" (MIT).
// La grafica mostrata nei nodi di visualizzazione (0x48, 0x49, 0xa6-0xab) e la loro rimozione (0x4a, 0x4b, 0x50,
// 0xdb-0xdd). Sono le istruzioni che dicono alla fine del frame cosa disegnare.
//
// Un oggetto ha la sua lista di nodi (testa es:[bp-0x18], collegamento +4), ordinata per vista e poi per posto,
// decrescenti. Un nodo: +0 stato (0xff nuovo, 2 cambiato, 0 disegnato, 1 da cancellare), +1 posto, +2 vista,
// +6 il nodo dopo nella lista della vista, +0x12/+0x14 voce della grafica, +0x16/+0x18/+0x1a posizione,
// +0x1c/+0x1d spostamento e scarto della profondità, +0x1e gruppo, +0x20 priorità, +0x23 specchio,
// +0x24/+0x25 aggancio orizzontale.
object DisplayNodes {
    const val IMMEDIATE = 0x470 // i nodi si tolgono subito (0xdb-0xdd)
    const val SNAPSHOT = 0x477 // la posizione +0/+2/+4 dell'oggetto prima del suo script
    const val OFFSET = 0x47F // spostamento x, y, z
    const val SLOT = 0x48B
    const val MIRROR = 0x48F // byte; letto e scritto come parola comprende anche 0x490
    const val IN_GROUP = 0x490
    const val ADD_GLYPH = 0x491
    const val SOURCE = 0x492 // 0 la classe dell'oggetto, 1 quella dell'oggetto 0

    fun register(statements: Array<Handler?>) {
        statements[0x48] = draw(source = 0, invert = false, withOffset = false)
        statements[0x49] = draw(source = 0, invert = false, withOffset = true)
        statements[0xA6] = draw(source = 0, invert = true, withOffset = false)
        statements[0xA7] = draw(source = 0, invert = true, withOffset = true)
        statements[0xA8] = draw(source = 1, invert = false, withOffset = false)
        statements[0xA9] = draw(source = 1, invert = false, withOffset = true)
        statements[0xAA] = draw(source = 1, invert = false, withOffset = false) // bug dell'originale: fa XOR di BX, non di AL
        statements[0xAB] = draw(source = 1, invert = true, withOffset = true)
        statements[0x4A] = ::removeViewNodes
        statements[0x4B] = ::removeSlotNodes
        statements[0x50] = ::removeAllNodes
        statements[0xDB] = immediately(::removeViewNodes)
        statements[0xDC] = immediately(::removeAllNodes)
        statements[0xDD] = immediately(::removeSlotNodes)
    }

    // ------------------------------------------------------------------ accesso a nodi e record

    private fun esAddress(vm: ScriptVm, offset: Int): Int = vm.es * 16 + (offset and 0xFFFF)

    // Il record della vista dell'oggetto (es:[bp-0x16]), come offset nel segmento ES.
    private fun viewOffset(vm: ScriptVm): Int = (vm.global16(MAIN_RECORD) + vm.object16(-0x16)) and 0xFFFF

    private fun nodeAddress(vm: ScriptVm, node: Int, offset: Int): Int =
        vm.global16(POOL + 2) * 16 + ((node + offset) and 0xFFFF)

    fun node8(vm: ScriptVm, node: Int, offset: Int): Int = vm.memory.read8(nodeAddress(vm, node, offset))

    fun node16(vm: ScriptVm, node: Int, offset: Int): Int = vm.memory.read16(nodeAddress(vm, node, offset))

    fun setNode8(vm: ScriptVm, node: Int, offset: Int, value: Int) = vm.memory.write8(nodeAddress(vm, node, offset), value)

    fun setNode16(vm: ScriptVm, node: Int, offset: Int, value: Int) = vm.memory.write16(nodeAddress(vm, node, offset), value)

    // ------------------------------------------------------------------ istruzioni

    // 0x48 / 0x49 e simili: cs:[0x492] = la classe da cui prendere la grafica, specchio = es:[bp-3] (invertito per
    // 0xa6, 0xa7, 0xab), spostamento (zero o tre operandi), grafica, posto (zero o un operando), poi 0x2360.
    private fun draw(source: Int, invert: Boolean, withOffset: Boolean): Handler = { vm ->
        vm.setGlobal8(SOURCE, source)
        vm.setGlobal8(MIRROR, vm.object8(-3) xor (if (invert) 1 else 0))
        if (withOffset) drawWithOffset(vm) else drawAtPosition(vm)
        CONTINUE
    }

    private fun drawWithOffset(vm: ScriptVm) {
        for (k in 0 until 3) {
            if (vm.evaluate() == SKIP) return
            vm.setGlobal16(OFFSET + 2 * k, vm.dx)
        }
        if (vm.evaluate() == SKIP || vm.evaluateKeep() == SKIP) return
        vm.setGlobal16(SLOT, vm.cx)
        showGraphic(vm)
    }

    private fun drawAtPosition(vm: ScriptVm) {
        if (vm.evaluate() == SKIP) return
        for (k in 0 until 3) vm.setGlobal16(OFFSET + 2 * k, 0)
        vm.setGlobal16(SLOT, 0)
        showGraphic(vm)
    }

    // Codice 0x29f9: toglie i nodi dell'oggetto nella sua vista; cs:[0x470] = 0.
    fun removeViewNodes(vm: ScriptVm): Boolean {
        val search = findView(vm)
        search.view?.let { vm.cx = it }
        if (search.found) {
            var node = search.node
            while (true) {
                node = removeNode(vm, search.previous, node)
                if (node == 0 || node16(vm, node, 2) != vm.object16(-0x16)) break
            }
        }
        vm.setGlobal8(IMMEDIATE, 0)
        return CONTINUE
    }

    // Codice 0x29cf: toglie i nodi dell'oggetto con il posto dato (un'espressione) nella sua vista; cs:[0x470] = 0.
    fun removeSlotNodes(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(SLOT, vm.dx)
        while (true) {
            val search = findSlot(vm)
            search.view?.let { vm.cx = it }
            if (!search.found) break
            removeNode(vm, search.previous, search.node)
        }
        vm.setGlobal8(IMMEDIATE, 0)
        return CONTINUE
    }

    // Codice 0x2a26: toglie tutti i nodi dell'oggetto; cs:[0x470] = 0.
    fun removeAllNodes(vm: ScriptVm): Boolean {
        var node = vm.object16(-0x18)
        while (node != 0) node = removeNode(vm, 0, node)
        vm.setGlobal8(IMMEDIATE, 0)
        return CONTINUE
    }

    private fun immediately(body: Handler): Handler = { vm ->
        vm.setGlobal8(IMMEDIATE, 1)
        body(vm)
    }

    // ------------------------------------------------------------------ ricerca nella lista dell'oggetto

    // Il risultato di una ricerca: trovato o no, il nodo prima (0 = la testa), il nodo trovato o quello prima del
    // quale inserire, e la vista lasciata in CX (null se la lista è vuota).
    class Search(val found: Boolean, val previous: Int, val node: Int, val view: Int?)

    // Codice 0x2502: il nodo ha la vista dell'oggetto e il posto cs:[0x48b].
    private fun keyMatches(vm: ScriptVm, node: Int): Boolean =
        node16(vm, node, 2) == vm.object16(-0x16) && node8(vm, node, 1) == vm.global8(SLOT)

    // Codice 0x251a: il primo nodo dell'oggetto con vista es:[bp-0x16] e posto cs:[0x48b].
    fun findSlot(vm: ScriptVm): Search {
        var previous = 0
        var node = vm.object16(-0x18)
        if (node == 0) return Search(false, 0, 0, null)
        val view = vm.object16(-0x16)
        val slot = vm.global8(SLOT)
        while (true) {
            val nodeView = node16(vm, node, 2)
            val nodeSlot = node8(vm, node, 1)
            val goOn = signed16(view) < signed16(nodeView) || (view == nodeView && signed8(slot) < signed8(nodeSlot))
            if (!goOn) return Search(view == nodeView && slot == nodeSlot, previous, node, view)
            previous = node
            node = node16(vm, node, 4)
            if (node == 0) return Search(false, previous, node, view)
        }
    }

    // Codice 0x24f9: il nodo dopo, e se ha la stessa chiave.
    private fun nextSame(vm: ScriptVm, node: Int): Search {
        val next = node16(vm, node, 4)
        if (next == 0) return Search(false, node, next, null)
        return Search(keyMatches(vm, next), node, next, null)
    }

    // Codice 0x254b: il primo nodo dell'oggetto nella sua vista.
    fun findView(vm: ScriptVm): Search {
        var previous = 0
        var node = vm.object16(-0x18)
        if (node == 0) return Search(false, 0, 0, null)
        val view = vm.object16(-0x16)
        while (signed16(view) < signed16(node16(vm, node, 2))) {
            previous = node
            node = node16(vm, node, 4)
            if (node == 0) return Search(false, previous, node, view)
        }
        return Search(view == node16(vm, node, 2), previous, node, view)
    }

    // ------------------------------------------------------------------ nodi

    // Codice 0x2571: prende un nodo dalla lista libera, lo collega nella lista dell'oggetto tra previous e before,
    // con la chiave (es:[bp-0x16], cs:[0x48b]) e lo stato 0xff, e lo mette primo nella lista della vista (dopo il
    // nodo della finestra es:[vista+2]). Senza nodi liberi è l'errore 10.
    fun allocateNode(vm: ScriptVm, previous: Int, before: Int): Int {
        val node = vm.global16(FREE)
        if (node == 0) throw FatalError(0xA)
        vm.setGlobal16(FREE, node16(vm, node, 4))
        if (previous == 0) vm.setObject16(-0x18, node) else setNode16(vm, previous, 4, node)
        setNode16(vm, node, 4, before)
        setNode16(vm, node, 2, vm.object16(-0x16))
        setNode8(vm, node, 1, vm.global8(SLOT))
        setNode8(vm, node, 0, 0xFF)
        val window = vm.memory.read16(esAddress(vm, viewOffset(vm) + 2))
        setNode16(vm, node, 6, node16(vm, window, 6))
        setNode16(vm, window, 6, node)
        return node
    }

    // Codice 0x2a9d: toglie il nodo dalla lista della sua vista (testa = il nodo della finestra a vista+2).
    private fun unlinkFromView(vm: ScriptVm, node: Int) {
        val head = esAddress(vm, vm.global16(MAIN_RECORD) + node16(vm, node, 2) + 2)
        if (node == vm.memory.read16(head)) {
            vm.memory.write16(head, node16(vm, node, 6))
            return
        }
        var previous = vm.memory.read16(head)
        while (node16(vm, previous, 6) != node) previous = node16(vm, previous, 6)
        setNode16(vm, previous, 6, node16(vm, node, 6))
    }

    // Codice 0x2a45: toglie il nodo (dopo previous, 0 = la testa) dalla lista dell'oggetto. Un nodo già disegnato
    // (stato >= 0), se cs:[0x470] è 0, passa allo stato 1 e lo cancella la fine del frame; altrimenti torna subito
    // alla lista libera e lascia la lista della vista. Restituisce il nodo che segue previous dopo la rimozione.
    fun removeNode(vm: ScriptVm, previous: Int, node: Int): Int {
        if (vm.global8(IMMEDIATE) == 0 && node8(vm, node, 0) and 0x80 == 0) {
            setNode8(vm, node, 0, 1)
            unlinkFromObject(vm, previous, node)
        } else {
            unlinkFromObject(vm, previous, node)
            setNode16(vm, node, 4, vm.global16(FREE))
            vm.setGlobal16(FREE, node)
            unlinkFromView(vm, node)
        }
        return if (previous == 0) vm.object16(-0x18) else node16(vm, previous, 4)
    }

    private fun unlinkFromObject(vm: ScriptVm, previous: Int, node: Int) {
        if (previous == 0) vm.setObject16(-0x18, node16(vm, node, 4)) else setNode16(vm, previous, 4, node16(vm, node, 4))
    }

    // ------------------------------------------------------------------ grafica

    // L'elenco delle grafiche della classe da cui si prendono (l'oggetto, o l'oggetto 0 se cs:[0x492] è acceso):
    // segmento della classe e offset dell'elenco.
    private fun directory(vm: ScriptVm): FarPointer {
        val owner = if (vm.global8(SOURCE) != 0) vm.global16(MAIN_RECORD) else vm.bp
        val address = esAddress(vm, owner - 0x14)
        val offset = vm.memory.read16(address)
        val segment = vm.memory.read16(address + 2)
        val base = segment * 16
        var bx = (offset + vm.memory.read16(base + ((offset + 0xE) and 0xFFFF))) and 0xFFFF
        bx = (bx + vm.memory.read16(base + bx)) and 0xFFFF
        return FarPointer(segment, bx)
    }

    // Codice 0x2995: la voce della grafica number nell'elenco.
    fun graphicEntry(vm: ScriptVm, number: Int): FarPointer {
        val directory = directory(vm)
        return FarPointer(directory.segment, (directory.offset + 4 * number) and 0xFFFF)
    }

    // Codice 0x2360: mostra la grafica DX nel nodo dell'oggetto con chiave (vista es:[bp-0x16], posto cs:[0x48b]),
    // alla posizione cs:[0x477..] più lo spostamento cs:[0x47f..], specchiata se cs:[0x48f] è acceso.
    fun showGraphic(vm: ScriptVm) {
        vm.setGlobal8(IN_GROUP, 0)
        show(vm)
    }

    // Codice 0x2366, la parte ricorsiva di 0x2360. Un'immagine sola (tipo < 0x80) va in un nodo; un gruppo (tipo
    // >= 0x80) ha count elementi da 8 byte dopo 2 byte di intestazione: la grafica (il bit 15 cambia lo specchio)
    // e dx (negato se specchiato), dy, dz da aggiungere allo spostamento. Il record di palette (tipo 0xfe) fa andare
    // in crash l'originale.
    private fun show(vm: ScriptVm) {
        val entry = graphicEntry(vm, vm.dx)
        val record = EgaRender.follow(vm.memory, entry.segment, entry.offset) // codice 0x2940
        val segment = record.segment
        val address = EgaRender.linear(record)
        val kind = vm.memory.read8(address)
        if (kind and 0x80 != 0) {
            if (kind == 0xFE) {
                ViewStatements.loadPaletteRecord(vm, esAddress(vm, record.offset))
                throw OriginalCrash("palette record shown through 0x2360: the original returns to address SI")
            }
            val count = vm.memory.read8(address + 1)
            var element = (record.offset + 2) and 0xFFFF
            repeat(count) {
                val savedMirror = vm.global16(MIRROR)
                val savedOffsets = IntArray(3) { vm.global16(OFFSET + 2 * it) }
                vm.setGlobal8(IN_GROUP, 1)
                fun word(k: Int) = vm.memory.read16(segment * 16 + ((element + k) and 0xFFFF))
                var child = word(0)
                var dx = word(2)
                val dy = word(4)
                val dz = word(6)
                element = (element + 8) and 0xFFFF
                if (vm.global8(MIRROR) != 0) dx = (-dx) and 0xFFFF
                vm.setGlobal16(OFFSET, vm.global16(OFFSET) + dx)
                vm.setGlobal16(OFFSET + 2, vm.global16(OFFSET + 2) + dy)
                vm.setGlobal16(OFFSET + 4, vm.global16(OFFSET + 4) + dz)
                if (child and 0x8000 != 0) {
                    child = child and 0x7FFF
                    vm.setGlobal8(MIRROR, vm.global8(MIRROR) xor 1)
                }
                vm.dx = child
                show(vm)
                // Come l'originale, che rimette i valori dalla pila: prima lo spostamento z, per ultima la parola
                // dello specchio, che comprende cs:[0x490].
                for (k in 2 downTo 0) vm.setGlobal16(OFFSET + 2 * k, savedOffsets[k])
                vm.setGlobal16(MIRROR, savedMirror)
            }
        } else {
            place(vm)
        }
        if (vm.global8(IN_GROUP) == 0) removeUnused(vm)
        vm.setGlobal8(ADD_GLYPH, 0)
    }

    // Codice 0x2402-0x24c5: sceglie il nodo per un'immagine sola e lo riempie. Fuori da un gruppo usa il primo
    // nodo del posto (stato 2) o ne prende uno nuovo (stato 0xff); in un gruppo, o per i caratteri (cs:[0x491]),
    // usa il nodo dopo ancora nello stato 0.
    private fun place(vm: ScriptVm) {
        var search = findSlot(vm)
        var node: Int
        if (vm.global8(ADD_GLYPH) != 0 || vm.global8(IN_GROUP) != 0) {
            while (true) {
                if (!search.found) {
                    node = allocateNode(vm, search.previous, search.node)
                    break
                }
                if (node8(vm, search.node, 0) == 0) {
                    node = search.node
                    setNode8(vm, node, 0, 2)
                    break
                }
                search = nextSame(vm, search.node)
            }
        } else {
            node = if (search.found) search.node else allocateNode(vm, search.previous, search.node)
            if (node8(vm, node, 0) and 0x80 == 0) setNode8(vm, node, 0, 2)
        }
        val entry = graphicEntry(vm, vm.dx)
        setNode16(vm, node, 0x12, entry.offset)
        setNode16(vm, node, 0x14, entry.segment)
        setNode8(vm, node, 0x23, vm.global8(MIRROR))
        setNode16(vm, node, 0x1E, vm.object16(-0x2A))
        setNode8(vm, node, 0x20, vm.object8(-0x2B))
        setNode8(vm, node, 0x24, vm.object8(-0x2C))
        setNode8(vm, node, 0x25, vm.object8(-0x2D))
        setNode8(vm, node, 0x1C, vm.object8(-0x25))
        if (vm.object8(-0x25) and 0x80 == 0) {
            setNode8(vm, node, 0x1D, vm.object8(-0x27))
            setNode8(vm, node, 0x1C, vm.object8(-0x26))
            if (vm.object8(-0x26) and 0x80 != 0) {
                setNode8(vm, node, 0x1D, 0)
                setNode8(vm, node, 0x1C, vm.memory.read8(esAddress(vm, viewOffset(vm) + 0x1F)))
            }
        }
        for (k in 0 until 3) {
            setNode16(vm, node, 0x16 + 2 * k, vm.global16(SNAPSHOT + 2 * k) + vm.global16(OFFSET + 2 * k))
        }
    }

    // Codice 0x24cf-0x24eb: toglie i nodi del posto rimasti nello stato 0 (non riusati).
    private fun removeUnused(vm: ScriptVm) {
        var search = findSlot(vm)
        if (!search.found) return
        while (true) {
            if (node8(vm, search.node, 0) != 0) {
                search = nextSame(vm, search.node)
                if (!search.found) return
                continue
            }
            val next = removeNode(vm, search.previous, search.node)
            if (next == 0 || !keyMatches(vm, next)) return
            search = Search(true, search.previous, next, null)
        }
    }
}
