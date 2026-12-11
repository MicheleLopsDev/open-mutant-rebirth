package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/frame_end.js (MIT).
// La fine del frame del motore (codice 0x2d12): quello che succede dopo che tutti gli oggetti hanno avuto il
// loro turno. La routine
//   1. aspetta che il timer abbia contato cs:[0x512] tick in cs:[0x513], poi azzera il conto (qui il ritmo
//      dei frame lo dà il chiamante);
//   2. punta il disegno sulla pagina di lavoro;
//   3. percorre l'elenco delle viste (cs:[0x493], collegamento V+4) e aggiorna i nodi di visualizzazione di
//      ognuna: applica gli spostamenti della telecamera, proietta i nodi nuovi, cambiati e rimossi, li riordina
//      per profondità e ridisegna i rettangoli che coprivano e coprono, copiandoli sulla pagina mostrata;
//   4. tratta il nodo del puntatore cs:[0x469] se cs:[0x46b] è acceso (il gioco non lo accende mai).
//
// I nomi dei parametri seguono i registri dell'originale: head è CX (il nodo della finestra della vista, primo
// del suo elenco), prev è BX (il nodo prima di quello in lavorazione).
object FrameEnd {
    // 0x2d12. Sul percorso EGA/VGA (cs:[0x422] != 0) i pixel vanno in vm.video, creato alla prima chiamata;
    // sul percorso CGA le pagine sono memoria normale.
    fun run(vm: ScriptVm) {
        if (vm.video == null && vm.global8(0x422) != 0) vm.video = EgaVideo()
        val frame = Frame(vm)
        frame.setGlobal8(0x513, 0)
        targetScreen(frame)
        var handle = frame.global16(0x493)
        while (handle != 0) {
            val view = frame.view(handle)
            frame.setGlobal16(0x3B1, view)
            frame.setGlobal16(0x3B3, vm.es)
            val head = frame.view16(view, 2)
            frame.setGlobal16(0x397, head)
            viewUpdate(frame, view, head)
            handle = frame.view16(view, 4)
        }
        frame.setGlobal8(0x4C6, 0)
        if (frame.global8(0x4B4) == 0 && frame.global8(0x46B) != 0) pointerNode(frame)
    }

    // Le strutture su cui lavora la fine del frame: le variabili del motore cs:[...], i nodi di visualizzazione
    // (segmento cs:[0x461]) e i record delle viste (nel record di MAIN, segmento ES).
    class Frame(val vm: ScriptVm) {
        val memory = vm.memory
        val video = vm.video
        private val nodeSegment = vm.global16(0x461) * 16
        private val viewSegment = vm.es * 16

        // SI dell'originale: lo lascia lo scheduler (cs:[0x449]); il ridisegno lo confronta con i nodi.
        val si = vm.global16(0x449)

        fun global8(offset: Int) = vm.global8(offset)
        fun global16(offset: Int) = vm.global16(offset)
        fun setGlobal8(offset: Int, value: Int) = vm.setGlobal8(offset, value)
        fun setGlobal16(offset: Int, value: Int) = vm.setGlobal16(offset, value)

        fun node8(node: Int, offset: Int) = memory.read8(nodeSegment + unsigned16(node + offset))
        fun node16(node: Int, offset: Int) = memory.read16(nodeSegment + unsigned16(node + offset))
        fun setNode8(node: Int, offset: Int, value: Int) = memory.write8(nodeSegment + unsigned16(node + offset), value)
        fun setNode16(node: Int, offset: Int, value: Int) = memory.write16(nodeSegment + unsigned16(node + offset), value)

        fun view8(view: Int, offset: Int) = memory.read8(viewSegment + unsigned16(view + offset))
        fun view16(view: Int, offset: Int) = memory.read16(viewSegment + unsigned16(view + offset))
        fun setView8(view: Int, offset: Int, value: Int) = memory.write8(viewSegment + unsigned16(view + offset), value)
        fun setView16(view: Int, offset: Int, value: Int) = memory.write16(viewSegment + unsigned16(view + offset), value)

        fun view(handle: Int) = unsigned16(global16(0x473) + handle)

        // I cicli di disegno saltano un nodo nuovo (stato negativo, non ancora proiettato), specchiato con il byte
        // +0x22 negativo o dietro la telecamera (profondità +0x10 negativa).
        fun hiddenOrNew(node: Int) =
            node8(node, 0) and 0x80 != 0 || node8(node, 0x22) and 0x80 != 0 || node16(node, 0x10) and 0x8000 != 0
    }

    // Disegno sulla pagina di lavoro: cs:[0x665]/[0x667] = cs:[0x3fd]/[0x3ff], cs:[0x669..0x671] =
    // cs:[0x673..0x67b] (rettangolo 0,0,319,199 e passo delle righe).
    fun targetScreen(frame: Frame) {
        frame.setGlobal16(0x665, frame.global16(0x3FD))
        frame.setGlobal16(0x667, frame.global16(0x3FF))
        for (k in 0 until 5) frame.setGlobal16(0x669 + 2 * k, frame.global16(0x673 + 2 * k))
    }

    // Disegno sulla pagina di sfondo (cs:[0x655]/[0x657], rettangolo cs:[0x65b..0x661], passo cs:[0x663]).
    fun targetLayer(frame: Frame) {
        frame.setGlobal16(0x665, frame.global16(0x655))
        frame.setGlobal16(0x667, frame.global16(0x657))
        for (k in 0 until 5) frame.setGlobal16(0x669 + 2 * k, frame.global16(0x65B + 2 * k))
    }

    // ------------------------------------------------------------------ una vista

