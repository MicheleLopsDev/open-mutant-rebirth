package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_expr.js (MIT).
// I codici di espressione: costanti, variabili, operatori, stringhe e domande al motore.
// DX è l'accumulatore e CX l'operando sinistro degli operatori binari; tutti e due sono registri che gli
// elementi annidati possono cambiare, quindi ogni operatore combina i registri come sono dopo l'operando
// destro, come fanno i gestori originali. I codici da 0xb0 in su sono le destinazioni di FlowStatements.
object Expressions {
    private const val ENGINE_BASE = MemoryLayout.ENGINE_BASE

    // Il risultato dell'espressione 0x78 per ogni tipo di display (gli altri valgono 2000).
    private val displayIndex = mapOf(2 to 0, 0x80 to 1, 3 to 2, 5 to 4)

    // I flag dei tasti che sostituiscono il joystick quando non c'è: indirizzo e bit.
    private val joystickKeys = listOf(0x706 to 1, 0x705 to 2, 0x704 to 4, 0x703 to 8, 0x702 to 0x80, 0x701 to 0x80)

    fun register(expressions: Array<Handler?>) {
        expressions[0x00] = { vm -> vm.dx = vm.fetchSigned8() and 0xFFFF; CONTINUE }
        expressions[0x02] = { vm -> vm.dx = vm.fetch16(); CONTINUE }
        expressions[0x04] = ::literal
        registerLoadGroup(expressions, 0x06) { vm -> Pair(vm.bp, vm.fetch16()) }
        registerLoadGroup(expressions, 0x12) { vm -> Pair(vm.bp, vm.fetch8()) }
        registerLoadGroup(expressions, 0x1E) { vm -> Pair(vm.global16(0x473), vm.fetch16()) }
        for ((code, kind) in listOf(0x2A to ValueKind.BYTE, 0x2C to ValueKind.WORD, 0x2E to ValueKind.STRING)) {
            expressions[code] = { vm -> loadFromHandle(vm, kind) }
        }
        for ((code, kind) in listOf(0x30 to ValueKind.STRING, 0x32 to ValueKind.BYTE, 0x34 to ValueKind.WORD)) {
            expressions[code] = { vm -> loadArrayFromHandle(vm, kind) }
        }
        expressions[0x36] = { vm ->
            vm.dx = vm.cx
            vm.cx = vm.pop()
            CONTINUE
        }
        expressions[0x38] = { vm -> FlowStatements.evalLoop(vm) }
        val end: Handler = { SKIP }
        expressions[0x3A] = end
        expressions[0xE4] = end
        val push: Handler = { vm ->
            vm.push(vm.dx)
            CONTINUE
        }
        expressions[0x40] = push
        expressions[0xE0] = push
        expressions[0xE2] = ::indexedStore
        registerBinaryOperators(expressions)
        registerUnaryOperators(expressions)
        expressions[0x64] = ::random
        expressions[0x70] = ::hashed
        expressions[0x6A] = { vm -> vm.dx = vm.global8(0x689); CONTINUE }
        expressions[0x6E] = ::joystick
        expressions[0x72] = ::receive
        // Lo stato dei tasti Shift, Ctrl e Alt del BIOS (INT 16h); senza, 0x0d.
        expressions[0x74] = { vm -> vm.dx = vm.shiftFlags ?: 0x0D; CONTINUE }
        expressions[0x76] = ::systemInfo
        expressions[0x78] = { vm -> vm.dx = 2000 + (displayIndex[vm.global16(0x24)] ?: 0); CONTINUE }
        // L'originale aspetta che un tasto sia premuto e rilasciato.
        expressions[0x7A] = { vm -> vm.dx = vm.global8(0x689); CONTINUE }
        // L'unità "C".
        expressions[0xA0] = { vm -> vm.dx = 0x43; CONTINUE }
        expressions[0xA2] = { vm -> vm.dx = vm.global8(0x534); CONTINUE }
        expressions[0xA4] = ::cpuSpeed
        expressions[0xA8] = { vm -> vm.dx = vm.global16(0x516); CONTINUE }
        registerStringFunctions(expressions)
    }

