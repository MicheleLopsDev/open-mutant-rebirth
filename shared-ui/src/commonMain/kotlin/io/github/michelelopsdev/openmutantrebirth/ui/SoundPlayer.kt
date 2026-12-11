package io.github.michelelopsdev.openmutantrebirth.ui

// L'uscita audio della piattaforma: campioni mono da -1 a 1 alla frequenza data. Se è già piena di suono non
// ancora suonato i campioni nuovi si scartano, così il gioco non aspetta mai l'audio.
interface SoundPlayer {
    fun play(samples: FloatArray)
    fun close()
}

expect fun openSoundPlayer(rate: Int): SoundPlayer

// I campioni a 16 bit con segno, come li vogliono sia il PC sia Android.
fun pcm16(samples: FloatArray): ShortArray =
    ShortArray(samples.size) { (samples[it].coerceIn(-1f, 1f) * 32767).toInt().toShort() }
