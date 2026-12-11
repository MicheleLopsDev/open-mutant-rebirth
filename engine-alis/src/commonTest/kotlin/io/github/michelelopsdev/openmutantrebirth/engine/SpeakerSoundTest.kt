package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class SpeakerSoundTest {
    @Test
    fun `con i dati spenti la linea resta bassa`() {
        val speaker = Speaker()
        val pieces = speaker.takePieces(100.0)
        assertEquals(0.0, integrate(pieces, doubleArrayOf(100.0))[0])
    }

    @Test
    fun `l'onda quadra del modo 3 sta alta per meta del periodo`() {
        val speaker = Speaker()
        speaker.control2(0.0, 3, twoBytes = true)
        speaker.out42(0.0, 100)
        speaker.out42(0.0, 0)
        speaker.port61(0.0, gate = true, data = true)
        val pieces = speaker.takePieces(1000.0)
        // Dieci periodi da 100 colpi, alti per 50 ciascuno.
        assertEquals(500.0, integrate(pieces, doubleArrayOf(1000.0))[0])
        assertEquals(50.0, integrate(pieces, doubleArrayOf(75.0))[0])
    }

    @Test
    fun `un byte del lettore tiene la linea bassa per byte + 1 colpi del suo periodo`() {
        val speaker = Speaker()
        speaker.sampleStart(0.0)
        speaker.pulse(0.0, 9, 40.0) // bassa 10 colpi su 40: livello medio 0,75
        speaker.pulse(40.0, 39, 40.0) // bassa tutto il periodo: livello 0
        val pieces = speaker.takePieces(80.0)
        assertEquals(30.0, integrate(pieces, doubleArrayOf(80.0))[0])
    }

    @Test
    fun `senza suoni i campioni sono zero`() {
        val sound = SpeakerSound(44100)
        val vm = ScriptVm(environmentAndTables().memory, GameFiles())
        vm.memory.write16(0x20, Interrupts.TIMER_HANDLER)
        vm.memory.write16(0x22, MemoryLayout.ENGINE_SEGMENT)
        sound.interrupt(vm)
        sound.interruptDone(vm, TimerResult.TICK)
        val samples = sound.take()
        assertEquals(881, samples.size) // i campioni interi in 0x5d2a colpi del timer a 44100 Hz (881,5)
        assertEquals(0, samples.count { it != 0f })
    }
}