    // ------------------------------------------------------------------ costanti e stringhe

    // Scrive text e uno zero finale nel buffer corrente delle stringhe cs:[cs:[0x4d3]].
    fun toBuffer(vm: ScriptVm, text: ByteArray) {
        val linear = ENGINE_BASE + vm.global16(0x4D3)
        text.forEachIndexed { index, byte -> vm.memory.write8(linear + index, byte.toInt()) }
        vm.memory.write8(linear + text.size, 0)
    }

    private fun literal(vm: ScriptVm): Boolean {
        val text = FlowStatements.cstring(vm.memory, vm.linear())
        vm.si = (vm.si + text.size + 1) and 0xFFFF
        toBuffer(vm, text)
        return CONTINUE
    }

    // ------------------------------------------------------------------ variabili

    private fun setDxSigned8(vm: ScriptVm, byte: Int) {
        vm.dx = signed8(byte) and 0xFFFF
    }

    // Sei codici di lettura: byte, parola, stringa, elemento di stringa, di byte, di parola.
    private fun registerLoadGroup(expressions: Array<Handler?>, first: Int, operands: (ScriptVm) -> Pair<Int, Int>) {
        fun address(vm: ScriptVm, base: Int, offset: Int): Int = vm.es * 16 + ((base + offset) and 0xFFFF)

        expressions[first] = { vm ->
            val (base, offset) = operands(vm)
            setDxSigned8(vm, vm.memory.read8(address(vm, base, offset)))
            CONTINUE
        }
        expressions[first + 2] = { vm ->
            val (base, offset) = operands(vm)
            vm.dx = vm.memory.read16(address(vm, base, offset))
            CONTINUE
        }
        expressions[first + 4] = { vm ->
            val (base, offset) = operands(vm)
            toBuffer(vm, FlowStatements.cstring(vm.memory, address(vm, base, offset)))
            CONTINUE
        }
        expressions[first + 6] = { vm ->
            val (base, offset) = operands(vm)
            // Stranezza dell'originale: le forme sulle variabili dell'oggetto rimettono BX com'era.
            val keepBx = first == 0x06 || first == 0x12
            val savedBx = vm.bx
            val element = FlowStatements.element(vm, base, offset, ValueKind.STRING)
            if (keepBx) vm.bx = savedBx
            vm.dx = vm.lastMultiplyHigh
            toBuffer(vm, FlowStatements.cstring(vm.memory, address(vm, base, element)))
            CONTINUE
        }
        expressions[first + 8] = { vm ->
            val (base, offset) = operands(vm)
            val element = FlowStatements.element(vm, base, offset, ValueKind.BYTE)
            setDxSigned8(vm, vm.memory.read8(address(vm, base, element)))
            CONTINUE
        }
        expressions[first + 10] = { vm ->
            val (base, offset) = operands(vm)
            val element = FlowStatements.element(vm, base, offset, ValueKind.WORD)
            vm.dx = vm.memory.read16(address(vm, base, element))
            CONTINUE
        }
    }

    private fun loadFromHandle(vm: ScriptVm, kind: ValueKind): Boolean {
        val handle = vm.fetch16()
        val field = vm.fetch16()
        val address = vm.es * 16 + ((FlowStatements.handleRecord(vm, handle) + field) and 0xFFFF)
        when (kind) {
            ValueKind.BYTE -> setDxSigned8(vm, vm.memory.read8(address))
            ValueKind.WORD -> vm.dx = vm.memory.read16(address)
            ValueKind.STRING -> toBuffer(vm, FlowStatements.cstring(vm.memory, address))
        }
        return CONTINUE
    }

