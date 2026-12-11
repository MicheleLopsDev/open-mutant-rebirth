package io.github.michelelopsdev.openmutantrebirth.ui

// Su Android il suono arriva più avanti (AudioTrack, vedi le decisioni aperte): per ora non suona nulla.
actual fun openSoundPlayer(rate: Int): SoundPlayer = object : SoundPlayer {
    override fun play(samples: FloatArray) = Unit

    override fun close() = Unit
}
