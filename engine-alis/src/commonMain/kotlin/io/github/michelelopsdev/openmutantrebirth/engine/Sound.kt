package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/ops_io.js, parti "sound blocks", "tones", "digitised samples",
// "tone statements" e "sample and music statements" (MIT).
// Il suono come lo vede la memoria: le richieste cs:[0x535..0x53f], i tre canali dei toni, le variabili dei campioni
// cs:[0x574..0x599] e il lettore dei campioni sullo speaker, scritti come li scrive l'originale. Le porte non
// esistono e qui non suona nulla: ogni suono che parte o si ferma va nel registro vm.soundLog, che un'uscita audio
// può leggere.
object Sound {
    val CHANNELS = listOf(0x8FF, 0x90D, 0x91B)

    const val PLAYER_OUTPUT = 0x20 // byte +2 della copia del lettore all'inizio (mov ax,0aa20h a 0x8b4f)
    const val SPEAKER_PATTERNS = 0x8ADE // il byte di uscita per velocità 1..20
    const val DEVICE_DIVISORS = 0x8E40 // divisore del timer per velocità (indice 2 * velocità)
    const val DEVICE_HANDLER = 0x9006 // il gestore del timer del lettore della scheda audio
    const val OLD_TIMER = 0x87FA // il vettore del timer del gioco (offset, segmento)

    fun register(statements: Array<Handler?>) {
        statements[0x6B] = ::toneSlide
        statements[0x6C] = ::noise
        statements[0x6D] = ::toneFade
        statements[0x6E] = { vm -> evaluations(vm, 4); CONTINUE } // scheda audio che questa versione non usa
        statements[0x9D] = { vm -> playSound(vm, main = false) }
        statements[0x9E] = { vm -> playSound(vm, main = true) }
        statements[0x95] = { vm -> music(vm, main = false) }
        statements[0xAC] = { vm -> music(vm, main = true) }
        statements[0x96] = ::musicStop
        statements[0x97] = ::musicParameter
        statements[0x98] = ::musicVolume
        statements[0xA1] = { vm -> stopSample(vm); CONTINUE }
    }

    // Valuta count espressioni e scarta i risultati; false se un codice di fine le ha interrotte.
    fun evaluations(vm: ScriptVm, count: Int): Boolean {
        repeat(count) { if (vm.evaluate() == SKIP) return false }
        return true
    }

    // Aggiunge un suono al registro.
    fun log(vm: ScriptVm, event: String, vararg fields: Pair<String, Any>) {
        vm.soundLog += SoundEvent(event, fields.toList())
    }

    // ------------------------------------------------------------------ blocchi dei suoni

    // seg:off più l'offset a 32 bit hi:lo, normalizzato a un offset sotto 16, come 0x4dd0-0x4df8.
    fun farAdd(segment: Int, offset: Int, low: Int, high: Int): FarPointer {
        var total = offset + low
        var hi = high
        if (total > 0xFFFF) hi = (hi + 1) and 0xFFFF
        total = total and 0xFFFF
        val paragraphs = ((((hi and 0xFF) shl 8) or (hi shr 8)) shl 4) and 0xFFFF
        return FarPointer((segment + paragraphs + (total shr 4)) and 0xFFFF, total and 0xF)
    }

    // Codice 0x4dc0: il suono index della classe dell'oggetto (o di quella dell'oggetto 0 con cs:[0x492]).
    // Lascia DX = 4 * index, come l'originale.
    fun soundBlock(vm: ScriptVm, index: Int): FarPointer {
        val record = if (vm.global8(0x492) != 0) vm.global16(0x473) else vm.bp
        val address = vm.es * 16 + ((record - 0x14) and 0xFFFF)
        var pointer = FarPointer(vm.memory.read16(address + 2), vm.memory.read16(address))
        pointer = farAdd(pointer.segment, pointer.offset, far16(vm, pointer, 0xE), far16(vm, pointer, 0x10))
        pointer = farAdd(pointer.segment, pointer.offset, far16(vm, pointer, 0xC), far16(vm, pointer, 0xE))
        vm.dx = (4 * index) and 0xFFFF
        pointer = FarPointer(pointer.segment, (pointer.offset + vm.dx) and 0xFFFF)
        return farAdd(pointer.segment, pointer.offset, far16(vm, pointer, 0), far16(vm, pointer, 2))
    }

    private fun far8(vm: ScriptVm, pointer: FarPointer, plus: Int): Int =
        vm.memory.read8(pointer.segment * 16 + ((pointer.offset + plus) and 0xFFFF))