    private fun loadArrayFromHandle(vm: ScriptVm, kind: ValueKind): Boolean {
        val array = vm.fetch16()
        val handle = vm.fetch16()
        val base = FlowStatements.handleRecord(vm, handle)
        val element = FlowStatements.element(vm, base, array, kind)
        val address = vm.es * 16 + ((base + element) and 0xFFFF)
        when (kind) {
            ValueKind.BYTE -> setDxSigned8(vm, vm.memory.read8(address))
            ValueKind.WORD -> vm.dx = vm.memory.read16(address)
            ValueKind.STRING -> {
                vm.dx = vm.lastMultiplyHigh
                toBuffer(vm, FlowStatements.cstring(vm.memory, address))
            }
        }
        return CONTINUE
    }

    // ------------------------------------------------------------------ pila dei valori

    private fun indexedStore(vm: ScriptVm): Boolean {
        vm.bx = ScriptVm.VALUE_STACK
        vm.push(vm.dx)
        FlowStatements.evalLoop(vm)
        val code = vm.fetch8()
        val handler = FlowStatements.destinationStore[code] ?: throw NoSuchElementException("destination code 0x${hex(code, 2)}")
        return handler(vm)
    }

    // ------------------------------------------------------------------ operatori

    private fun binary(combine: (ScriptVm) -> Unit): Handler = { vm ->
        // Un operatore abbandonato: il gruppo continua.
        if (vm.evalNext() != SKIP) combine(vm)
        CONTINUE
    }

    private fun compare(test: (Int, Int) -> Boolean): (ScriptVm) -> Unit = { vm ->
        vm.dx = if (test(signed16(vm.cx), signed16(vm.dx))) 0xFFFF else 0
    }

    private fun registerBinaryOperators(expressions: Array<Handler?>) {
        val operators: List<Pair<Int, (ScriptVm) -> Unit>> = listOf(
            0x42 to { vm -> vm.dx = vm.dx and vm.cx },
            0x44 to { vm -> vm.dx = vm.dx or vm.cx },
            0x46 to { vm -> vm.dx = vm.dx xor vm.cx },
            0x48 to { vm -> vm.dx = (vm.dx xor vm.cx).inv() and 0xFFFF },
            0x4A to compare { left, right -> left == right },
            0x4C to compare { left, right -> left != right },
            0x4E to compare { left, right -> left <= right },
            0x50 to compare { left, right -> left >= right },
            0x52 to compare { left, right -> left < right },
            0x54 to compare { left, right -> left > right },
            0x56 to { vm -> vm.dx = (vm.dx + vm.cx) and 0xFFFF },
            0x58 to { vm ->
                vm.cx = (vm.cx - vm.dx) and 0xFFFF
                vm.dx = vm.cx
            },
            0x5A to { vm -> divide(vm, wantRemainder = true) },
            0x5C to { vm -> divide(vm, wantRemainder = false) },
            0x5E to { vm -> vm.dx = (signed16(vm.dx) * signed16(vm.cx)) and 0xFFFF },
        )
        for ((code, combine) in operators) expressions[code] = binary(combine)
    }

    // IDIV CX con DX:AX = dividend (32 bit in complemento a due, dato come numero senza segno) come lo esegue
    // un 80286 o successivo. Un quoziente fuori da -32768..32767 dà un errore di divisione: il gestore del gioco
    // 0x7731 sposta DX:AX a destra di due bit e torna alla stessa IDIV. Il gestore distingue DIV da IDIV con il
    // bit sbagliato, quindi per IDIV CX lo spostamento è logico, come per DIV.
    // Restituisce quoziente e resto, troncati verso lo zero.
    fun signedDivide(dividend: Long, divisor: Int): Pair<Int, Int> {
        var current = dividend
        while (true) {
            val numerator = if (current >= 0x80000000L) current - 0x100000000L else current
            var quotient = kotlin.math.abs(numerator) / kotlin.math.abs(divisor.toLong())
            if ((numerator < 0) != (divisor < 0)) quotient = -quotient
            if (quotient in -0x8000L..0x7FFFL) return Pair(quotient.toInt(), (numerator - quotient * divisor).toInt())
            current /= 4
        }
    }

