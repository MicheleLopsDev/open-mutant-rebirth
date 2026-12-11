package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// Portato da metal-mutant-web, engine/audio.js (MIT).
// Il suono dello speaker del PC: quello che il gioco manda allo speaker, trasformato in campioni per l'uscita audio.
//
// Senza scheda audio tutti i suoni vanno allo speaker, comandato da una linea: l'uscita del canale 2 del timer AND
// il bit 1 della porta 0x61; il bit 0 della porta 0x61 è il gate del canale 2. Il gioco scrive le porte in tre punti:
//  - 0x8950, chiamato dal gestore del timer a 50 Hz per ogni canale di tono, manda il canale più forte (cs:[0x541])
//    quando non suona un campione (cs:[0x574] = 0): bit dei dati = volume +7 != 0; canale 2 a onda quadra con
//    divisore = altezza +0xa + 100; gate spento per modo +2 = 0, altrimenti acceso.
//  - Il lettore dei campioni: a ogni interrupt la copia del lettore scrive il suo byte di uscita (copia + 2): la
//    linea scende per byte + 1 colpi del timer, poi risale.
//  - 0x8af9, la fine di un campione, spegne lo speaker.
//
// Speaker tiene il canale 2 e i due bit della porta e trasforma le scritture nelle porte, a tempi in colpi del timer,
// nella linea dello speaker. SpeakerSound guarda ogni interrupt del timer di Game.tick, rifà le scritture nelle porte
// e dopo ogni tick a 50 Hz produce i campioni. Ogni campione è la media della linea nel suo intervallo; un filtro
// passa-alto a 10 Hz toglie il livello fisso, come fa l'accoppiamento di uno speaker.

const val PIT_HZ = 1193182.0 // l'orologio del timer
private const val GAIN = 0.5 // il livello di uscita di un'escursione piena dello speaker
private const val HIGHPASS_HZ = 10.0
private const val GAME_DIVISOR = 0x5D2A // il divisore del canale 0 del timer per il tick a 50 Hz
private const val TONE_BIAS = 100 // 0x89a8: il divisore è l'altezza + 0x64
private const val DIVISOR_CACHE = 0x8993 // 0x8995 salta un divisore uguale a questa parola
private const val LOUDEST = 0x541 // il canale che manda 0x8950
private const val SAMPLE_PLAYS = 0x574 // un campione sta suonando
private const val PLAYER_BYTE = 2 // copia del lettore + 2: il byte di uscita del prossimo interrupt
private const val PLAYER_PERIOD = 0x64 // copia del lettore + 0x64: il divisore del canale 0

// Un tratto della linea da start a end: un livello fisso, un'onda quadra (primo periodo da firstPeriod, lungo
// length colpi) o un treno di periodi del lettore (period colpi, il livello medio di ognuno in levels).
sealed class LinePiece(val start: Double, val end: Double) {
    class Level(start: Double, end: Double, val level: Double) : LinePiece(start, end)
    class Square(start: Double, end: Double, val firstPeriod: Double, val length: Double) : LinePiece(start, end)
    class Train(start: Double, end: Double, val period: Double, val levels: DoubleArray) : LinePiece(start, end)
}

// Il canale 2 del timer e i bit 0 (gate) e 1 (dati) della porta 0x61, comandati da scritture a tempi in colpi del
// timer. La linea vale 1 mentre l'uscita del canale 2 e il bit dei dati sono alti. Il canale 2 lavora nel modo 3
// (onda quadra: alta per ceil(N/2) colpi, bassa per il resto di N, ripartita da una parola di controllo o da un gate
// che sale; alta col gate basso o senza conteggio) o nel modo 0 (bassa dalla parola di controllo o dalla scrittura
// del conteggio fino a N + 1 colpi dopo, poi alta). Un conteggio 0 vale 65536.
class Speaker {
    private var gate = false
    private var data = false
    private var mode = 3
    private var twoBytes = true
    private var highNext = false
    private var low = 0
    private var count: Int? = null
    private var loadTime = 0.0
    private var closedUntil = 0.0
    private var trainPeriod = 0.0
    private var trainLevels: MutableList<Double>? = null
    private var pieces = mutableListOf<LinePiece>()

    val gateOn: Boolean get() = gate
    val dataOn: Boolean get() = data

