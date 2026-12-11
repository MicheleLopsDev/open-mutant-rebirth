package io.github.michelelopsdev.openmutantrebirth.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

// Su Android: AudioTrack in streaming, 16 bit con segno, mono, come JavaSoundPlayer sul PC.
actual fun openSoundPlayer(rate: Int): SoundPlayer = AndroidSoundPlayer(rate)

private class AndroidSoundPlayer(rate: Int) : SoundPlayer {
    private val track: AudioTrack? = try {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val minimum = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minimum, rate / 10 * 2)) // circa un decimo di secondo in attesa
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .apply { play() }
    } catch (unavailable: RuntimeException) {
        null
    }

    // WRITE_NON_BLOCKING (dalla API 23): scrive quello che ci sta e scarta il resto, così il gioco non aspetta.
    override fun play(samples: FloatArray) {
        val output = track ?: return
        val values = pcm16(samples)
        output.write(values, 0, values.size, AudioTrack.WRITE_NON_BLOCKING)
    }

    override fun close() {
        track?.release()
    }
}