    // 0x2c36: somma lo spostamento in attesa V+0x2a/0x2c/0x2e alla telecamera V+0x16/0x18/0x1a, lo azzera, segna
    // come cambiato (0 -> 2) ogni nodo disegnato della vista e spegne il bit 7 del flag della vista.
    private fun cameraMove(frame: Frame, view: Int) {
        for (k in listOf(0x16, 0x18, 0x1A)) frame.setView16(view, k, frame.view16(view, k) + frame.view16(view, k + 0x14))
        for (k in listOf(0x2A, 0x2C, 0x2E)) frame.setView16(view, k, 0)
        var node = frame.global16(0x397)
        while (true) {
            node = frame.node16(node, 6)
            if (node == 0) break
            if (frame.node8(node, 0) == 0) frame.setNode8(node, 0, 2)
        }
        frame.setView8(view, 0, frame.view8(view, 0) and 0x7F)
    }

    // 0x2e1f: aggiorna i nodi di una vista.
    private fun viewUpdate(frame: Frame, view: Int, head: Int) {
        frame.setGlobal8(0x4C5, 0)
        frame.setGlobal16(0x3A5, frame.global16(0x45F))
        if (frame.global8(0x4C6) != 0 || frame.view8(view, 0) and 0x80 != 0) cameraMove(frame, view)
        frame.setGlobal8(0x64C, if (frame.view8(view, 1) and 4 != 0) 1 else 0)
        if (frame.view8(view, 1) and 0x10 != 0) {
            wholeWindow(frame, view, head)
            return
        }
        var node = head
        while (true) {
            val prev = node
            node = frame.node16(unsigned16(node + frame.global16(0x3A5)), 6)
            if (node == 0) return
            frame.setGlobal8(0x495, 0)
            val state = frame.node8(node, 0)
            if (state == 0) continue
            frame.setGlobal8(0x3D5, 0)
            frame.setGlobal8(0x4C5, 1)
            frame.setGlobal8(0x64E, 0)
            node = when (state) {
                2 -> nodeChanged(frame, node, prev, head)
                0xFF -> nodeNew(frame, node, prev, head)
                else -> nodeRemoved(frame, node, prev, head)
            }
        }
    }

    // 0x2eba (bit 4 del modo della vista): tratta tutti i nodi della vista senza rettangoli cambiati, poi
    // ridisegna l'intera finestra V+0xe/0x10, grande V+0x12/0x14, con tutte le viste e la copia sullo schermo.
    private fun wholeWindow(frame: Frame, view: Int, head: Int) {
        val x0 = frame.view16(view, 0xE)
        val y0 = frame.view16(view, 0x10)
        frame.setGlobal16(0x4BD, x0)
        frame.setGlobal16(0x4BF, y0)
        frame.setGlobal16(0x497, x0)
        frame.setGlobal16(0x499, y0)
        val x1 = unsigned16(x0 + frame.view16(view, 0x12))
        val y1 = unsigned16(y0 + frame.view16(view, 0x14))
        frame.setGlobal16(0x4C1, x1)
        frame.setGlobal16(0x4C3, y1)
        frame.setGlobal16(0x49B, x1)
        frame.setGlobal16(0x49D, y1)
        frame.setGlobal16(0x49F, unsigned16(x1 - frame.global16(0x497) + 1) shr 3)
        if (frame.view8(view, 1) and 0x40 == 0) clear(frame)
        var node = head
        while (true) {
            val prev = node
            node = frame.node16(node, 6)
            if (node == 0) break
            val state = frame.node8(node, 0)
            if (state == 0) continue
            if (state == 1) { // 0x2fd2: tolto dall'elenco e restituito ai nodi liberi
                frame.setNode16(prev, 6, frame.node16(node, 6))
                frame.setNode16(node, 4, frame.global16(0x463))
                frame.setGlobal16(0x463, node)
            } else { // 0x2f97
                project(frame, node)
                frame.setNode16(prev, 6, frame.node16(node, 6))
                storeProjection(frame, node)
                insert(frame, node, head)
            }
            node = prev
        }
        var handle = frame.global16(0x493) // 0x2f23
        while (handle != 0) {
            val other = frame.view(handle)
            val next = frame.view16(other, 4)
            val otherHead = frame.view16(other, 2)
            if (frame.view8(other, 0) and 0x40 == 0 && otherHead != 0) {
                viewClip(frame, otherHead)
                if (frame.global8(0x4BB) != 0) drawNodes(frame, otherHead, stop = 0)
            }
            handle = next
        }
        copyToScreen(frame) // 0x2f91
    }

    // Disegna i nodi visibili dopo first, fino alla fine dell'elenco o al nodo stop.
    private fun drawNodes(frame: Frame, first: Int, stop: Int) {
        var node = first
        while (true) {
            node = frame.node16(node, 6)
            if (node == 0 || node == stop) return
            if (!frame.hiddenOrNew(node)) draw(frame, node)
        }
    }

    // ------------------------------------------------------------------ ciclo di vita dei nodi

    // 0x319e: cs:[0x3a1] = la parola di gruppo del nodo +0x1e; il rettangolo cambiato cs:[0x4a9..0x4af] si svuota.
    private fun groupStart(frame: Frame, node: Int) {
        frame.setGlobal16(0x3A1, frame.node16(node, 0x1E))
        frame.setGlobal16(0x4A9, 0x7FFF)
        frame.setGlobal16(0x4AB, 0x7FFF)
        frame.setGlobal16(0x4AD, 0x8000)
        frame.setGlobal16(0x4AF, 0x8000)
    }

