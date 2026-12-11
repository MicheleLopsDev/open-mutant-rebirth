package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class SoundTest {
    // Lo script sta a 0x3000:0000.
    private val vm = ScriptVm(environmentAndTables().memory, GameFiles()).apply {
        ds = 0x3000
        si = 0
    }

    private fun script(vararg values: Int) {
        // Ogni valore è un'espressione costante a 16 bit in un gruppo.
        val bytes = values.flatMap { listOf(0x38, 0x02, it and 0xFF, it shr 8, 0x3A) }
        bytes.forEachIndexed { index, byte -> vm.memory.write8(0x30000 + index, byte) }
    }

    @Test
    fun `toneFade mette il tono sul primo canale e lo scrive nel registro`() {
        for (channel in Sound.CHANNELS) vm.setGlobal8(channel + 1, 0)
        script(127, 127, 500, 100)
        Sound.toneFade(vm)
        assertEquals(2, vm.global8(0x8FF))
        assertEquals(127, vm.global8(0x8FF + 1))
        assertEquals(500, vm.global16(0x8FF + 0xA))
        assertEquals(100, vm.global16(0x8FF + 4))
        assertEquals(
            listOf("tone channel=0 priority=127 mode=1 volume=127 pitch=500 duration=100 pitch_step=0 volume_step=-1"),
            vm.soundLog.map { it.describe() },
        )
    }

    @Test
    fun `una durata 0 non suona nulla`() {
        script(127, 127, 500, 0)
        Sound.toneFade(vm)
        assertEquals(emptyList(), vm.soundLog)
    }

    @Test
    fun `un campione nel registro ha i byte in esadecimale`() {
        val event = SoundEvent("sample", listOf("rate" to 10, "data" to byteArrayOf(1, 0x2F, -1)))
        assertEquals("sample rate=10 data=012fff", event.describe())
    }

    @Test
    fun `sampleTick ruota lo schema e prende il byte seguente quando esce un 1`() {
        // Il lettore a 0x5000:0000: uscita 0x20 e schema 0x80 a +2, dati a +0x80, passo 0x37 e contatore 0x100.
        val base = 0x50000
        vm.memory.write16(0x20, 0)
        vm.memory.write16(0x22, 0x5000)
        vm.memory.write16(base + 2, 0x8020)
        vm.memory.write16(base + 0xC, 0x80)
        vm.memory.write8(base + 0x80, 0x55)
        vm.memory.write16(base + 0x60, 1)
        vm.memory.write16(base + 0x64, 0x37)
        vm.memory.write16(base + 0x66, 0x100)
        assertEquals(TimerResult.PLAY, Interrupts.sampleTick(vm))
        assertEquals(0x0155, vm.memory.read16(base + 2))
        assertEquals(0x81, vm.memory.read16(base + 0xC))
        assertEquals(0x100 - 0x37, vm.memory.read16(base + 0x66))
    }

    @Test
    fun `alla fine dei dati l'ultima ripetizione ferma il lettore`() {
        val base = 0x50000
        vm.memory.write16(0x20, 0)
        vm.memory.write16(0x22, 0x5000)
        vm.setGlobal8(0x87E3, 1)
        vm.setGlobal8(0x574, 1)
        vm.memory.write16(base + 2, 0x8020)
        vm.memory.write16(base + 0xC, 0x80)
        vm.memory.write8(base + 0x80, 0)
        vm.memory.write16(base + 0x60, 1)
        assertEquals(TimerResult.STOPPED, Interrupts.sampleTick(vm))
        assertEquals(0, vm.global8(0x574))
        assertEquals(0, vm.global8(0x87E3))
        // Come nel riferimento, il lettore si ferma con 0x8af9 senza passare dal registro.
        assertEquals(emptyList(), vm.soundLog)
    }
}