    private fun far16(vm: ScriptVm, pointer: FarPointer, plus: Int): Int =
        vm.memory.read16(pointer.segment * 16 + ((pointer.offset + plus) and 0xFFFF))

    // ------------------------------------------------------------------ toni

    // Codice 0x4cf9: mette la richiesta sul canale con la priorità più bassa (byte +1), a meno che sia più alta di
    // quella della richiesta; prima ferma un campione che suona con priorità non più alta.
    fun startTone(vm: ScriptVm) {
        var channel = CHANNELS[0]
        var lowest = signed8(vm.global8(channel + 1))
        for (other in CHANNELS.drop(1)) {
            if (lowest > signed8(vm.global8(other + 1))) {
                channel = other
                lowest = signed8(vm.global8(other + 1))
            }
        }
        val priority = vm.global8(0x535)
        if (lowest > signed8(priority)) return
        if (vm.global8(0x574) != 0 && signed8(priority) >= signed8(vm.global8(0x575))) stopSample(vm)
        vm.setGlobal8(channel, 0x80)
        vm.setGlobal8(channel + 1, priority)
        vm.setGlobal8(channel + 2, vm.global8(0x536))
        vm.setGlobal16(channel + 0xA, vm.global16(0x539))
        vm.setGlobal16(channel + 0xC, vm.global16(0x53B))
        vm.setGlobal8(channel + 7, vm.global8(0x53D))
        vm.setGlobal8(channel + 6, 0)
        if (vm.global8(0x87E0) != 0) {
            vm.setGlobal16(channel + 8, vm.global16(0x53F))
        } else {
            vm.setGlobal8(channel + 9, vm.global16(0x53F))
        }
        vm.setGlobal16(channel + 4, vm.global16(0x537))
        vm.setGlobal8(channel, 2)
        log(
            vm, "tone",
            "channel" to CHANNELS.indexOf(channel), "priority" to signed8(priority), "mode" to vm.global8(0x536),
            "volume" to vm.global8(0x53D), "pitch" to vm.global16(0x539), "duration" to vm.global16(0x537),
            "pitch_step" to signed16(vm.global16(0x53B)), "volume_step" to signed16(vm.global16(0x53F)),
        )
    }

    // ------------------------------------------------------------------ campioni digitalizzati

    private fun setTimerVector(vm: ScriptVm, segment: Int, offset: Int) {
        vm.memory.write16(0x20, offset)
        vm.memory.write16(0x22, segment)
    }

    // Codice 0x8827: fa partire il campione cs:[0x57a]:[0x57c] (lunghezza cs:[0x57e]) se la sua priorità cs:[0x535]
    // non è più bassa di quella di ogni canale e del campione che suona; velocità cs:[0x577] (1..20, altrimenti 10),
    // ripetizioni cs:[0x578].
    fun startSample(vm: ScriptVm) {
        val priority = vm.global8(0x535)
        for (address in listOf(0x900, 0x90E, 0x91C, 0x575)) {
            if (signed8(priority) < signed8(vm.global8(address))) return
        }
        vm.setGlobal8(0x575, priority)
        vm.setGlobal16(0x2CB1, 0)
        vm.setGlobal16(0x592, vm.global16(0x57E))
        vm.setGlobal16(0x594, vm.global16(0x578))
        vm.setGlobal8(0x596, vm.global8(0x577))
        vm.setGlobal16(0x58E, vm.global16(0x57A))
        vm.setGlobal16(0x590, vm.global16(0x57C))
        var rate = vm.global8(0x577)
        if (signed8(rate) !in 1..20) rate = 10
        vm.setGlobal8(0x577, rate)
        vm.setGlobal8(0x574, 1)
        val segment = vm.global16(0x57C)
        val offset = vm.global16(0x57A)
        var count = vm.global16(0x578)
        val device: String
        if (vm.global8(0x87E0) != 0) {
            devicePlay(vm)
            device = "sound device"
        } else {
            count = speakerPlay(vm, segment, offset, rate - 1, count)
            device = "speaker"
        }
        val length = vm.global16(0x57E)
        val data = mutableListOf<Byte>()
        for (k in 0x80 until maxOf(length, 0x80)) {
            val byte = vm.memory.read8(segment * 16 + ((offset + k) and 0xFFFF))
            if (byte == 0) break
            data += byte.toByte()
        }
        log(
            vm, "sample",
            "device" to device, "segment" to segment, "offset" to offset, "length" to length, "rate" to rate,
            "repeat" to count, "priority" to signed8(priority), "data" to data.toByteArray(),
        )
    }