    // cs:[0x64e] = 1 se la vista ha la pagina di sfondo (cs:[0x64c]) e il nodo è profondo almeno quanto la
    // profondità di separazione cs:[0x659] (0x3027, 0x3129, 0x3146).
    private fun layerCheck(frame: Frame, node: Int) {
        if (frame.global8(0x64C) != 0 && signed16(frame.global16(0x659)) <= signed16(frame.node16(node, 0x10))) {
            frame.setGlobal8(0x64E, 1)
        }
    }

    private fun unlink(frame: Frame, node: Int, prev: Int) {
        frame.setNode16(prev, 6, frame.node16(node, 6))
    }

    // 0x2ff2: nodo +8/+0xa = voce della grafica (far), +0xc/+0xe = x, y sullo schermo, +0x10 = profondità,
    // +0x22 = specchio (cs:[0x4d9..0x4e3], i risultati di 0x262c).
    private fun storeProjection(frame: Frame, node: Int) {
        frame.setNode16(node, 8, frame.global16(0x4D9))
        frame.setNode16(node, 0xA, frame.global16(0x4DB))
        frame.setNode16(node, 0xC, frame.global16(0x4DD))
        frame.setNode16(node, 0xE, frame.global16(0x4DF))
        frame.setNode16(node, 0x10, frame.global16(0x4E1))
        frame.setNode8(node, 0x22, frame.global8(0x4E3))
    }

    // 0x30d8: proietta, toglie dall'elenco, salva, aggiunge il nuovo rettangolo a quello cambiato e reinserisce
    // per profondità. Restituisce prev, da cui l'originale continua.
    private fun projectInsert(frame: Frame, node: Int, prev: Int, head: Int): Int {
        project(frame, node)
        unlink(frame, node, prev)
        storeProjection(frame, node)
        rectangleUnion(frame, node)
        insert(frame, node, head)
        return prev
    }

    // 0x3143: il vecchio rettangolo in quello cambiato, controllo della pagina di sfondo, poi 0x30d8.
    private fun changedInGroup(frame: Frame, node: Int, prev: Int, head: Int): Int {
        rectangleUnion(frame, node)
        layerCheck(frame, node)
        return projectInsert(frame, node, prev, head)
    }

    // 0x3114: il vecchio rettangolo in quello cambiato, il nodo torna ai nodi liberi cs:[0x463] (collegamento +4;
    // lo stato resta 1), controllo della pagina di sfondo.
    private fun removedInGroup(frame: Frame, node: Int, prev: Int, head: Int): Int {
        rectangleUnion(frame, node)
        unlink(frame, node, prev)
        frame.setNode16(node, 4, frame.global16(0x463))
        frame.setGlobal16(0x463, node)
        layerCheck(frame, node)
        return prev
    }

    // 0x3160: i nodi successivi dello stesso gruppo (+0x1e == cs:[0x3a1]) con stato non nullo: i nuovi (negativi)
    // con 0x30d8, i cambiati (2) con 0x3143, gli altri con 0x3114.
    private fun groupWalk(frame: Frame, first: Int, head: Int) {
        var node = first
        while (true) {
            val prev = node
            node = frame.node16(node, 6)
            if (node == 0) return
            if (frame.global16(0x3A1) != frame.node16(node, 0x1E)) continue
            val state = frame.node8(node, 0)
            if (state == 0) continue
            node = when {
                state and 0x80 != 0 -> projectInsert(frame, node, prev, head)
                state == 2 -> changedInGroup(frame, node, prev, head)
                else -> removedInGroup(frame, node, prev, head)
            }
        }
    }

    // 0x30c7 / 0x318d: ridisegna il rettangolo cambiato (cs:[0x495] = 1) e continua dopo prev.
    private fun finishGroup(frame: Frame, node: Int, prev: Int, head: Int): Int {
        frame.setGlobal8(0x495, 1)
        redraw(frame, node, head)
        return prev
    }

    // 0x3082: un nodo nuovo (stato 0xff).
    private fun nodeNew(frame: Frame, node: Int, prev: Int, head: Int): Int {
        groupStart(frame, node)
        val after = projectInsert(frame, node, prev, head)
        if (frame.global16(0x3A1) and 0x8000 == 0) groupWalk(frame, after, head)
        return finishGroup(frame, node, prev, head)
    }

    // 0x30b3: un nodo da cancellare (stato 1, o un altro stato non trattato sopra).
    private fun nodeRemoved(frame: Frame, node: Int, prev: Int, head: Int): Int {
        groupStart(frame, node)
        val after = removedInGroup(frame, node, prev, head)
        if (frame.global16(0x3A1) and 0x8000 == 0) groupWalk(frame, after, head)
        return finishGroup(frame, node, prev, head)
    }

    // 0x3099: un nodo cambiato (stato 2). In un gruppo: 0x3143 e il giro del gruppo. Da solo (0x3027): proietta,
    // poi ridisegna l'unione del vecchio e del nuovo rettangolo se si sovrappongono, altrimenti uno dopo l'altro.
    private fun nodeChanged(frame: Frame, node: Int, prev: Int, head: Int): Int {
        groupStart(frame, node)
        if (frame.global16(0x3A1) and 0x8000 == 0) {
            val after = changedInGroup(frame, node, prev, head)
            groupWalk(frame, after, head)
            return finishGroup(frame, node, prev, head)
        }
        layerCheck(frame, node) // 0x3027
        project(frame, node)
        if (overlap(frame, node)) { // 0x2fec
            unlink(frame, node, prev)
            storeProjection(frame, node)
            insert(frame, node, head)
            redraw(frame, node, head)
            return prev
        }
        unlink(frame, node, prev) // 0x3048
        redraw(frame, node, head)
        storeProjection(frame, node)
        insert(frame, node, head)
        redraw(frame, node, head)
        return prev
    }

