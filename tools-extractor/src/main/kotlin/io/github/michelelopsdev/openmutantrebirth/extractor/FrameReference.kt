package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo
import io.github.michelelopsdev.openmutantrebirth.engine.FrameEnd
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.Memory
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
