package io.github.michelelopsdev.openmutantrebirth.ui

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine

// Sul PC: javax.sound.sampled della libreria standard, 16 bit con segno, mono. Senza scheda audio non suona nulla.
actual fun openSoundPlayer(rate: Int): SoundPlayer = JavaSoundPlayer(rate)

private class JavaSoundPlayer(rate: Int) : SoundPlayer {
    private val line: SourceDataLine? = try {
        val format = AudioFormat(rate.toFloat(), 16, 1, true, false)
        AudioSystem.getSourceDataLine(format).apply {
            open(format, rate / 4 * 2) // un quarto di secondo di suono in attesa
            start()
        }
    } catch (missing: LineUnavailableException) {
        null
    } catch (missing: IllegalArgumentException) {
        null
    }

    override fun play(samples: FloatArray) {
        val output = line ?: return
        val bytes = ByteArray(samples.size * 2)
        for (k in samples.indices) {
            val value = (samples[k] * 32767).toInt()
            bytes[2 * k] = value.toByte()
            bytes[2 * k + 1] = (value shr 8).toByte()
        }
        if (output.available() >= bytes.size) output.write(bytes, 0, bytes.size)
    }

    override fun close() {
        line?.close()
    }
}
