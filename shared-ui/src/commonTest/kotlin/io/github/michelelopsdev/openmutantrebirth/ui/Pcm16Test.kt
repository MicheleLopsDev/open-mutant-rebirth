package io.github.michelelopsdev.openmutantrebirth.ui

import kotlin.test.Test
import kotlin.test.assertContentEquals

class Pcm16Test {
    // La stessa conversione per il PC e per AudioTrack su Android.
    @Test
    fun `i campioni diventano 16 bit con segno e quelli troppo forti si tagliano`() {
        val samples = floatArrayOf(0f, 1f, -1f, 0.5f, 2f, -2f)
        assertContentEquals(shortArrayOf(0, 32767, -32767, 16383, 32767, -32767), pcm16(samples))
    }
}