    // La porta 0x61 al tempo t: il gate (bit 0) e i dati (bit 1).
    fun port61(t: Double, gate: Boolean, data: Boolean) {
        if (gate == this.gate && data == this.data) return
        close(t)
        if (gate && !this.gate && mode == 3) loadTime = t // un gate che sale fa ripartire l'onda
        this.gate = gate
        this.data = data
    }

    // Una parola di controllo per il canale 2 (porta 0x43): il modo e se il conteggio si scrive in due byte.
    fun control2(t: Double, mode: Int, twoBytes: Boolean) {
        close(t)
        this.mode = mode
        this.twoBytes = twoBytes
        highNext = false
        count = null
    }

    // Un byte del conteggio del canale 2 (porta 0x42); il conteggio si carica con l'ultimo byte.
    fun out42(t: Double, value: Int) {
        if (twoBytes && !highNext) {
            low = value
            highNext = true
            return
        }
        close(t)
        highNext = false
        count = if (twoBytes) low or (value shl 8) else value
        loadTime = t
    }

    // Il byte di uscita di un interrupt del lettore, scritto al tempo t, period colpi prima del prossimo. Con il
    // lettore pronto (modo 0, un byte, gate e dati accesi) aggiunge un periodo al treno, o ne comincia un altro.
    fun pulse(t: Double, value: Int, period: Double) {
        if (mode != 0 || twoBytes || !(gate && data)) {
            out42(t, value)
            return
        }
        val lowTime = if (value != 0) value + 1.0 else 65537.0
        val level = 1.0 - min(lowTime, period) / period
        val levels = trainLevels
        if (levels == null || trainPeriod != period || t != closedUntil + levels.size * period) {
            close(t)
            trainPeriod = period
            trainLevels = mutableListOf()
        }
        trainLevels!!.add(level)
        count = value
        loadTime = t
    }

    // 0x8bdf: gate e dati accesi, canale 2 nel modo 0 con un conteggio di un byte.
    fun sampleStart(t: Double) {
        port61(t, gate = true, data = true)
        control2(t, 0, twoBytes = false)
    }

    // 0x8af9: gate e dati spenti.
    fun sampleStop(t: Double) = port61(t, gate = false, data = false)

    // Trasforma la linea fino al tempo t in tratti: il treno in sospeso fin dove arrivano i suoi periodi, poi lo stato
    // del canale e dei bit della porta.
    private fun close(t: Double) {
        var start = closedUntil
        val levels = trainLevels
        if (levels != null) {
            trainLevels = null
            val n = min(levels.size.toDouble(), ceil((t - start) / trainPeriod)).toInt()
            val end = min(t, start + n * trainPeriod)
            if (n > 0 && end > start) {
                pieces += LinePiece.Train(start, end, trainPeriod, levels.subList(0, n).toDoubleArray())
                start = end
            }
        }
        if (t > start) statePieces(start, t)
        closedUntil = max(closedUntil, t)
    }

    // I tratti da a a b mentre le porte non cambiano.
    private fun statePieces(a: Double, b: Double) {
        val loaded = count
        if (!data) {
            pieces += LinePiece.Level(a, b, 0.0)
        } else if (mode == 3) {
            if (gate && loaded != null) {
                pieces += LinePiece.Square(a, b, loadTime, (if (loaded == 0) 0x10000 else loaded).toDouble())
            } else {
                pieces += LinePiece.Level(a, b, 1.0)
            }
        } else if (loaded == null) {
            pieces += LinePiece.Level(a, b, 0.0)
        } else {
            val end = loadTime + (if (loaded == 0) 0x10000 else loaded) + 1
            if (a < end) pieces += LinePiece.Level(a, min(b, end), 0.0)
            if (b > end) pieces += LinePiece.Level(max(a, end), b, 1.0)
        }
    }

    // Chiude al tempo t e consegna i tratti raccolti finora.
    fun takePieces(t: Double): List<LinePiece> {
        close(t)
        val taken = pieces
        pieces = mutableListOf()
        return taken
    }
}

// u modulo n positivo, anche per u negativi e con la virgola: 0 <= risultato < n.
private fun modulo(u: Double, n: Double): Double = u - floor(u / n) * n

