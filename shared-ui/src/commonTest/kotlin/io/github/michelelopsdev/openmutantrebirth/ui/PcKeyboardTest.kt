package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PcKeyboardTest {
    @Test
    fun `i tasti del gioco hanno lo scancode del PC`() {
        assertEquals(0x01, PcKeyboard.scancode(Key.Escape))
        assertEquals(0x1C, PcKeyboard.scancode(Key.Enter))
        assertEquals(0x39, PcKeyboard.scancode(Key.Spacebar))
        assertEquals(0x48, PcKeyboard.scancode(Key.DirectionUp))
        assertEquals(0x4B, PcKeyboard.scancode(Key.DirectionLeft))
        assertEquals(0x4D, PcKeyboard.scancode(Key.DirectionRight))
        assertEquals(0x50, PcKeyboard.scancode(Key.DirectionDown))
        assertEquals(0x2A, PcKeyboard.scancode(Key.ShiftLeft))
        assertEquals(0x1E, PcKeyboard.scancode(Key.A))
        assertEquals(0x0B, PcKeyboard.scancode(Key.Zero))
    }

    @Test
    fun `un tasto che il PC non ha non manda nulla`() {
        assertNull(PcKeyboard.scancode(Key.VolumeUp))
    }
}