    // Codice 0x8bdf (speaker): il lettore copiato all'inizio del campione seg:dx suona i byte da dx + 0x80 fino a
    // uno zero. L'avvio di questo motore non ha l'immagine del programma, quindi il codice del lettore non si copia:
    // si scrivono solo i campi che legge Interrupts.sampleTick. bx = velocità - 1, cx = ripetizioni (<= 0 vale
    // 0x7d00); restituisce le ripetizioni usate.
    fun speakerPlay(vm: ScriptVm, segment: Int, dx: Int, bx: Int, cx: Int): Int {
        fun put16(k: Int, value: Int) = vm.memory.write16(segment * 16 + ((dx + k) and 0xFFFF), value and 0xFFFF)
        vm.memory.write8(segment * 16 + ((dx + 2) and 0xFFFF), PLAYER_OUTPUT)
        val count = if (signed16(cx) <= 0) 0x7D00 else cx
        vm.setGlobal8(0x87E3, 1)
        setTimerVector(vm, segment, dx)
        vm.memory.write8(segment * 16 + ((dx + 3) and 0xFFFF), vm.global8(SPEAKER_PATTERNS + bx))
        put16(0x60, count)
        put16(0x0C, dx + 0x80)
        val low = IoStatements.pitByte(vm)
        put16(0x66, low or (IoStatements.pitByte(vm) shl 8))
        put16(0x64, if (signed16(IoStatements.cpuSpeed(vm)) > 0x64) 0x37 else 0x42)
        return count
    }

    // Codice 0x8e6a (scheda audio, cs:[0x87e0] != 0): misura la scheda, installa il gestore 0x9006 e scrive il
    // puntatore ai dati (campione + 0x80) e il divisore.
    fun devicePlay(vm: ScriptVm) {
        vm.setGlobal8(0x8D77, 0xFF)
        vm.setGlobal8(0x8D76, 0xFF)
        vm.setGlobal16(0x8D74, 0xFFFF)
        var low = IoStatements.pitByte(vm)
        vm.setGlobal16(0x597, low or (IoStatements.pitByte(vm) shl 8))
        low = IoStatements.pitByte(vm)
        val start = low or (IoStatements.pitByte(vm) shl 8)
        for (n in 0 until (1 shl 16)) { // attesa attiva di 0x952 conteggi del timer, senza scritture
            low = IoStatements.pitByte(vm)
            if (((start - (low or (IoStatements.pitByte(vm) shl 8))) and 0xFFFF) >= 0x952) break
        }
        setTimerVector(vm, MemoryLayout.ENGINE_SEGMENT, DEVICE_HANDLER)
        vm.setGlobal16(0x8E3C, vm.global16(0x57A) + 0x80)
        vm.setGlobal16(0x8E3E, vm.global16(0x57C))
        vm.setGlobal16(0x599, vm.global16(DEVICE_DIVISORS + 2 * vm.global8(0x577)))
    }

    // Codice 0x8af9: se il lettore dello speaker suona, rimette il vettore del timer del gioco e azzera
    // cs:[0x574], cs:[0x575], cs:[0x87e3].
    fun speakerStop(vm: ScriptVm): Boolean {
        if (vm.global8(0x87E3) == 0) return false
        setTimerVector(vm, vm.global16(OLD_TIMER + 2), vm.global16(OLD_TIMER))
        vm.setGlobal8(0x574, 0)
        vm.setGlobal8(0x575, 0)
        vm.setGlobal8(0x87E3, 0)
        return true
    }

    // Codice 0x8f7d: se suona un campione sulla scheda, rimette il vettore del timer e azzera cs:[0x574], cs:[0x575].
    fun deviceStop(vm: ScriptVm): Boolean {
        if (vm.global8(0x574) == 0) return false
        setTimerVector(vm, vm.global16(OLD_TIMER + 2), vm.global16(OLD_TIMER))
        vm.setGlobal8(0x574, 0)
        vm.setGlobal8(0x575, 0)
        return true
    }

    // Codice 0x88dd: ferma il campione sulla scheda o sullo speaker.
    fun stopSample(vm: ScriptVm) {
        val stopped = if (vm.global8(0x87E0) != 0) deviceStop(vm) else speakerStop(vm)
        if (stopped) log(vm, "sample stop")
    }

    // Quello che fa l'interrupt del timer quando il campione finisce.
    fun sampleFinished(vm: ScriptVm) {
        if (vm.global8(0x574) == 0) return
        stopSample(vm)
        if (vm.global8(0x574) != 0) throw EngineHang("cs:[0x574] is set by the music stub and nothing clears it")
    }