    // Codici 0x5ad5 (resto) e 0x5ae7 (divisione): AX = CX, CWD, divisore CX = DX (0 diventa 1), IDIV.
    private fun divide(vm: ScriptVm, wantRemainder: Boolean) {
        val left = signed16(vm.cx)
        val right = signed16(vm.dx)
        vm.cx = if (right != 0) right and 0xFFFF else 1
        val (quotient, remainder) = signedDivide(left.toLong() and 0xFFFFFFFFL, signed16(vm.cx))
        vm.dx = (if (wantRemainder) remainder else quotient) and 0xFFFF
    }

    private fun registerUnaryOperators(expressions: Array<Handler?>) {
        expressions[0x60] = { vm -> vm.dx = -vm.dx and 0xFFFF; CONTINUE }
        expressions[0x62] = { vm ->
            vm.dx = if (vm.dx != 0x8000) kotlin.math.abs(signed16(vm.dx)) and 0xFFFF else 0x8000
            CONTINUE
        }
        expressions[0x66] = { vm ->
            vm.dx = if (vm.dx == 0) 0 else if ((vm.dx and 0x8000) != 0) 0xFFFF else 1
            CONTINUE
        }
        expressions[0x68] = { vm -> vm.dx = vm.dx.inv() and 0xFFFF; CONTINUE }
        expressions[0x6C] = { CONTINUE }
        expressions[0xA6] = { vm -> vm.dx = 0; CONTINUE }
    }

    // ------------------------------------------------------------------ numeri casuali

    // Il generatore congruenziale dell'originale.
    fun nextRandom(value: Int): Int = (value * 0x7AB7 + 0xF881) and 0xFFFF

    // Il seme cs:[0x4c9] avanza; il risultato è la parola alta del prodotto a 32 bit seme * DX.
    fun random(vm: ScriptVm): Boolean {
        val seed = nextRandom(vm.global16(0x4C9))
        vm.setGlobal16(0x4C9, seed)
        vm.dx = ((seed.toLong() * vm.dx) shr 16).toInt()
        return CONTINUE
    }

    private fun hashed(vm: ScriptVm): Boolean {
        var seed = vm.pop()
        seed = ((seed shr 6) or (seed shl 10)) and 0xFFFF
        vm.dx = ((nextRandom(seed).toLong() * vm.dx) shr 16).toInt()
        return CONTINUE
    }

    // ------------------------------------------------------------------ ingressi e domande al sistema

    // I bit del joystick; senza joystick e con DX esattamente 0 i flag dei tasti che lo sostituiscono;
    // altrimenti il byte del codice 0x6e stesso (un errore dell'originale).
    private fun joystick(vm: ScriptVm): Boolean {
        if (vm.global8(0x51A) != 0) {
            vm.dx = 0
            return CONTINUE
        }
        val stickPresent = if ((vm.dx and 0xFF) == 0) vm.global8(0x5B6E) else vm.global8(0x5B6F)
        if (stickPresent != 0) {
            vm.dx = vm.joystickBits?.invoke(vm.dx and 0xFF) ?: 0
            return CONTINUE
        }
        if (vm.dx != 0) {
            vm.dx = 0x6E
            return CONTINUE
        }
        var bits = 0
        for ((flag, bit) in joystickKeys) {
            if (vm.global8(flag) != 0) bits = bits or bit
        }
        vm.dx = bits
        return CONTINUE
    }

    // Il prossimo messaggio della coda dell'oggetto, o 0xffff se è vuota.
    private fun receive(vm: ScriptVm): Boolean {
        var read = vm.object16(-0x1E)
        if (read == vm.object16(-0x1C)) {
            vm.dx = 0xFFFF
            return CONTINUE
        }
        val classSegment = vm.memory.read16(vm.objectAddress(-0x14) + 2)
        val classOffset = vm.memory.read16(vm.objectAddress(-0x14))
        val size = vm.memory.read16(classSegment * 16 + classOffset + 0x16)
        vm.dx = vm.memory.read16(vm.es * 16 + ((vm.bp + read) and 0xFFFF))
        read = (read + 2) and 0xFFFF
        if (signed16(read) >= -0x34) read = (read - size) and 0xFFFF
        vm.setObject16(-0x1E, read)
        if (read == vm.object16(-0x1C)) vm.setObject8(-0x24, vm.object8(-0x24) and 0x7F)
        return CONTINUE
    }

