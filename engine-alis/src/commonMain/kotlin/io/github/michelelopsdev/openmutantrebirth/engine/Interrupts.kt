package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/interrupts.js (MIT).
// I gestori di interrupt del gioco: quello che fanno alla memoria tra una passata e l'altra.
// Le porte (speaker, timer, scheda audio, controller degli interrupt) non cambiano la memoria e restano fuori.
object Interrupts {
    const val TIMER_HANDLER = 0x70E1
    const val CALIBRATION_HANDLER = 0x85AB
    const val KEYBOARD_HANDLER = 0x78B6
    const val KEY_TABLE = 0x78B
    const val HELD_KEYS = 0x68B
    const val LAST_KEY = 0x689

    const val PLAYER_TICK_RELOAD = 0x5D2A // il contatore dei tick del lettore dei campioni riparte da qui

    // Tick del BIOS in 24 ore.
    const val DAY_TICKS = 0x1800B0

    // I tre canali dei toni: indirizzo del record e numero del canale.
    private val channels = listOf(Pair(0x8FF, 0), Pair(0x90D, 1), Pair(0x91B, 2))

    // Codice 0x70e1, un interrupt del timer a 50 Hz. Restituisce true quando l'originale passa
    // l'interrupt al gestore del BIOS (far cs:[0x529]) invece di chiuderlo da sé.
    fun timerTick(vm: ScriptVm): Boolean {
        // Il contatore dei frame si ferma a 0xff, non riparte da zero.
        val count = (vm.global8(0x513) + 1) and 0xFF
        vm.setGlobal8(0x513, if (count != 0) count else 0xFF)
        loudestChannel(vm)
        for ((record, number) in channels) {
            val state = vm.global8(record)
            if (state != 0 && (state and 0x80) == 0) channelStep(vm, record, number)
        }
        pointerFollow(vm)
        val left = (vm.global8(0x510) - 1) and 0xFF
        vm.setGlobal8(0x510, left)
        if (left != 0) return false
        vm.setGlobal8(0x510, vm.global8(0x511))
        return vm.global8(0x542) == 0
    }

    // Codice 0x7171: cs:[0x541] = il canale con la priorità (byte +1, con segno) più alta, il primo a parità.
    // Il terzo si confronta con la priorità del primo, a meno che abbia vinto il secondo.
    fun loudestChannel(vm: ScriptVm) {
        var best = vm.global8(0x900)
        vm.setGlobal8(0x541, 0)
        if (signed8(best) < signed8(vm.global8(0x90E))) {
            best = vm.global8(0x90E)
            vm.setGlobal8(0x541, 1)
        }
        if (signed8(best) < signed8(vm.global8(0x91C))) vm.setGlobal8(0x541, 2)
    }

    // Codice 0x719c: la durata (+4) scende, volume (+6) e altezza (+0xa) si spostano dei loro passi.
    // Il canale si ferma quando la durata finisce o una delle due somme diventa negativa.
    fun channelStep(vm: ScriptVm, record: Int, number: Int) {
        val duration = (vm.global16(record + 4) - 1) and 0xFFFF
        vm.setGlobal16(record + 4, duration)
        var stop = duration == 0
        if (!stop) {
            val volume = (vm.global16(record + 6) + vm.global16(record + 8)) and 0xFFFF
            if ((volume and 0x8000) != 0) {
                stop = true
            } else {
                vm.setGlobal16(record + 6, volume)
                val pitch = (vm.global16(record + 0xA) + vm.global16(record + 0xC)) and 0xFFFF
                if ((pitch and 0x8000) != 0) stop = true else vm.setGlobal16(record + 0xA, pitch)
            }
        }
        if (stop) {
            vm.setGlobal16(record + 6, 0)
            vm.setGlobal16(record + 0xA, 0)
            vm.setGlobal8(record + 1, 0)
            vm.setGlobal8(record + 2, 0)
            vm.setGlobal8(record, 0)
        }
        channelOutput(vm, record, number)
    }

    // Codice 0x8950: con la scheda audio (cs:[0x87e0]) si ricorda l'ultimo volume, altezza e modo inviati.
    // Lo speaker scrive solo sulle porte, quindi in memoria non lascia traccia.
    fun channelOutput(vm: ScriptVm, record: Int, number: Int) {
        if (vm.global8(0x574) != 0 || number != vm.global8(0x541)) return
        if (vm.global8(0x87E0) == 0) return
        val volume = vm.global8(record + 7)
        if (volume != vm.global8(0x8D76)) vm.setGlobal8(0x8D76, volume)
        val pitch = vm.global16(record + 0xA) shr 3
        if (pitch != vm.global16(0x8D74)) vm.setGlobal16(0x8D74, pitch)
        val mode = vm.global8(record + 2)
        if (mode != vm.global8(0x8D77)) {
            vm.setGlobal8(0x8D77, mode)
            if (mode == 0) {
                vm.setGlobal8(0x8D76, 0xFF)
                vm.setGlobal16(0x8D74, 0xFFFF)
            }
        }
    }