    // Codice 0x50d3: suona il blocco seg:off ([tipo, velocità, lunghezza, ..., dati a +16]; i tipi 1 e 2 sono
    // digitalizzati), se i campioni non sono spenti (cs:[0x51b]); una velocità 0 prende quella del blocco.
    fun playBlock(vm: ScriptVm, block: FarPointer) {
        if (vm.global8(0x51B) != 0) return
        val type = far8(vm, block, 0)
        if (type != 1 && type != 2) return
        if (vm.global8(0x577) == 0) vm.setGlobal8(0x577, far8(vm, block, 1))
        vm.setGlobal16(0x57E, far16(vm, block, 2) - 0x10)
        vm.setGlobal16(0x57A, block.offset + 0x10)
        vm.setGlobal16(0x57C, block.segment)
        startSample(vm)
    }

    // ------------------------------------------------------------------ istruzioni dei toni

    // Priorità, volume, altezza e durata in cs:[0x535], [0x53d], [0x539], [0x537]; false se interrotte.
    private fun toneRequest(vm: ScriptVm): Boolean {
        val stores = listOf<(Int) -> Unit>(
            { vm.setGlobal8(0x535, it) }, { vm.setGlobal8(0x53D, it) },
            { vm.setGlobal16(0x539, it) }, { vm.setGlobal16(0x537, it) },
        )
        for (store in stores) {
            if (vm.evaluate() == SKIP) return false
            store(vm.dx)
        }
        return true
    }

    // cs:[0x53f] = -(volume * 256 / durata); restituisce il resto. L'originale controlla ZF subito dopo DIV, che
    // lascia ZF = 1 dal `sub dx,dx` di prima: il passo è sempre -1, come nel riferimento.
    private fun fadeStep(vm: ScriptVm): Int {
        val volume = vm.global8(0x53D) shl 8
        val duration = vm.global16(0x537)
        vm.setGlobal16(0x53F, -1)
        return volume % duration
    }

    // 0x6b: tono con l'altezza che scivola; il quinto valore c'è solo se la durata non è 0.
    fun toneSlide(vm: ScriptVm): Boolean {
        if (!toneRequest(vm) || vm.dx == 0) return CONTINUE
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal16(0x53B, vm.dx)
        vm.setGlobal16(0x53F, 0)
        vm.setGlobal8(0x536, 1)
        startTone(vm)
        return CONTINUE
    }

    // 0x6c: rumore; non va sui canali dei toni ma suona il campione di rumore (cs:[0x586], o la copia più piano
    // cs:[0x58a] per volume <= 0x78; niente sotto 0x50) con una velocità presa dall'altezza.
    fun noise(vm: ScriptVm): Boolean {
        if (!toneRequest(vm) || vm.dx == 0) return CONTINUE
        vm.setGlobal16(0x53B, 0)
        fadeStep(vm)
        vm.setGlobal8(0x536, 3)
        val value = (0x7FFF - vm.global16(0x539)) and 0xFFFF
        val rate = minOf(value / 0x666 + 1, 0x14)
        vm.cx = 0x666
        vm.dx = value % 0x666
        if (signed16(vm.global16(0x53D)) < 0x50) return CONTINUE
        vm.setGlobal16(0x3A7, vm.si)
        vm.setGlobal8(0x577, rate)
        vm.setGlobal16(0x578, 1)
        val pointer = if (signed16(vm.global16(0x53D)) > 0x78) 0x586 else 0x58A
        playBlock(vm, FarPointer(vm.global16(pointer + 2), vm.global16(pointer)))
        return CONTINUE
    }

    // 0x6d: tono il cui volume scende fino a 0 nella sua durata.
    fun toneFade(vm: ScriptVm): Boolean {
        if (!toneRequest(vm) || vm.dx == 0) return CONTINUE
        vm.setGlobal16(0x53B, 0)
        vm.dx = fadeStep(vm)
        vm.setGlobal8(0x536, 1)
        startTone(vm)
        return CONTINUE
    }

    // ------------------------------------------------------------------ campioni e musica

    // 0x9d / 0x9e: suona il suono digitalizzato n della classe dell'oggetto o di quella dell'oggetto 0: suono,
    // priorità, un byte per cs:[0x53d], ripetizioni, velocità. DX, CX e BX tornano come erano.
    fun playSound(vm: ScriptVm, main: Boolean): Boolean {
        val saved = Triple(vm.dx, vm.cx, vm.bx)
        try {
            vm.setGlobal8(0x492, if (main) 1 else 0)
            if (vm.evaluate() == SKIP) return CONTINUE
            val index = vm.dx
            val stores = listOf<(Int) -> Unit>(
                { vm.setGlobal8(0x535, it) }, { vm.setGlobal8(0x53D, it) },
                { vm.setGlobal16(0x578, it) }, { vm.setGlobal8(0x577, it) },
            )
            for (store in stores) {
                if (vm.evaluate() == SKIP) return CONTINUE
                store(vm.dx)
            }
            vm.setGlobal16(0x3A7, vm.si)
            playBlock(vm, soundBlock(vm, index))
            return CONTINUE
        } finally {
            vm.dx = saved.first
            vm.cx = saved.second
            vm.bx = saved.third
        }
    }

