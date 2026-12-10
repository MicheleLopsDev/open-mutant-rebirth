package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_flow.js (MIT).
// Le istruzioni 0x00-0x2f (flusso, assegnazioni, testo, array, cicli, switch) e le destinazioni, che dicono
// a un'assegnazione dove scrivere (o sommare) il valore. Le destinazioni sono la tabella di memorizzazione
// a 0x14d8 (la tabella delle espressioni spostata di 0xaa) e quella di somma a 0x1514 (spostata di 0xe6).
// Il tipo di una variabile dello script.
enum class ValueKind { BYTE, WORD, STRING }

object FlowStatements {
    val destinationStore = arrayOfNulls<Handler>(256)
    val destinationAdd = arrayOfNulls<Handler>(256)

    private const val ENGINE_BASE = MemoryLayout.ENGINE_BASE

    // Da dove vengono record e offset di una destinazione o di una variabile.
    private enum class Operands { OWN16, OWN8, SELECTED, HANDLE, HANDLE_ARRAY }

    fun register(statements: Array<Handler?>, expressions: Array<Handler?>) {
        val nothing: Handler = { CONTINUE }
        for (code in listOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10, 0x22, 0x23,
            0x36, 0x37, 0x8B, 0xB2, 0xB3, 0xB4, 0xB5)) {
            statements[code] = nothing
        }
        for ((code, size) in listOf(0x05 to 1, 0x06 to 2, 0x07 to 3)) statements[code] = { vm -> call(vm, size) }
        for ((code, size) in listOf(0x08 to 1, 0x09 to 2, 0x0A to 3)) statements[code] = { vm -> jump(vm, size) }
        statements[0x11] = ::ret
        val conditions: List<Pair<Int, (ScriptVm) -> Boolean>> = listOf(
            0x12 to { vm -> vm.dx == 0 },
            0x15 to { vm -> vm.dx != 0 },
            0x18 to { vm -> vm.dx == vm.cx },
            0x1B to { vm -> vm.dx != vm.cx },
        )
        for ((base, test) in conditions) {
            listOf(1, 2, 3).forEachIndexed { index, size -> statements[base + index] = { vm -> branch(vm, size, test) } }
        }
        registerDestinations(expressions)
        statements[0x1E] = ::assign
        statements[0x1F] = ::evaluate
        statements[0x20] = ::addTo
        statements[0x21] = ::subtractFrom
        statements[0x24] = ::printNumber
        statements[0x25] = ::printInline
        statements[0x26] = ::printString
        statements[0x27] = ::cursor
        statements[0x28] = ::cursorColumn
        statements[0x29] = ::declareArray
        statements[0x2A] = ::seed
        for ((code, size) in listOf(0x2B to 1, 0x2C to 2, 0x2D to 3)) statements[code] = { vm -> loop(vm, size) }
        statements[0x2E] = ::switchSorted
        statements[0x2F] = ::switchDense
    }

    // ------------------------------------------------------------------ salti, chiamate, ritorni

    // L'offset di un salto: con segno, a 8 o 16 bit; nella forma a 3 byte il terzo si ignora.
    fun offset(vm: ScriptVm, size: Int): Int {
        if (size == 1) return vm.fetchSigned8()
        val value = vm.fetchSigned16()
        if (size == 3) vm.fetch8()
        return value
    }

    private fun call(vm: ScriptVm, size: Int): Boolean {
        val distance = offset(vm, size)
        vm.pushReturn(vm.si)
        vm.si = (vm.si + distance) and 0xFFFF
        return CONTINUE
    }

    private fun jump(vm: ScriptVm, size: Int): Boolean {
        val distance = offset(vm, size)
        vm.si = (vm.si + distance) and 0xFFFF
        return CONTINUE
    }

    private fun branch(vm: ScriptVm, size: Int, test: (ScriptVm) -> Boolean): Boolean {
        val distance = offset(vm, size)
        if (test(vm)) vm.si = (vm.si + distance) and 0xFFFF
        return CONTINUE
    }

    // Il ritorno da una sottoroutine dello script; in uno script degli eventi o di ogni frame,
    // con la pila vuota, finisce l'esecuzione.
    fun ret(vm: ScriptVm): Boolean {
        val pointer = vm.object16(-0xA)
        if (vm.global8(0x496) == 0 && signed16(pointer) >= signed16(vm.global16(0x4D1))) return SKIP
        vm.si = vm.memory.read16(vm.es * 16 + ((vm.bp + pointer) and 0xFFFF))
        if (pointer == vm.object16(-0xC)) vm.setObject16(-0xC, 0)
        vm.setObject16(-0xA, pointer + 2)
        return CONTINUE
    }

    // ------------------------------------------------------------------ stringhe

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

    fun copyString(vm: ScriptVm, source: Int, destination: Int) {
        var index = 0
        while (true) {
            val character = vm.memory.read8(source + index)
            vm.memory.write8(destination + index, character)
            index += 1
            if (character == 0) return
        }
    }

    fun appendString(vm: ScriptVm, source: Int, destination: Int) {
        var end = destination
        while (vm.memory.read8(end) != 0) end += 1
        copyString(vm, source, end)
    }

    // Scambia due puntatori ai buffer delle stringhe.
    fun swapBuffers(vm: ScriptVm, first: Int = 0x4D3, second: Int = 0x4D7) {
        val firstValue = vm.global16(first)
        val secondValue = vm.global16(second)
        vm.setGlobal16(first, secondValue)
        vm.setGlobal16(second, firstValue)
    }

    // La stringa che l'espressione del valore ha appena scritto (il buffer cs:[cs:[0x4d7]] dopo lo scambio).
    private fun valueString(vm: ScriptVm): Int = ENGINE_BASE + vm.global16(0x4D7)

    // ------------------------------------------------------------------ destinazioni

    private fun recordAddress(vm: ScriptVm, base: Int, offset: Int): Int = vm.es * 16 + ((base + offset) and 0xFFFF)

    // Il record dell'oggetto il cui indice nella tabella sta nella variabile handle: cs:[cs:[0x449] + es:[bp+handle]].
    fun handleRecord(vm: ScriptVm, handle: Int): Int = vm.global16((vm.global16(0x449) + vm.object16(handle)) and 0xFFFF)

    // L'offset (rispetto al record) di un elemento di array: il primo indice in DX, gli altri tolti dalla pila
    // dei valori (gli aiuti 0x59c2 / 0x59ef / 0x5a1e). Le moltiplicazioni sono a 32 bit.
    fun element(vm: ScriptVm, base: Int, start: Int, kind: ValueKind): Int {
        val dimensions = vm.memory.read8(recordAddress(vm, base, start - 1))
        vm.lastMultiplyHigh = 0
        var offset: Long
        when (kind) {
            ValueKind.BYTE -> offset = start.toLong() + vm.dx
            ValueKind.WORD -> offset = start.toLong() + 2L * vm.dx
            ValueKind.STRING -> {
                val product = vm.memory.read8(recordAddress(vm, base, start - 2)).toLong() * vm.dx
                vm.lastMultiplyHigh = (product shr 16).toInt()
                offset = start + product
                vm.setGlobal16(0x391, start)
            }
        }
        for (dimension in 1..dimensions) {
            val product = vm.pop().toLong() * vm.memory.read16(recordAddress(vm, base, start - 2 - 2 * dimension))
            vm.lastMultiplyHigh = (product shr 16).toInt()
            offset += product
        }
        val result = (offset and 0xFFFF).toInt()
        // Si scrive solo con più di una dimensione.
        if (dimensions != 0) vm.setGlobal16(0x389, result)
        return result
    }

    // Record e offset delle forme semplici di un gruppo di codici.
    private fun operands(vm: ScriptVm, group: Operands): Pair<Int, Int> = when (group) {
        Operands.OWN16 -> Pair(vm.bp, vm.fetch16())
        Operands.OWN8 -> Pair(vm.bp, vm.fetch8())
        Operands.SELECTED -> Pair(vm.global16(0x473), vm.fetch16())
        Operands.HANDLE -> {
            val handle = vm.fetch16()
            Pair(handleRecord(vm, handle), vm.fetch16())
        }
        Operands.HANDLE_ARRAY -> {
            // Prima l'offset dell'array, poi l'handle.
            val array = vm.fetch16()
            val handle = vm.fetch16()
            Pair(handleRecord(vm, handle), array)
        }
    }

    // Un gestore di destinazione. indexed: elemento di array (il valore si toglie dalla pila dopo gli indici);
    // add: somma (o accoda) invece di scrivere; absolute: la stranezza dell'originale che accoda a es:[offset]
    // senza la base del record.
    private fun destinationHandler(group: Operands, kind: ValueKind, indexed: Boolean, add: Boolean, absolute: Boolean = false): Handler =
        { vm ->
            var (base, offset) = operands(vm, group)
            if (indexed) {
                offset = element(vm, base, offset, kind)
                vm.dx = vm.pop()
            }
            val address = if (absolute) vm.es * 16 + (offset and 0xFFFF) else recordAddress(vm, base, offset)
            when (kind) {
                ValueKind.BYTE -> if (add) {
                    val value = (vm.memory.read8(address) + vm.dx) and 0xFF
                    vm.memory.write8(address, value)
                    vm.lastAdd = value
                } else {
                    vm.memory.write8(address, vm.dx)
                }
                ValueKind.WORD -> if (add) {
                    val value = (vm.memory.read16(address) + vm.dx) and 0xFFFF
                    vm.memory.write16(address, value)
                    vm.lastAdd = value
                } else {
                    vm.memory.write16(address, vm.dx)
                }
                ValueKind.STRING -> if (add) {
                    appendString(vm, valueString(vm), address)
                    vm.lastAdd = 1
                } else {
                    copyString(vm, valueString(vm), address)
                }
            }
            CONTINUE
        }

    private fun registerDestinations(expressions: Array<Handler?>) {
        fun store(code: Int, handler: Handler) {
            destinationStore[code] = handler
            expressions[code + 0xAA] = handler
        }

        fun add(code: Int, handler: Handler) {
            destinationAdd[code] = handler
            if (code + 0xE6 <= 0xFE) expressions[code + 0xE6] = handler
        }

        val six = listOf(
            Triple(ValueKind.BYTE, false, 0), Triple(ValueKind.WORD, false, 2), Triple(ValueKind.STRING, false, 4),
            Triple(ValueKind.STRING, true, 6), Triple(ValueKind.BYTE, true, 8), Triple(ValueKind.WORD, true, 10),
        )
        for ((group, first) in listOf(Operands.OWN16 to 0x06, Operands.OWN8 to 0x12, Operands.SELECTED to 0x1E)) {
            for ((kind, indexed, step) in six) {
                store(first + step, destinationHandler(group, kind, indexed, add = false))
                val quirk = (group == Operands.OWN16 || group == Operands.OWN8) && kind == ValueKind.STRING
                add(first + step, destinationHandler(group, kind, indexed, add = true, absolute = quirk))
            }
        }
        for ((code, kind) in listOf(0x2A to ValueKind.BYTE, 0x2C to ValueKind.WORD, 0x2E to ValueKind.STRING)) {
            store(code, destinationHandler(Operands.HANDLE, kind, indexed = false, add = false))
            add(code, destinationHandler(Operands.HANDLE, kind, indexed = false, add = true))
        }
        for ((code, kind) in listOf(0x30 to ValueKind.STRING, 0x32 to ValueKind.BYTE, 0x34 to ValueKind.WORD)) {
            store(code, destinationHandler(Operands.HANDLE_ARRAY, kind, indexed = true, add = false))
            add(code, destinationHandler(Operands.HANDLE_ARRAY, kind, indexed = true, add = true))
        }
        val pushValue: Handler = { vm ->
            vm.push(vm.dx)
            CONTINUE
        }
        store(0x36, pushValue)
        destinationAdd[0x36] = pushValue
        destinationStore[0x38] = nested(destinationStore)
        destinationAdd[0x38] = nested(destinationAdd)
        expressions[0x38 + 0xAA] = destinationStore[0x38]
        val end: Handler = { SKIP }
        destinationStore[0x3A] = end
        destinationAdd[0x3A] = end
        expressions[0x3A + 0xAA] = end
    }

    // Codice 0x5eea: valuta elementi finché un codice di fine (0x3a) chiude questo ciclo.
    fun evalLoop(vm: ScriptVm): Boolean {
        while (true) {
            if (vm.evalItem() == SKIP) return CONTINUE
        }
    }

    private fun nested(table: Array<Handler?>): Handler = { vm ->
        vm.bx = ScriptVm.VALUE_STACK
        vm.push(vm.dx)
        evalLoop(vm)
        // Nel percorso annidato il codice si estende con il segno; l'indice resta il byte.
        val code = vm.fetch8()
        val handler = table[code] ?: throw NoSuchElementException("destination code 0x${hex(code, 2)}")
        handler(vm)
    }

    // Scambia i buffer delle stringhe, svuota la pila dei valori ed esegue una destinazione.
    fun destination(vm: ScriptVm, table: Array<Handler?>): Boolean {
        swapBuffers(vm)
        vm.bx = ScriptVm.VALUE_STACK
        val code = vm.fetch8()
        val handler = table[code] ?: throw NotPortedYet("destination code 0x${hex(code, 2)}")
        return handler(vm)
    }

    // ------------------------------------------------------------------ assegnazioni

    fun assign(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        destination(vm, destinationStore)
        return CONTINUE
    }

    // Un salto in coda: un codice di fine chiude l'esecuzione.
    fun evaluate(vm: ScriptVm): Boolean {
        vm.bx = ScriptVm.VALUE_STACK
        return vm.evalNext()
    }

    fun addTo(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        destination(vm, destinationAdd)
        return CONTINUE
    }

    fun subtractFrom(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.dx = -vm.dx and 0xFFFF
        destination(vm, destinationAdd)
        return CONTINUE
    }

    // ------------------------------------------------------------------ testo su console (DOS)

    private fun output(vm: ScriptVm, text: ByteArray) {
        vm.setGlobal8(0x421, 0)
        vm.consoleOutput += latin1(text)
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

    fun printNumber(vm: ScriptVm): Boolean {
        vm.setGlobal8(0x421, 0)
        if (vm.evaluate() == SKIP) return CONTINUE
        output(vm, formatNumber(vm, vm.dx, vm.global16(0x4D3)))
        return CONTINUE
    }

    fun printInline(vm: ScriptVm): Boolean {
        while (true) {
            vm.setGlobal8(0x421, 0)
            val character = vm.fetch8()
            if (character == 0) return CONTINUE
            output(vm, byteArrayOf(character.toByte()))
        }
    }

    fun printString(vm: ScriptVm): Boolean {
        vm.setGlobal8(0x421, 0)
        if (vm.evaluate() == SKIP) return CONTINUE
        output(vm, cstring(vm.memory, ENGINE_BASE + vm.global16(0x4D3)))
        return CONTINUE
    }

    fun cursor(vm: ScriptVm): Boolean {
        vm.setGlobal8(0x421, 0)
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.evaluateKeep()
        vm.setGlobal8(0x437, vm.dx)
        vm.setGlobal8(0x438, vm.cx)
        return CONTINUE
    }

    fun cursorColumn(vm: ScriptVm): Boolean {
        vm.setGlobal8(0x421, 0)
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(0x437, vm.dx)
        return CONTINUE
    }

    // ------------------------------------------------------------------ array, seme casuale, cicli

    fun declareArray(vm: ScriptVm): Boolean {
        val start = vm.fetch16()
        val dimensions = vm.fetch8()
        val size = vm.fetch8()
        vm.setObject8(start - 1, dimensions)
        vm.setObject8(start - 2, size)
        for (dimension in 1..dimensions) vm.setObject16(start - 2 - 2 * dimension, vm.fetch16())
        return CONTINUE
    }

    // Senza valore il seme è il contatore del timer del BIOS (0040:006c).
    fun seed(vm: ScriptVm): Boolean {
        if (vm.evalItem() == SKIP) return CONTINUE
        vm.setGlobal16(0x4C9, if (vm.dx != 0) vm.dx else vm.memory.read16(0x46C))
        return CONTINUE
    }

    // Toglie 1 alla destinazione; se il risultato non è zero, salta all'inizio del ciclo.
    private fun loop(vm: ScriptVm, size: Int): Boolean {
        val start = vm.si
        vm.setGlobal16(0x4CF, start)
        val distance = offset(vm, size)
        vm.dx = 0xFFFF
        vm.lastAdd = 0
        if (destination(vm, destinationAdd) == SKIP) return CONTINUE
        if (vm.lastAdd != 0) vm.si = (start + size + distance) and 0xFFFF
        return CONTINUE
    }

    // ------------------------------------------------------------------ switch

    // Una tabella ordinata di n+1 coppie (chiave, offset); se la chiave manca si continua dopo la tabella.
    fun switchSorted(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        val value = signed16(vm.dx)
        val count = vm.fetch8()
        vm.si = (vm.si + 1) and 0xFFFE
        val end = (vm.si + 4 * (count + 1)) and 0xFFFF
        for (index in 0 until count + 1) {
            val key = vm.fetchSigned16()
            val distance = vm.fetchSigned16()
            if (value == key) {
                vm.si = (vm.si + distance) and 0xFFFF
                return CONTINUE
            }
            if (value < key) break
        }
        vm.si = end
        return CONTINUE
    }

    // Codice 0x486e: una parola di correzione, poi n+1 offset; fuori dai limiti (negativo o oltre n) si continua
    // dopo la tabella. DX resta 2*(valore+correzione) se si salta, valore+correzione altrimenti; CX si conserva.
    fun switchDense(vm: ScriptVm): Boolean {
        val savedCx = vm.cx
        if (vm.evaluate() == SKIP) return CONTINUE
        val count = vm.fetch8()
        if ((vm.si and 1) != 0) vm.si = (vm.si + 1) and 0xFFFF
        val biasAt = vm.si
        val index = (vm.dx + vm.memory.read16(vm.ds * 16 + biasAt)) and 0xFFFF
        vm.cx = savedCx
        if ((index and 0x8000) != 0 || index > count) {
            vm.dx = index
            vm.si = (biasAt + 4 + 2 * count) and 0xFFFF
            return CONTINUE
        }
        vm.dx = (2 * index) and 0xFFFF
        val entry = (biasAt + 2 + vm.dx) and 0xFFFF
        vm.si = (entry + vm.memory.read16(vm.ds * 16 + entry) + 2) and 0xFFFF
        return CONTINUE
    }
}