    // Codice 0x7a82: x, y e pulsanti del mouse in unità dello schermo; senza driver (cs:[0x51c]) tutti 0xffff.
    fun mousePosition(vm: ScriptVm): Triple<Int, Int, Int> {
        if (vm.global8(0x51C) != 0) return Triple(0xFFFF, 0xFFFF, 0xFFFF)
        var (x, y, buttons) = IoStatements.mouseRegisters(vm)
        if (vm.global8(0x422) != 1) x = x shr 1
        if (vm.global8(0x422) == 0) {
            x = (x + 1) and 0xFFFF
            y = (y + 1) and 0xFFFF
        }
        return Triple(x, y, buttons)
    }

    // Codice 0x549d: su EGA e VGA, con il puntatore visibile, lo sposta dove si trova il mouse.
    // Toglierlo e ridisegnarlo spetta al disegno, tramite pointerHide e pointerShow della VM.
    fun pointerFollow(vm: ScriptVm) {
        if (vm.global8(0x422) == 0 || (vm.global8(0x46C) and 0x80) != 0) return
        vm.setGlobal8(0x46D, vm.global8(0x46D) + 1)
        if (vm.global8(0x46D) == 0) {
            val (x, y) = mousePosition(vm)
            if (x != vm.global16(0x51F) || y != vm.global16(0x521)) {
                vm.pointerHide?.invoke()
                vm.setGlobal16(0x51F, x)
                vm.setGlobal16(0x521, y)
                vm.pointerShow?.invoke()
            }
        }
        vm.setGlobal8(0x46D, vm.global8(0x46D) - 1)
    }

    // Codice 0x85ab: legge il conteggio del canale 0 del timer in cs:[0x527] (prima il byte basso),
    // poi passa al BIOS.
    fun calibrationTick(vm: ScriptVm): Boolean {
        val low = IoStatements.pitByte(vm)
        vm.setGlobal16(0x527, low or (IoStatements.pitByte(vm) shl 8))
        return true
    }

    // Esegue il gestore a cui punta il vettore del timer, come fa l'hardware.
    // Restituisce true quando dopo tocca al gestore del BIOS.
    fun dispatchTimer(vm: ScriptVm): Boolean {
        val segment = vm.memory.read16(0x22)
        val offset = vm.memory.read16(0x20)
        if (segment == MemoryLayout.ENGINE_SEGMENT && offset == TIMER_HANDLER) return timerTick(vm)
        if (segment == MemoryLayout.ENGINE_SEGMENT && offset == CALIBRATION_HANDLER) return calibrationTick(vm)
        if (vm.global8(0x87E3) != 0) return sampleTick(vm) == TimerResult.TICK_AND_BIOS
        throw NotPortedYet("timer vector ${hex(segment, 4)}:${hex(offset, 4)}")
    }

    // Un interrupt del lettore dei campioni copiato a seg:p, il vettore del timer. La parola p+2 ha il byte di uscita
    // (basso) e lo schema della velocità (alto). A ogni interrupt lo schema ruota a sinistra: se il bit uscito è 0
    // lo schema si rimette a p+3, altrimenti si prende il byte seguente del campione (puntatore p+0xc). Un byte 0
    // finisce un giro: il puntatore torna a p+0x80 e le ripetizioni p+0x60 scendono; a 0 il campione si ferma
    // (0x8af9), un conteggio negativo resta (senza fine). Poi la parola p+0x66 scende di p+0x64: quando va sotto
    // zero riparte da 0x5d2a e gira il gestore del gioco 0x70e1 (circa 50 volte al secondo).
    fun sampleTick(vm: ScriptVm): TimerResult {
        val memory = vm.memory
        val segment = memory.read16(0x22)
        val p = memory.read16(0x20)
        val base = segment * 16
        fun read(k: Int): Int = memory.read16(base + ((p + k) and 0xFFFF))
        fun write(k: Int, value: Int) = memory.write16(base + ((p + k) and 0xFFFF), value)

        var pattern = read(2) shr 8
        val carry = pattern shr 7
        pattern = ((pattern shl 1) or carry) and 0xFF
        if (carry == 0) {
            memory.write8(base + ((p + 3) and 0xFFFF), pattern)
        } else {
            val pointer = read(0xC)
            val value = memory.read8(base + pointer)
            if (value != 0) {
                write(2, value or (pattern shl 8))
                write(0xC, pointer + 1)
            } else {
                write(0xC, p + 0x80)
                val count = (read(0x60) - 1) and 0xFFFF
                write(0x60, count)
                if (count == 0) {
                    Sound.speakerStop(vm)
                    return TimerResult.STOPPED
                }
                if (count and 0x8000 != 0) write(0x60, count + 1)
            }
        }
        val step = read(0x64)
        val counter = read(0x66)
        write(0x66, counter - step)
        if (counter >= step) return TimerResult.PLAY
        write(0x66, PLAYER_TICK_RELOAD)
        return if (timerTick(vm)) TimerResult.TICK_AND_BIOS else TimerResult.TICK
    }