    // 0x95 / 0xac: l'interfaccia del driver musicale, tolta da questa versione del gioco. Un blocco di tipo 0 o 3
    // scrive i parametri cs:[0x54a..0x552] e cs:[0x542]; il tipo 3 accende anche cs:[0x574]. Con gli altri
    // blocchi i cinque valori si valutano soltanto.
    fun music(vm: ScriptVm, main: Boolean): Boolean {
        vm.setGlobal8(0x492, if (main) 1 else 0)
        if (vm.evaluate() == SKIP) return CONTINUE
        val index = vm.dx
        val block = soundBlock(vm, index)
        val type = far8(vm, block, 0)
        if (type != 0 && type != 3) {
            evaluations(vm, 5)
            return CONTINUE
        }
        val offset = (block.offset + 6) and 0xFFFF
        vm.setGlobal16(0x54A, offset)
        vm.setGlobal16(0x54C, block.segment)
        for ((target, size, bias) in listOf(Triple(0x545, 1, 0), Triple(0x543, 1, 0), Triple(0x54E, 2, 0x10), Triple(0x552, 2, 0), Triple(0x550, 2, 0x10))) {
            if (vm.evaluate() == SKIP) return CONTINUE
            vm.dx = (vm.dx + bias) and 0xFFFF
            if (size == 1) vm.setGlobal8(target, vm.dx) else vm.setGlobal16(target, vm.dx)
        }
        val kind = vm.memory.read8(vm.global16(0x54C) * 16 + ((vm.global16(0x54A) - 6) and 0xFFFF))
        if (kind != 0) vm.setGlobal8(0x574, 1)
        vm.setGlobal8(0x542, 1)
        vm.cx = (vm.cx and 0xFF00) or vm.global8(0x545)
        log(
            vm, "music",
            "kind" to kind, "segment" to block.segment, "offset" to block.offset, "sound" to index,
            "p545" to vm.global8(0x545), "p543" to vm.global8(0x543), "p54e" to vm.global16(0x54E),
            "p552" to vm.global16(0x552), "p550" to vm.global16(0x550),
        )
        return CONTINUE
    }

    // 0x96 (0x5076): cs:[0x550] = valore + 0x10, cs:[0x54e] = 0, cs:[0x552] = 1, poi 0x88d0 azzera cs:[0x574] e
    // cs:[0x542] senza fermare il campione che suona.
    fun musicStop(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.dx = (vm.dx + 0x10) and 0xFFFF
        vm.setGlobal16(0x550, vm.dx)
        vm.setGlobal16(0x54E, 0)
        vm.setGlobal16(0x552, 1)
        vm.setGlobal8(0x574, 0)
        vm.setGlobal8(0x542, 0)
        log(vm, "music stop")
        return CONTINUE
    }

    // 0x97: cs:[0x87e8] = (valore & 0x7f) * 8 (il gioco non lo legge mai).
    fun musicParameter(vm: ScriptVm): Boolean {
        if (vm.evaluate() != SKIP) vm.setGlobal16(0x87E8, (vm.dx and 0x7F) shl 3)
        return CONTINUE
    }

    // 0x98: cs:[0x568] = cs:[0x545] = il byte basso (senza effetto in questa versione).
    fun musicVolume(vm: ScriptVm): Boolean {
        if (vm.evaluate() == SKIP) return CONTINUE
        vm.setGlobal8(0x568, vm.dx)
        vm.setGlobal8(0x545, vm.dx)
        return CONTINUE
    }
}

// Un suono nel registro: l'evento ("tone", "sample", "sample stop", "music", "music stop") e i suoi campi, nello
// stesso ordine del riferimento.
class SoundEvent(val event: String, val fields: List<Pair<String, Any>>) {
    fun value(name: String): Any? = fields.firstOrNull { it.first == name }?.second

    // Una riga di testo, uguale a quella che scrive dump-reference.mjs: i byte dei dati in esadecimale.
    fun describe(): String = (listOf(event) + fields.map { (name, value) ->
        val text = if (value is ByteArray) value.joinToString("") { hex(it.toInt() and 0xFF, 2) } else value.toString()
        "$name=$text"
    }).joinToString(" ")
}