    // 0x32a6: inserisce il nodo nell'elenco della vista in ordine di disegno e porta il suo stato a 0.
    // Ordine: profondità +0x10 decrescente (prima i lontani), poi priorità +0x20, poi posto +1 (byte con segno,
    // prima i più grandi); a parità un nodo nuovo (stato 0xff) va prima di quello esistente, gli altri dopo.
    // I nodi con stato negativo si saltano. Con la pagina di sfondo (cs:[0x64c]) un nodo più vicino della
    // profondità di separazione cs:[0x659] si cerca dal nodo segnaposto cs:[0x64f]; uno più lontano dalla testa,
    // e accende cs:[0x64e] (la pagina di sfondo va ridisegnata).
    fun insert(frame: Frame, node: Int, head: Int) {
        val depth = signed16(frame.node16(node, 0x10))
        val priority = signed8(frame.node8(node, 0x20))
        val slot = signed8(frame.node8(node, 1))
        var position = head
        if (frame.global8(0x64C) != 0 && node != frame.global16(0x64F)) {
            if (depth < signed16(frame.global16(0x659))) position = frame.global16(0x64F)
            else frame.setGlobal8(0x64E, 1)
        }
        var before: Int
        while (true) {
            before = position
            position = frame.node16(position, 6)
            if (position == 0) break
            if (frame.node8(position, 0) and 0x80 != 0) continue
            val otherDepth = signed16(frame.node16(position, 0x10))
            if (depth != otherDepth) {
                if (depth > otherDepth) break
                continue
            }
            val otherPriority = signed8(frame.node8(position, 0x20))
            if (priority != otherPriority) {
                if (priority > otherPriority) break
                continue
            }
            val otherSlot = signed8(frame.node8(position, 1))
            if (slot != otherSlot) {
                if (slot > otherSlot) break
                continue
            }
            if (frame.node8(node, 0) == 0xFF) break
        }
        frame.setNode16(node, 6, position)
        frame.setNode16(before, 6, node)
        frame.setNode8(node, 0, 0)
    }

    // ------------------------------------------------------------------ rettangoli

    // Il record grafico di una voce dell'elenco a seg:off (puntatore a 32 bit relativo), normalizzato.
    private fun record(frame: Frame, segment: Int, offset: Int): FarPointer = EgaRender.follow(frame.memory, segment, offset)

    // 0x31c5: aggiunge il rettangolo salvato del nodo (+0xc, +0xe, grandezza dal record +2/+4) al rettangolo
    // cambiato cs:[0x4a9..0x4af]; niente se la sua profondità è negativa.
    private fun rectangleUnion(frame: Frame, node: Int) {
        if (frame.node16(node, 0x10) and 0x8000 != 0) return
        val record = EgaRender.linear(record(frame, frame.node16(node, 0xA), frame.node16(node, 8)))
        var x = frame.node16(node, 0xC)
        if (signed16(x) <= signed16(frame.global16(0x4A9))) frame.setGlobal16(0x4A9, x)
        x = unsigned16(x + frame.memory.read16(record + 2))
        if (signed16(x) >= signed16(frame.global16(0x4AD))) frame.setGlobal16(0x4AD, x)
        var y = frame.node16(node, 0xE)
        if (signed16(y) <= signed16(frame.global16(0x4AB))) frame.setGlobal16(0x4AB, y)
        y = unsigned16(y + frame.memory.read16(record + 4))
        if (signed16(y) >= signed16(frame.global16(0x4AF))) frame.setGlobal16(0x4AF, y)
    }

    // 0x3722: il vecchio rettangolo del nodo e la nuova proiezione (cs:[0x4d9..0x4e1]) si sovrappongono? Se sì
    // l'unione va in cs:[0x4a9..0x4af] e cs:[0x495] = 1, altrimenti cs:[0x495] = 0. I due record restano in
    // cs:[0x3c1]/[0x3c3] (vecchio) e cs:[0x3bd]/[0x3bf] (nuovo).
    private fun overlap(frame: Frame, node: Int): Boolean {
        val old = record(frame, frame.node16(node, 0xA), frame.node16(node, 8))
        frame.setGlobal16(0x3C1, old.offset)
        frame.setGlobal16(0x3C3, old.segment)
        val new = record(frame, frame.global16(0x4DB), frame.global16(0x4D9))
        frame.setGlobal16(0x3BD, new.offset)
        frame.setGlobal16(0x3BF, new.segment)
        if (frame.node16(node, 0x10) and 0x8000 != 0) {
            frame.setGlobal8(0x495, 0)
            return false
        }
        val oldRecord = EgaRender.linear(old)
        val newRecord = EgaRender.linear(new)
        val newX = frame.global16(0x4DD)
        val newY = frame.global16(0x4DF)
        val oldX = frame.node16(node, 0xC)
        val oldY = frame.node16(node, 0xE)
        val newRight = unsigned16(newX + frame.memory.read16(newRecord + 2))
        val newBottom = unsigned16(newY + frame.memory.read16(newRecord + 4))
        val oldRight = unsigned16(oldX + frame.memory.read16(oldRecord + 2))
        val oldBottom = unsigned16(oldY + frame.memory.read16(oldRecord + 4))
        val overlapping = signed16(oldX) <= signed16(newRight) && signed16(oldY) <= signed16(newBottom) &&
            signed16(oldRight) >= signed16(newX) && signed16(oldBottom) >= signed16(newY)
        if (!overlapping) {
            frame.setGlobal8(0x495, 0)
            return false
        }
        frame.setGlobal16(0x4A9, if (signed16(oldX) > signed16(newX)) newX else oldX)
        frame.setGlobal16(0x4AB, if (signed16(oldY) > signed16(newY)) newY else oldY)
        frame.setGlobal16(0x4AD, if (signed16(oldRight) < signed16(newRight)) newRight else oldRight)
        frame.setGlobal16(0x4AF, if (signed16(oldBottom) < signed16(newBottom)) newBottom else oldBottom)
        frame.setGlobal8(0x495, 1)
        return true
    }

