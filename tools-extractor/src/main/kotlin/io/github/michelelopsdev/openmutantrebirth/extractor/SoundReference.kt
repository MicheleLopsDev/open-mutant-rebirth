package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.KeyEvent
import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import io.github.michelelopsdev.openmutantrebirth.engine.SpeakerSound
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

// Il confronto del suono dello speaker con quello salvato da dump-sound.mjs (float32 little-endian a 44100 Hz, VGA).
object SoundReference {
    // I campioni dei primi frames frame dal nostro avvio.
    fun ourSamples(files: GameFiles, frames: Int, keys: List<KeyEvent> = emptyList()): FloatArray {
        val game = Game.start(files, Machine.DISPLAY_VGA)
        val sound = SpeakerSound(44100)
        game.observer = sound
        val chunks = mutableListOf<FloatArray>()
        repeat(frames) {
            game.pressKeys(keys)
            game.step()
            chunks += sound.take()
        }
        val all = FloatArray(chunks.sumOf { it.size })
        var at = 0
        for (chunk in chunks) {
            chunk.copyInto(all, at)
            at += chunk.size
        }
        return all
    }

    fun read(file: File): FloatArray {
        val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    // null se i campioni sono uguali, altrimenti cosa cambia.
    fun compare(expected: FloatArray, found: FloatArray): String? {
        if (expected.size != found.size) return "Numero di campioni diverso: attesi ${expected.size}, trovati ${found.size}."
        val first = expected.indices.firstOrNull { expected[it] != found[it] } ?: return null
        val worst = expected.indices.maxOf { abs(expected[it] - found[it]) }
        val count = expected.indices.count { expected[it] != found[it] }
        return "Primo campione diverso: ${first} (${"%.2f".format(first / 44100.0)} s), atteso ${expected[first]}, trovato " +
            "${found[first]}. Campioni diversi: $count, differenza massima $worst."
    }
}
