package io.github.michelelopsdev.openmutantrebirth.ui

// L'uscita audio della piattaforma: campioni mono da -1 a 1 alla frequenza data. Se è già piena di suono non
// ancora suonato i campioni nuovi si scartano, così il gioco non aspetta mai l'audio.
interface SoundPlayer {
    fun play(samples: FloatArray)
    fun close()
}

expect fun openSoundPlayer(rate: Int): SoundPlayer