    // 0x3872: il rettangolo da ridisegnare. cs:[0x495] = 0: quello del nodo (nessuno se la sua profondità è
    // negativa), altrimenti il rettangolo cambiato cs:[0x4a9..0x4af]. Scartato se è fuori dalla finestra di head
    // (+0xc, +0xe, +0x16, +0x18); altrimenti allargato a colonne di 16 pixel e ritagliato alla finestra:
    // cs:[0x497..0x49d], larghezza in byte cs:[0x49f]; cs:[0x4a1]/[0x4a3] = 0 / cs:[0x8fd].
    private fun redrawRectangle(frame: Frame, node: Int, head: Int): Boolean {
        if (frame.global8(0x495) == 0) {
            if (frame.node16(node, 0x10) and 0x8000 != 0) return false
            val record = EgaRender.linear(record(frame, frame.node16(node, 0xA), frame.node16(node, 8)))
            val x = frame.node16(node, 0xC)
            val y = frame.node16(node, 0xE)
            frame.setGlobal16(0x4A9, x)
            frame.setGlobal16(0x4AB, y)
            frame.setGlobal16(0x4AD, unsigned16(x + frame.memory.read16(record + 2)))
            frame.setGlobal16(0x4AF, unsigned16(y + frame.memory.read16(record + 4)))
        }
        val left = signed16(frame.node16(head, 0xC))
        val top = signed16(frame.node16(head, 0xE))
        val right = signed16(frame.node16(head, 0x16))
        val bottom = signed16(frame.node16(head, 0x18))
        if (signed16(frame.global16(0x4A9)) > right || signed16(frame.global16(0x4AB)) > bottom ||
            signed16(frame.global16(0x4AD)) < left || signed16(frame.global16(0x4AF)) < top
        ) {
            return false
        }
        var value = frame.global16(0x4A9) and 0xFFF0
        frame.setGlobal16(0x497, if (signed16(value) >= left) value else left)
        value = frame.global16(0x4AB)
        frame.setGlobal16(0x499, if (signed16(value) >= top) value else top)
        value = frame.global16(0x4AD) or 0xF
        frame.setGlobal16(0x49B, if (signed16(value) <= right) value else right)
        value = frame.global16(0x4AF)
        frame.setGlobal16(0x49D, if (signed16(value) <= bottom) value else bottom)
        frame.setGlobal16(0x49F, unsigned16(frame.global16(0x49B) - frame.global16(0x497) + 1) shr 3)
        frame.setGlobal16(0x4A1, 0)
        frame.setGlobal16(0x4A3, frame.global16(0x8FD))
        return true
    }

    // 0x3684: rettangolo di ritaglio cs:[0x4bd..0x4c3] = il rettangolo da ridisegnare cs:[0x497..0x49d]
    // intersecato con la finestra di head; cs:[0x4bb] = 1 se si intersecano. Gli angoli della finestra restano in
    // cs:[0x391..0x397] fin dove si leggono.
    private fun viewClip(frame: Frame, head: Int) {
        frame.setGlobal8(0x4BB, 0)
        val windowLeft = frame.node16(head, 0xC)
        frame.setGlobal16(0x391, windowLeft)
        if (signed16(windowLeft) > signed16(frame.global16(0x49B))) return
        val windowTop = frame.node16(head, 0xE)
        frame.setGlobal16(0x393, windowTop)
        if (signed16(windowTop) > signed16(frame.global16(0x49D))) return
        val windowRight = frame.node16(head, 0x16)
        frame.setGlobal16(0x395, windowRight)
        if (signed16(windowRight) < signed16(frame.global16(0x497))) return
        val windowBottom = frame.node16(head, 0x18)
        frame.setGlobal16(0x397, windowBottom)
        if (signed16(windowBottom) < signed16(frame.global16(0x499))) return
        fun larger(window: Int, offset: Int) = if (signed16(window) >= signed16(frame.global16(offset))) window else frame.global16(offset)
        fun smaller(window: Int, offset: Int) = if (signed16(window) <= signed16(frame.global16(offset))) window else frame.global16(offset)
        frame.setGlobal16(0x4BD, larger(windowLeft, 0x497))
        frame.setGlobal16(0x4BF, larger(windowTop, 0x499))
        frame.setGlobal16(0x4C1, smaller(windowRight, 0x49B))
        frame.setGlobal16(0x4C3, smaller(windowBottom, 0x49D))
        frame.setGlobal8(0x4BB, 1)
    }

    // 0x364e: cs:[0x64d] = 1 se le righe del ritaglio stanno dentro le righe della pagina di sfondo
    // cs:[0x65d..0x661], 0xff se le toccano solo in parte (lo 0 lo mette il chiamante).
    private fun layerRows(frame: Frame) {
        val top = signed16(frame.global16(0x4BF))
        val bottom = signed16(frame.global16(0x4C3))
        val layerTop = signed16(frame.global16(0x65D))
        val layerBottom = signed16(frame.global16(0x661))
        if (top >= layerTop) {
            if (bottom <= layerBottom) frame.setGlobal8(0x64D, 1)
            else if (top <= layerBottom) frame.setGlobal8(0x64D, 0xFF)
        } else if (bottom >= layerTop) {
            frame.setGlobal8(0x64D, 0xFF)
        }
    }