// L'integrale della linea dall'inizio dei tratti fino a ognuno dei tempi ordinati queries.
fun integrate(pieces: List<LinePiece>, queries: DoubleArray): DoubleArray {
    val out = DoubleArray(queries.size)
    var accumulated = 0.0
    var lo = 0
    for (piece in pieces) {
        var hi = lo
        while (hi < queries.size && queries[hi] <= piece.end) hi++
        when (piece) {
            is LinePiece.Level -> {
                for (i in lo until hi) out[i] = accumulated + piece.level * (queries[i] - piece.start)
                accumulated += piece.level * (piece.end - piece.start)
            }
            is LinePiece.Square -> {
                val n = piece.length
                val high = floor((n + 1) / 2)
                fun g(u: Double) = floor(u / n) * high + min(modulo(u, n), high)
                val base = g(piece.start - piece.firstPeriod)
                for (i in lo until hi) out[i] = accumulated + g(queries[i] - piece.firstPeriod) - base
                accumulated += g(piece.end - piece.firstPeriod) - base
            }
            is LinePiece.Train -> {
                val levels = piece.levels
                val period = piece.period
                val cumulative = DoubleArray(levels.size + 1)
                var sum = 0.0
                for (k in levels.indices) {
                    sum += levels[k]
                    cumulative[k + 1] = sum * period
                }
                fun g(u: Double): Double {
                    val i = min(floor(u / period).toInt(), levels.size - 1)
                    return cumulative[i] + levels[i] * (u - i * period)
                }
                for (i in lo until hi) out[i] = accumulated + g(queries[i] - piece.start)
                accumulated += g(piece.end - piece.start)
            }
        }
        lo = hi
    }
    for (i in lo until queries.size) out[i] = accumulated
    return out
}

// Chi guarda gli interrupt del timer di Game.tick: interrupt prima del gestore, interruptDone dopo.
interface TimerObserver {
    fun interrupt(vm: ScriptVm)
    fun interruptDone(vm: ScriptVm, result: TimerResult)
}

// Rifà quello che ogni interrupt del timer manda allo speaker e produce il suono dopo ogni tick a 50 Hz. take()
// restituisce i campioni prodotti dall'ultima chiamata (da -1 a 1).
class SpeakerSound(val rate: Int = 44100) : TimerObserver {
    private val speaker = Speaker()
    private var now = 0.0
    private var player = false
    private var stepped = listOf<Int>()
    private var rendered = 0L
    private var carry = 0.0
    private val r = exp(-2 * PI * HIGHPASS_HZ / rate)
    private var highpassX = 0.0
    private var highpassY = 0.0
    private val chunks = mutableListOf<FloatArray>()
    private var noiseState = 0x41L

    private fun memory8(vm: ScriptVm, address: Int) = vm.memory.read8(address)

    private fun memory16(vm: ScriptVm, address: Int) = vm.memory.read16(address)

    private fun global8(vm: ScriptVm, offset: Int) = memory8(vm, MemoryLayout.ENGINE_BASE + offset)

    private fun onGameHandler(vm: ScriptVm) =
        memory16(vm, 0x22) == MemoryLayout.ENGINE_SEGMENT && memory16(vm, 0x20) == Interrupts.TIMER_HANDLER

    private fun playerCopy(vm: ScriptVm) = memory16(vm, 0x22) * 16 + memory16(vm, 0x20)

    private fun playerPeriod(vm: ScriptVm): Double {
        val period = memory16(vm, playerCopy(vm) + PLAYER_PERIOD)
        return (if (period == 0) 0x10000 else period).toDouble()
    }

    // Prima di un interrupt: i canali di tono che il gestore farà avanzare e, per un interrupt del lettore, il byte
    // di uscita che scrive.
    override fun interrupt(vm: ScriptVm) {
        stepped = if (global8(vm, SAMPLE_PLAYS) != 0) {
            emptyList()
        } else {
            Sound.CHANNELS.indices.filter { n ->
                val state = global8(vm, Sound.CHANNELS[n])
                state != 0 && state and 0x80 == 0
            }
        }
        if (onGameHandler(vm)) {
            if (player) { // 0x8af9 è girato nella passata degli script
                speaker.sampleStop(now)
                player = false
            }
            return
        }
        if (!player) { // 0x8bdf è girato nella passata degli script
            speaker.sampleStart(now)
            player = true
        }
        speaker.pulse(now, memory8(vm, playerCopy(vm) + PLAYER_BYTE), playerPeriod(vm))
    }