    // Memoria libera per le classi e per gli oggetti (in KB), posti liberi nelle tabelle.
    // Lo spazio su disco e i casi rotti non sono modellati: 0x7fff.
    private fun systemInfo(vm: ScriptVm): Boolean {
        vm.dx = when (vm.dx) {
            0 -> (((vm.global16(0x40B) + (vm.global16(0x409) shr 4)) -
                (vm.global16(0x441) + (vm.global16(0x43F) shr 4))) shr 6) and 0xFFFF
            1 -> (((vm.global16(0x459) + (vm.global16(0x457) shr 4)) - vm.global16(0x451) -
                (vm.global16(0x44F) shr 4)) shr 6) and 0xFFFF
            2 -> (vm.global16(0x443) - vm.global16(0x445)) and 0xFFFF
            3 -> (vm.global16(0x451) - vm.global16(0x453)) and 0xFFFF
            else -> 0x7FFF
        }
        return CONTINUE
    }

    // Codice 0x5d80 -> 0x77f1: cs:[0x518]; tranne che con CGA (2) e monocromatico (0x80), moltiplicato per 2
    // (MUL: si tiene la parola bassa) e diviso per 3.
    private fun cpuSpeed(vm: ScriptVm): Boolean {
        val speed = vm.global16(0x518)
        val display = vm.global16(0x24)
        vm.dx = if (display == 2 || display == 0x80) speed else ((speed * 2) and 0xFFFF) / 3
        return CONTINUE
    }

    // ------------------------------------------------------------------ funzioni sulle stringhe

    private fun current(vm: ScriptVm): Int = ENGINE_BASE + vm.global16(0x4D3)

    private fun pushString(vm: ScriptVm, text: ByteArray) {
        vm.bx = (vm.bx - (text.size + 1)) and 0xFFFF
        text.forEachIndexed { index, byte -> vm.setGlobal8((vm.bx + index) and 0xFFFF, byte.toInt()) }
        vm.setGlobal8((vm.bx + text.size) and 0xFFFF, 0)
    }

    private fun popString(vm: ScriptVm): ByteArray {
        val bytes = mutableListOf<Byte>()
        while (true) {
            val character = vm.global8(vm.bx)
            vm.bx = (vm.bx + 1) and 0xFFFF
            if (character == 0) return bytes.toByteArray()
            bytes.add(character.toByte())
        }
    }

    // Scambia il buffer corrente con il secondario, poi valuta l'operando destro nel nuovo buffer corrente.
    private fun stringRight(vm: ScriptVm): Boolean {
        FlowStatements.swapBuffers(vm, 0x4D3, 0x4D5)
        return vm.evalItem()
    }

    // Come l'originale: si confrontano i caratteri con segno, per la lunghezza della prima stringa.
    private fun compareStrings(vm: ScriptVm): Int {
        val first = FlowStatements.cstring(vm.memory, ENGINE_BASE + vm.global16(0x4D5))
        val second = FlowStatements.cstring(vm.memory, current(vm))
        for (index in first.indices) {
            val a = first[index].toInt() and 0xFF
            val b = if (index < second.size) second[index].toInt() and 0xFF else 0
            if (a != b) return signed8(a) - signed8(b)
        }
        return 0
    }