    // ------------------------------------------------------------------ ridisegno

    // 0x33d2: ridisegna un rettangolo dello schermo dagli elenchi dei nodi di tutte le viste e lo copia sulla
    // pagina mostrata. Niente se la vista in lavorazione (cs:[0x3b1]) è nascosta (bit 6) o il rettangolo è vuoto.
    // Il ciclo di disegno tratta il nodo uguale a SI come la fine della parte di sfondo. SI è quello del
    // chiamante finché una vista con la pagina di sfondo lo porta al segnaposto cs:[0x64f].
    private fun redraw(frame: Frame, node: Int, head: Int) {
        val view = frame.global16(0x3B1)
        val viewSegment = frame.global16(0x3B3) * 16
        if (frame.memory.read8(viewSegment + view) and 0x40 != 0) return
        frame.setGlobal8(0x4BC, 0)
        if (!redrawRectangle(frame, node, head)) return
        var si = frame.si
        var handle = frame.global16(0x493)
        while (handle != 0) {
            val other = frame.view(handle)
            val next = frame.view16(other, 4)
            val otherHead = frame.view16(other, 2)
            handle = next
            if (frame.view8(other, 0) and 0x40 != 0 || otherHead == 0) continue
            viewClip(frame, otherHead)
            if (frame.global8(0x4BB) == 0) continue
            frame.setGlobal8(0x64D, 0)
            if (frame.view8(other, 1) and 4 != 0) layerRows(frame)
            if (frame.view8(other, 1) and 0x40 == 0) clear(frame)
            val layer = frame.global8(0x64D)
            var current = otherHead
            if (layer == 1) { // 0x3472
                val marker = frame.global16(0x64F)
                si = marker
                if (frame.global8(0x64E) == 0) {
                    copyLayer(frame) // 0x350e
                    current = marker
                } else {
                    targetLayer(frame)
                }
            } else if (layer and 0x80 != 0 && frame.global8(0x64C) != 0 && frame.global8(0x64E) != 0) { // 0x35af
                si = frame.global16(0x64F)
                val top = frame.global16(0x4BF)
                val bottom = frame.global16(0x4C3)
                targetLayer(frame)
                drawNodes(frame, otherHead, stop = si)
                frame.setGlobal16(0x4C3, bottom)
                frame.setGlobal16(0x4BF, top)
                targetScreen(frame) // 0x34d6
                copyLayer(frame)
            }
            while (true) { // 0x34c0
                current = frame.node16(current, 6)
                if (current == 0) break
                if (frame.global8(0x64B) != 0 && current == si) { // 0x34d6: fine della parte di sfondo
                    targetScreen(frame)
                    copyLayer(frame)
                    continue
                }
                if (!frame.hiddenOrNew(current)) draw(frame, current)
            }
        }
        if (frame.global8(0x46B) != 0) { // 0x353d: nodo del puntatore
            val pointer = frame.global16(0x469)
            if (frame.node8(pointer, 0) and 0x80 == 0) {
                frame.setGlobal16(0x4BD, frame.global16(0x497))
                frame.setGlobal16(0x4BF, frame.global16(0x499))
                // cs:[0x4c3] non si scrive: l'istruzione a 0x3567 ripete quella prima.
                frame.setGlobal16(0x4C1, frame.global16(0x49B))
                draw(frame, pointer)
            }
        }
        if (frame.memory.read8(viewSegment + unsigned16(view + 1)) and 0x20 == 0) copyToScreen(frame)
    }

    // 0x2dc9: il nodo del puntatore cs:[0x469] (coordinate sullo schermo in +0x16/+0x18, grafica in +0x12/+0x14),
    // ridisegnato rispetto al nodo a tutto schermo cs:[0x465].
    private fun pointerNode(frame: Frame) {
        frame.setGlobal8(0x495, 0)
        val node = unsigned16(frame.global16(0x45F) + frame.global16(0x469))
        val head = frame.global16(0x465)
        when (frame.node8(node, 0)) {
            2 -> { // 0x3265
                frame.setGlobal16(0x4D9, frame.node16(node, 0x12))
                frame.setGlobal16(0x4DB, frame.node16(node, 0x14))
                frame.setGlobal8(0x4D9, 0)
                frame.setGlobal16(0x4DD, frame.node16(node, 0x16))
                frame.setGlobal16(0x4DF, frame.node16(node, 0x18))
                frame.setGlobal16(0x4E1, 0)
                if (!overlap(frame, node)) {
                    frame.setNode8(node, 0, 0xFF)
                    redraw(frame, node, head)
                }
            }
            1 -> { // 0x329d
                frame.setNode8(node, 0, 0xFE)
                redraw(frame, node, head)
                return
            }
            0xFF -> {}
            else -> return
        }
        frame.setNode8(node, 0x22, frame.node8(node, 0x23)) // 0x323e
        frame.setNode16(node, 8, frame.node16(node, 0x12))
        frame.setNode16(node, 0xA, frame.node16(node, 0x14))
        frame.setNode16(node, 0xC, frame.node16(node, 0x16))
        frame.setNode16(node, 0xE, frame.node16(node, 0x18))
        frame.setNode8(node, 0, 0)
        redraw(frame, node, head)
    }

    // ------------------------------------------------------------------ proiezione

