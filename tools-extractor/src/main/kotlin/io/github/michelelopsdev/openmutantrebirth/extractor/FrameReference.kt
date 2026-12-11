package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo
import io.github.michelelopsdev.openmutantrebirth.engine.FrameEnd
import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.KeyEvent
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.Memory
import io.github.michelelopsdev.openmutantrebirth.engine.NotPortedYet
import io.github.michelelopsdev.openmutantrebirth.engine.ScriptVm
import java.io.File

// Il confronto della fine di un frame con il riferimento: si parte da memoria, registri e memoria video del
// riferimento prima della fine del frame, si esegue la nostra e si confrontano memoria e memoria video con quelle
// del riferimento dopo. null se coincidono.
class FrameReference(private val folder: File) {
    fun compareEnd(files: GameFiles, display: Int, frame: Int): String? {
        val name = "end-$display-$frame"
        val vm = ScriptVm(Memory(readImage(File(folder, "$name-before.bin.gz"))), files)
        VmState.read(File(folder, "$name.json")).restore(vm)
        val videoBefore = File(folder, "$name-video-before.bin.gz")
        if (videoBefore.isFile) vm.video = EgaVideo().also { readImage(videoBefore).copyInto(it.pixels) }
        FrameEnd.run(vm)
        val difference = ReferenceImage(readImage(File(folder, "$name-after.bin.gz"))).firstDifference(vm.memory.bytes)
        if (difference != null) return difference.describe()
        return compareVideo(vm.video, File(folder, "$name-video-after.bin.gz"))
    }

    // I primi frames frame dal nostro avvio, con Game.step: dopo ogni frame registrato memoria, registri, suoni, tick
    // del frame e memoria video si confrontano con il riferimento dopo la fine dello stesso frame. I frame senza
    // registrazione girano senza confronto. null se coincidono tutti.
    fun compareFrames(files: GameFiles, display: Int, frames: Int, keys: List<KeyEvent> = emptyList()): String? {
        val game = Game.start(files, display)
        for (frame in 0 until frames) {
            val name = "end-$display-$frame"
            game.pressKeys(keys)
            val ticks = try {
                game.step()
            } catch (missing: NotPortedYet) {
                return "frame $frame: identici fino al frame precedente, poi ${missing.message}"
            }
            val state = File(folder, "$name.json")
            if (!state.isFile) {
                game.vm.soundLog.clear()
                continue
            }
            val expectedTicks = Regex("\"ticks\"\\s*:\\s*(\\d+)").find(state.readText())?.groupValues?.get(1)?.toInt()
            val difference = ReferenceImage(readImage(File(folder, "$name-after.bin.gz"))).firstDifference(game.vm.memory.bytes)?.describe()
                ?: VmState.read(state).let { expected ->
                    val found = VmState.of(game.vm)
                    if (expected != found) "Stato diverso: atteso $expected, trovato $found." else null
                }
                ?: if (ticks != expectedTicks) "Tick del frame diversi: attesi $expectedTicks, trovati $ticks." else null
                ?: compareVideo(game.vm.video, File(folder, "$name-video-after.bin.gz"))
            if (difference != null) return "frame $frame: $difference"
            game.vm.soundLog.clear()
        }
        return null
    }

    private fun compareVideo(video: EgaVideo?, expectedFile: File): String? {
        if (!expectedFile.isFile) return if (video == null) null else "Memoria video creata, il riferimento non ce l'ha."
        if (video == null) return "Memoria video mancante."
        val expected = readImage(expectedFile)
        val found = video.pixels
        val first = expected.indices.firstOrNull { expected[it] != found[it] } ?: return null
        val count = expected.indices.count { expected[it] != found[it] }
        val byte = first / 8
        return "Memoria video diversa al byte 0x${byte.toString(16)}, pixel ${first % 8}: atteso colore ${expected[first]}, " +
            "trovato ${found[first]}. Pixel diversi in tutto: $count."
    }
}