    // Dopo l'interrupt: il tono (0x8950) del canale più forte tra quelli avanzati, la fine di un campione, il tempo
    // che avanza di un periodo del timer e il suono prodotto (tranne dopo un interrupt del lettore senza tick).
    override fun interruptDone(vm: ScriptVm, result: TimerResult) {
        val ticked = result == TimerResult.TICK || result == TimerResult.TICK_AND_BIOS
        if (ticked && stepped.isNotEmpty() && global8(vm, SAMPLE_PLAYS) == 0) {
            val loudest = global8(vm, LOUDEST)
            if (loudest in stepped) toneOutput(vm, Sound.CHANNELS[loudest])
        }
        if (result == TimerResult.STOPPED) { // l'ultimo byte del lettore: 0x8cf5 -> 0x8af9
            speaker.sampleStop(now)
            player = false
        }
        now += if (onGameHandler(vm)) GAME_DIVISOR.toDouble() else playerPeriod(vm)
        if (result != TimerResult.PLAY) render(now)
    }

    // La parte di 0x8950 per lo speaker, per il canale di tono a cs:channel.
    private fun toneOutput(vm: ScriptVm, channel: Int) {
        speaker.port61(now, speaker.gateOn, global8(vm, channel + 7) != 0) // 0x896f
        speaker.control2(now, 3, twoBytes = true) // 0x8995
        val pitch = memory16(vm, MemoryLayout.ENGINE_BASE + channel + 0xA)
        val divisor = (pitch + TONE_BIAS) and 0xFFFF
        if (divisor != memory16(vm, MemoryLayout.ENGINE_BASE + DIVISOR_CACHE)) {
            speaker.out42(now, divisor and 0xFF)
            speaker.out42(now, divisor shr 8)
        }
        val mode = global8(vm, channel + 2) // 0x89c0
        if (mode == 0) {
            speaker.port61(now, false, speaker.dataOn)
        } else if (!speaker.gateOn) {
            speaker.port61(now, true, speaker.dataOn)
            if (mode and 2 != 0) noiseDivisor(pitch)
        }
    }

    // Codice 0x89ed: altezza / 16 + 1, raddoppiata da 1 a 8 volte (il conteggio dalla porta 0x41 & 7, più 1) o fino
    // al bit 15, come nuovo divisore. La lettura della porta è una sequenza pseudo-casuale. Nessuna istruzione sceglie
    // questo modo.
    private fun noiseDivisor(pitch: Int) {
        noiseState = (noiseState * 1103515245L + 12345L) and 0xFFFFFFFFL
        val shifts = ((noiseState ushr 16) and 7).toInt() + 1
        var value = (pitch shr 4) + 1
        for (k in 0 until shifts) {
            value = (value shl 1) and 0xFFFF
            if (value and 0x8000 != 0) break
        }
        speaker.out42(now, value and 0xFF)
        speaker.out42(now, value shr 8)
    }

    // Produce i campioni che finiscono entro il tempo end.
    private fun render(end: Double) {
        val pieces = speaker.takePieces(end)
        val first = rendered
        val last = floor(end * rate / PIT_HZ).toLong()
        val n = max(0L, last - first).toInt()
        val queries = DoubleArray(n + 1)
        val width = PIT_HZ / rate
        for (k in 0 until n) queries[k] = min((first + 1 + k) * width, end)
        queries[n] = end
        val integral = integrate(pieces, queries)
        if (n > 0) {
            val x = DoubleArray(n)
            x[0] = (integral[0] + carry) / width
            for (k in 1 until n) x[k] = (integral[k] - integral[k - 1]) / width
            chunks += pcm(x)
            carry = integral[n] - integral[n - 1]
        } else {
            carry += integral[0]
        }
        rendered = max(last, first)
    }

    // Filtro passa-alto y[n] = x[n] - x[n-1] + r y[n-1], scalato tra -1 e 1.
    private fun pcm(x: DoubleArray): FloatArray {
        val out = FloatArray(x.size)
        var previousX = highpassX
        var previousY = highpassY
        for (k in x.indices) {
            previousY = x[k] - previousX + r * previousY
            previousX = x[k]
            out[k] = (previousY * GAIN).coerceIn(-1.0, 1.0).toFloat()
        }
        highpassX = previousX
        highpassY = previousY
        return out
    }

    // I campioni prodotti dall'ultima chiamata.
    fun take(): FloatArray {
        val all = FloatArray(chunks.sumOf { it.size })
        var at = 0
        for (chunk in chunks) {
            chunk.copyInto(all, at)
            at += chunk.size
        }
        chunks.clear()
        return all
    }
}