    // 0x28a0: la posizione relativa alla telecamera (ax, cx, dx) -> X, Y, Z. Con il bit 7 del modo della vista:
    // righe u, v, w della matrice della vista (byte con segno V+0x20..0x28); altrimenti X = d.x,
    // Y = v.y * d.y - d.z (v.y = V+0x24), Z = d.y. Tutto a 16 bit.
    private fun rotate(frame: Frame, view: Int, ax: Int, cx: Int, dx: Int): IntArray {
        if (frame.view8(view, 1) and 0x80 == 0) { // 0x288e
            return intArrayOf(ax, unsigned16(signed8(frame.view8(view, 0x24)) * signed16(cx) - dx), cx)
        }
        frame.setGlobal16(0x393, ax)
        frame.setGlobal16(0x399, ax)
        frame.setGlobal16(0x395, cx)
        frame.setGlobal16(0x397, dx)
        val position = intArrayOf(signed16(ax), signed16(cx), signed16(dx))
        val result = IntArray(3)
        for ((index, row) in listOf(0x20, 0x23, 0x26).withIndex()) {
            var sum = 0
            for (k in 0 until 3) {
                sum = unsigned16(sum + signed8(frame.view8(view, row + k)) * position[k])
                if (row == 0x20) frame.setGlobal16(0x399, sum)
                else if (row == 0x26) frame.setGlobal16(0x391, sum)
            }
            result[index] = sum
        }
        return result
    }

    // CDQ e poi n volte SHL AX / RCL DX: la parola estesa con il segno, spostata a sinistra (risultato a 32 bit).
    fun shift32(value: Int, count: Int): Long {
        if (count >= 32) return 0
        return (signed16(value).toLong() shl count) and 0xFFFFFFFFL
    }

    // IDIV di una parola: 32 bit con segno diviso 16 bit con segno, quoziente troncato verso zero. Un quoziente
    // che non sta in 16 bit (o il divisore 0) è un errore di divisione, come nell'originale.
    fun divide32(numerator: Long, divisor: Int): Int {
        val dividend = if (numerator and 0x80000000L != 0L) numerator - 0x100000000L else numerator
        val quotient = dividend / signed16(divisor).toLong()
        if (quotient !in -0x8000L..0x7FFFL) throw ArithmeticException("divide overflow in the projection (0x26e2)")
        return unsigned16(quotient.toInt())
    }

    // 0x262c: proietta un nodo attraverso la sua vista. Risultati: cs:[0x4d9]/[0x4db] puntatore far alla voce da
    // disegnare (la grafica del nodo +0x12/+0x14 più 4 * livello di dettaglio), cs:[0x4dd]/[0x4df] x, y dell'angolo
    // in alto a sinistra, cs:[0x4e1] profondità, cs:[0x4e3] specchio. I valori intermedi restano in cs:[0x391..0x3bf].
    private fun project(frame: Frame, node: Int) {
        val memory = frame.memory
        val view = frame.view(frame.node16(node, 2))
        frame.setGlobal8(0x4E3, frame.node8(node, 0x23))
        var ax = unsigned16(frame.node16(node, 0x16) - frame.view16(view, 0x16))
        var cx = unsigned16(frame.node16(node, 0x18) - frame.view16(view, 0x18))
        var dx = unsigned16(frame.node16(node, 0x1A) - frame.view16(view, 0x1A))
        frame.setGlobal16(0x3B9, ax)
        frame.setGlobal16(0x399, ax)
        frame.setGlobal16(0x3BD, cx)
        frame.setGlobal16(0x39B, cx)
        frame.setGlobal16(0x39D, dx)
        val rotated = rotate(frame, view, ax, cx, dx)
        ax = rotated[0]
        cx = rotated[1]
        dx = rotated[2]
        frame.setGlobal16(0x399, ax)
        frame.setGlobal16(0x39B, cx)
        frame.setGlobal16(0x39D, dx)
        frame.setGlobal16(0x397, 0)
        val perspective = signed8(frame.view8(view, 0x1D))
        frame.setGlobal16(0x391, perspective)
        if (perspective >= 0 && frame.node8(node, 0x1C) and 0x80 == 0) { // 0x269d: prospettiva
            val x32 = shift32(frame.global16(0x399), perspective)
            frame.setGlobal16(0x3B9, x32.toInt())
            frame.setGlobal16(0x3BB, (x32 shr 16).toInt())
            val y32 = shift32(frame.global16(0x39B), perspective)
            frame.setGlobal16(0x3BD, y32.toInt())
            frame.setGlobal16(0x3BF, (y32 shr 16).toInt())
            if (frame.global16(0x39D) == 0) frame.setGlobal16(0x39D, 1)
            val z = frame.global16(0x39D)
            frame.setGlobal16(0x39B, divide32(y32, z))
            frame.setGlobal16(0x399, divide32(x32, z))
            var level = shiftRight16(z, frame.node8(node, 0x1C))
            level = signed16(level) + signed8(frame.node8(node, 0x1D))
            if (unsigned16(level) and 0x8000 != 0) {
                frame.setGlobal16(0x397, 0)
            } else {
                val top = unsigned16(signed8(frame.view8(view, 0x1E)))
                frame.setGlobal16(0x39F, top)
                frame.setGlobal16(0x397, unsigned16(minOf(level, top) shl 2))
            }
        }
        val shift = frame.view8(view, 0x1C) // 0x2740
        frame.setGlobal16(0x399, unsigned16(shiftRight16(frame.global16(0x399), shift) + frame.view16(view, 0xA)))
        frame.setGlobal16(0x39B, unsigned16(shiftRight16(frame.global16(0x39B), shift) + frame.view16(view, 0xC)))
        val tableSegment = frame.node16(node, 0x14)
        val tableOffset = frame.node16(node, 0x12)
        frame.setGlobal16(0x391, tableSegment)
        var entry = unsigned16(tableOffset + frame.global16(0x397))
        var record = EgaRender.linear(EgaRender.follow(memory, tableSegment, entry))
        if (memory.read8(record) == 3) { // 0x27a4: fotogramma con spostamento
            val offsetX = memory.read16(record + 4)
            if (frame.node8(node, 0x23) != 0) frame.setGlobal16(0x399, frame.global16(0x399) - offsetX)
            else frame.setGlobal16(0x399, frame.global16(0x399) + offsetX)
            frame.setGlobal16(0x39B, frame.global16(0x39B) + memory.read16(record + 6))
            val index = memory.read16(record + 2)
            if (memory.read8(record + 1) != 0) frame.setGlobal8(0x4E3, frame.global8(0x4E3) xor 1)
            entry = unsigned16(entry + unsigned16(index shl 2))
            record = EgaRender.linear(EgaRender.follow(memory, frame.global16(0x391), entry))
        }
        ax = entry
        var count = frame.node8(node, 0x24) // 0x2813: aggancio orizzontale
        if (count != 0) {
            val bias = frame.node8(node, 0x25)
            if (bias and 0x80 == 0) {
                ax = frame.global16(0x397) shr 2
                val low = ax and 0xFF
                if (low > bias) {
                    val divisor = (frame.global16(0x39F) - bias) and 0xFF
                    if (divisor != 0 && divisor and 0x80 == 0) {
                        val product = ((low - bias) and 0xFF) * count
                        val quotient = product / divisor
                        val remainder = product % divisor
                        if (quotient > 0xFF) throw ArithmeticException("divide overflow in the snapping (0x283e)")
                        ax = (remainder shl 8) or quotient
                        count = remainder // lo spostamento usa il resto (AH), non AL
                    }
                }
            }
            val bits = count and 0x1F
            val x = frame.global16(0x399)
            frame.setGlobal16(0x399, if (bits < 16) unsigned16((x shr bits) shl bits) else 0)
        }
        frame.setGlobal16(0x4D9, ax)
        frame.setGlobal16(0x4DB, frame.global16(0x391))
        frame.setGlobal16(0x399, frame.global16(0x399) - (memory.read16(record + 2) shr 1))
        frame.setGlobal16(0x39B, frame.global16(0x39B) - (memory.read16(record + 4) shr 1))
        frame.setGlobal16(0x4DD, frame.global16(0x399))
        frame.setGlobal16(0x4DF, frame.global16(0x39B))
        frame.setGlobal16(0x4E1, frame.global16(0x39D))
    }