    // Il gestore del timer del BIOS: il contatore 0040:006c cresce di uno; dopo 24 ore riparte da zero
    // e si alza il flag di mezzanotte 0040:0070.
    fun biosTimer(vm: ScriptVm) {
        val memory = vm.memory
        var ticks = memory.read16(0x46C) + memory.read16(0x46E) * 0x10000 + 1
        if (ticks >= DAY_TICKS) {
            ticks = 0
            memory.write8(0x470, 1)
        }
        memory.write16(0x46C, ticks and 0xFFFF)
        memory.write16(0x46E, ticks shr 16)
    }

    // Codice 0x78b6 per un byte del controller della tastiera: scancode, con 0x80 se il tasto si rilascia.
    // Premuto: cs:[0x68b + codice - 1] = 1 e, fino a 0x70, il tasto tradotto in cs:[0x689] (se non è 0xfe).
    // Rilasciato: si azzera; sul rilascio non c'è il controllo del limite, come nell'originale.
    // Poi il buffer della tastiera del BIOS si svuota.
    fun keyEvent(vm: ScriptVm, scancode: Int, down: Boolean = true) {
        val value = (if (down) scancode else scancode or 0x80) and 0xFF
        val index = ((value and 0x7F) - 1) and 0xFFFF
        if ((value and 0x80) == 0) {
            vm.setGlobal8((HELD_KEYS + index) and 0xFFFF, 1)
            if (index < 0x70) {
                val key = vm.global8(KEY_TABLE + index)
                if (key != 0xFE) vm.setGlobal8(LAST_KEY, key)
            }
        } else {
            vm.setGlobal8((HELD_KEYS + index) and 0xFFFF, 0)
            if (vm.global8((KEY_TABLE + index) and 0xFFFF) != 0xFE) vm.setGlobal8(LAST_KEY, 0)
        }
        vm.memory.write16(0x41A, vm.memory.read16(0x41C))
    }

    // Shift destro e sinistro, Ctrl, Alt; Bloc Scorr, Bloc Num, Bloc Maiusc, Ins.
    private val SHIFT_KEYS = mapOf(0x36 to 0x01, 0x2A to 0x02, 0x1D to 0x04, 0x38 to 0x08)
    private val LOCK_KEYS = mapOf(0x46 to 0x10, 0x45 to 0x20, 0x3A to 0x40, 0x52 to 0x80)

    // La parte del gestore della tastiera del BIOS (a cui passa 0x78b6) che il gioco vede: il byte dei tasti
    // speciali 0040:0017 che restituisce INT 16h AH=02h (espressione 0x74). Shift, Ctrl e Alt accendono il loro bit
    // finché sono premuti; i quattro tasti di blocco lo cambiano a ogni pressione.
    fun biosKeyboard(vm: ScriptVm, scancode: Int, down: Boolean = true) {
        var flags = vm.memory.read8(0x417)
        val code = scancode and 0x7F
        val shiftBit = SHIFT_KEYS[code]
        val lockBit = LOCK_KEYS[code]
        if (shiftBit != null) {
            flags = if (down) flags or shiftBit else flags and shiftBit.inv()
        } else if (lockBit != null && down) {
            flags = flags xor lockBit
        }
        vm.memory.write8(0x417, flags and 0xFF)
    }
}

// Com'è andato un interrupt del timer: il lettore dei campioni ha solo suonato (PLAY), il campione è finito
// (STOPPED), oppure ha girato il gestore del gioco 0x70e1, che ha chiuso l'interrupt (TICK) o l'ha passato al BIOS
// (TICK_AND_BIOS).
enum class TimerResult { PLAY, STOPPED, TICK, TICK_AND_BIOS }