    private fun registerStringFunctions(expressions: Array<Handler?>) {
        expressions[0x96] = { vm ->
            pushString(vm, FlowStatements.cstring(vm.memory, current(vm)))
            CONTINUE
        }
        expressions[0x7C] = ::left
        expressions[0x7E] = ::right
        expressions[0x80] = ::middle
        expressions[0x82] = { vm -> vm.dx = FlowStatements.cstring(vm.memory, current(vm)).size; CONTINUE }
        expressions[0x84] = { vm -> vm.dx = vm.memory.read8(current(vm)); CONTINUE }
        expressions[0x86] = { vm ->
            FlowStatements.formatNumber(vm, vm.dx, vm.global16(0x4D3))
            CONTINUE
        }
        expressions[0x88] = ::concatenate
        val comparisons: List<Pair<Int, (Int) -> Boolean>> = listOf(
            0x8A to { result -> result == 0 },
            0x8C to { result -> result != 0 },
            0x8E to { result -> result <= 0 },
            0x90 to { result -> result >= 0 },
            0x92 to { result -> result < 0 },
            0x94 to { result -> result > 0 },
        )
        for ((code, test) in comparisons) {
            expressions[code] = { vm ->
                if (stringRight(vm) != SKIP) vm.dx = if (test(compareStrings(vm))) 0xFFFF else 0
                CONTINUE
            }
        }
        expressions[0x98] = ::popSecondary
        expressions[0x9A] = ::value
        // Codice 0x5cef: cerca il file con il nome nel buffer corrente; DX = 0xffff se c'è, altrimenti 0.
        expressions[0x9C] = { vm ->
            vm.dx = if (IoStatements.find(vm, current(vm)).first) 0xFFFF else 0
            CONTINUE
        }
        expressions[0x9E] = { vm ->
            toBuffer(vm, byteArrayOf((vm.dx and 0xFF).toByte()))
            CONTINUE
        }
    }

    private fun left(vm: ScriptVm): Boolean {
        toBuffer(vm, popString(vm))
        vm.memory.write8(current(vm) + (vm.dx and 0xFF), 0)
        // Errore dell'originale: BX usato come variabile temporanea.
        vm.bx = vm.dx and 0xFF
        return CONTINUE
    }

    private fun right(vm: ScriptVm): Boolean {
        val text = popString(vm)
        val count = signed16(vm.dx)
        toBuffer(vm, if (count >= text.size) text else text.copyOfRange(minOf(text.size - count, text.size), text.size))
        return CONTINUE
    }

    private fun middle(vm: ScriptVm): Boolean {
        val start = vm.pop()
        val text = popString(vm)
        toBuffer(vm, text)
        val linear = current(vm)
        val character = if (start < text.size) text[start].toInt() and 0xFF else 0
        vm.memory.write8(linear, character)
        if (character != 0 && signed16(vm.dx) <= 1) vm.memory.write8(linear + 1, 0)
        vm.dx = (vm.dx - 2) and 0xFFFF
        return CONTINUE
    }

    private fun concatenate(vm: ScriptVm): Boolean {
        if (stringRight(vm) == SKIP) return CONTINUE
        FlowStatements.appendString(vm, current(vm), ENGINE_BASE + vm.global16(0x4D5))
        FlowStatements.swapBuffers(vm, 0x4D3, 0x4D5)
        return CONTINUE
    }

    private fun popSecondary(vm: ScriptVm): Boolean {
        FlowStatements.swapBuffers(vm, 0x4D3, 0x4D5)
        val text = popString(vm)
        val linear = ENGINE_BASE + vm.global16(0x4D5)
        text.forEachIndexed { index, byte -> vm.memory.write8(linear + index, byte.toInt()) }
        vm.memory.write8(linear + text.size, 0)
        return CONTINUE
    }

    // Il numero all'inizio della stringa corrente; CX = 1 se è negativo.
    private fun value(vm: ScriptVm): Boolean {
        val text = FlowStatements.cstring(vm.memory, current(vm))
        val negative = text.isNotEmpty() && text[0].toInt() == 0x2D
        var number = 0
        for (index in (if (negative) 1 else 0) until text.size) {
            val character = text[index].toInt() and 0xFF
            if (character !in 48..57) break
            number = (number * 10 + character - 48) and 0xFFFF
        }
        vm.dx = if (negative) -number and 0xFFFF else number
        vm.cx = if (negative) 1 else 0
        return CONTINUE
    }
}