    // SAR di una parola; il conto si limita a 5 bit come dall'80286 in poi.
    fun shiftRight16(value: Int, count: Int): Int = unsigned16(signed16(value) shr minOf(count and 0x1F, 16))

    // ------------------------------------------------------------------ chiamate al disegno

    // 0x79df / 0x7a01 (EGA/VGA): prende e lascia il blocco del disegno cs:[0x46d], che il puntatore del mouse
    // disegnato dall'interruzione del timer rispetta. Su CGA maschera le interruzioni: nessun effetto in memoria.
    private fun lock(frame: Frame) {
        if (frame.global8(0x422) != 0) frame.setGlobal8(0x46D, 0)
    }

    private fun unlock(frame: Frame) {
        if (frame.global8(0x422) != 0) frame.setGlobal8(0x46D, 0xFF)
    }

    private fun withPointerLock(frame: Frame, action: () -> Unit) {
        if (frame.global8(0x46C) and 0x80 == 0) {
            lock(frame)
            action()
            unlock(frame)
        } else {
            action()
        }
    }

    // 0x3317: cancella al colore 0 il rettangolo cs:[0x497..0x49d] della pagina di lavoro.
    private fun clear(frame: Frame) {
        if (frame.global8(0x422) == 0) CgaRender.clear(frame.vm)
        else withPointerLock(frame) { EgaRender.clear(frame.vm, frame.video) }
    }

    // 0x3339: disegna un nodo ritagliato a cs:[0x4bd..0x4c3].
    private fun draw(frame: Frame, node: Int) {
        if (frame.global8(0x422) == 0) CgaRender.draw(frame.vm, node)
        else withPointerLock(frame) { EgaRender.draw(frame.vm, frame.video, node) }
    }

    // 0x33b0: copia il ritaglio cs:[0x4bd..0x4c3] dalla pagina di sfondo a quella di lavoro.
    private fun copyLayer(frame: Frame) {
        if (frame.global8(0x422) == 0) CgaRender.copyLayer(frame.vm)
        else withPointerLock(frame) { EgaRender.copyLayer(frame.vm, frame.video) }
    }

    // 0x335b: copia cs:[0x497..0x49d] dalla pagina di lavoro a quella mostrata. Se il puntatore del mouse è
    // visibile (cs:[0x46c] >= 0) e tocca il rettangolo (0x5458, risultato in cs:[0x51d]), su EGA/VGA il motore lo
    // toglie prima e lo ridisegna dopo; su CGA lo fa il driver del mouse.
    private fun copyToScreen(frame: Frame) {
        val vm = frame.vm
        if (frame.global8(0x422) == 0) {
            CgaRender.copyToScreen(vm)
            return
        }
        val shown = frame.global8(0x46C) and 0x80 == 0
        if (shown) {
            lock(frame)
            val hit = EgaRender.pointerOverlaps(vm)
            frame.setGlobal8(0x51D, hit)
            if (hit != 0) EgaRender.pointerHide(vm, frame.video)
        }
        EgaRender.copyToScreen(vm, frame.video)
        if (shown) {
            if (frame.global8(0x51D) != 0) EgaRender.pointerShow(vm, frame.video)
            unlock(frame)
        }
    }
}
