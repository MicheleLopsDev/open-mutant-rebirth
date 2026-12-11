package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/game.js (MIT).
// Il ciclo del gioco: Metal Mutant fatto girare frame per frame sul motore. Ogni frame è quello che fa lo
// scheduler dell'originale: una passata degli script su tutti gli oggetti, l'attesa del timer e la fine del frame,
// che aggiorna lo schermo. Tra una passata e l'altra si applicano gli interrupt del timer a 50 Hz.
//
// Il tempo: alla fine del frame l'originale aspetta che il timer abbia contato cs:[0x512] tick dalla fine del
// frame precedente. Qui un frame fa avanzare proprio i tick che servono (almeno uno), come su un PC abbastanza
// veloce da finire ogni passata e ogni fine del frame dentro un tick. Mentre un campione suona sullo speaker, un tick
// fa girare il lettore copiato finché passa al gestore del gioco, così il campione va avanti insieme al gioco.
class Game(val vm: ScriptVm) {
    var frame = 0
        private set
    var ticks = 0
        private set

    init {
        vm.shiftFlags = vm.memory.read8(0x417) // INT 16h AH=02h restituisce questo byte del BIOS
    }

    // Un tick del timer a 50 Hz: il gestore del gioco 0x70e1 o, mentre un campione suona sullo speaker, gli
    // interrupt del lettore fino a quello che passa a 0x70e1. Se l'interrupt passa al BIOS, gira anche il suo tick.
    fun tick() {
        ticks += 1
        while (true) {
            val segment = vm.memory.read16(0x22)
            val offset = vm.memory.read16(0x20)
            val result = if (segment == MemoryLayout.ENGINE_SEGMENT && offset == Interrupts.TIMER_HANDLER) {
                if (Interrupts.timerTick(vm)) TimerResult.TICK_AND_BIOS else TimerResult.TICK
            } else {
                Interrupts.sampleTick(vm)
            }
            if (result == TimerResult.TICK_AND_BIOS) Interrupts.biosTimer(vm)
            if (result != TimerResult.PLAY) return
        }
    }

    // Un frame: passata degli script, attesa di cs:[0x512] tick (0x2d1b), fine del frame. Restituisce i tick
    // che il frame ha richiesto.
    fun step(): Int {
        Scheduler.scriptPass(vm)
        var frameTicks = 0
        while (frameTicks == 0 || vm.global8(0x513) < vm.global8(0x512)) {
            tick()
            frameTicks += 1
        }
        FrameEnd.run(vm)
        frame += 1
        return frameTicks
    }

    // L'immagine mostrata: gli indici di colore (200 righe di 320 pixel) e i 16 colori RGB (48 byte); su CGA i
    // quattro colori della palette CGA 1.
    fun screen(): Screen {
        if (vm.global8(0x422) == 0) return Screen(Palette.cgaPage(vm.memory), Palette.cgaRgb(1))
        val video = vm.video ?: EgaVideo()
        // Senza una palette inviata vale quella del cambio di modo.
        val start = MemoryLayout.ENGINE_BASE + Palette.EGA_PALETTE_TABLE
        val sent = vm.palette ?: vm.memory.bytes.copyOfRange(start, start + 32)
        return Screen(video.page(EgaVideo.PAGE_DISPLAY), Palette.colours(vm.memory, sent))
    }

    companion object {
        const val TICK_SECONDS = 0.02 // il gioco programma il timer a 50 Hz

        fun start(files: GameFiles, display: Int = Machine.DISPLAY_EGA): Game = Game(Boot.bootVm(files, display))
    }
}

// Un'immagine dello schermo: pixels sono 320 x 200 indici di colore, colours 16 colori RGB uno dopo l'altro.
class Screen(val pixels: ByteArray, val colours: IntArray) {
    // I pixel come colori 0xAARRGGBB, opachi, riga per riga.
    fun argb(): IntArray = IntArray(pixels.size) { index ->
        val colour = (pixels[index].toInt() and 0x0F) * 3
        (0xFF shl 24) or (colours[colour] shl 16) or (colours[colour + 1] shl 8) or colours[colour + 2]
    }

    companion object {
        const val WIDTH = 320
        const val HEIGHT = 200
    }
}
