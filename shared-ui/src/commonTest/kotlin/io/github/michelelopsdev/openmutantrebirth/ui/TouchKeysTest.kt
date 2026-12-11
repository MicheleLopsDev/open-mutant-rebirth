package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals

class TouchKeysTest {
    @Test
    fun `al centro della croce non si preme nulla`() {
        assertEquals(emptySet(), TouchKeys.dpad(10f, -10f, 100f))
    }

    @Test
    fun `la croce preme le frecce del PC, due in diagonale`() {
        assertEquals(setOf(PcKeyboard.scancode(Key.DirectionRight)), TouchKeys.dpad(80f, 0f, 100f))
        assertEquals(setOf(PcKeyboard.scancode(Key.DirectionUp)), TouchKeys.dpad(0f, -80f, 100f))
        assertEquals(
            setOf(PcKeyboard.scancode(Key.DirectionLeft), PcKeyboard.scancode(Key.DirectionDown)),
            TouchKeys.dpad(-70f, 70f, 100f),
        )
    }

    @Test
    fun `i pulsanti a tocco mandano gli stessi tasti della tastiera`() {
        assertEquals(PcKeyboard.scancode(Key.Spacebar), TouchKeys.SPACE)
        assertEquals(PcKeyboard.scancode(Key.ShiftLeft), TouchKeys.SHIFT)
        assertEquals(PcKeyboard.scancode(Key.CtrlLeft), TouchKeys.CTRL)
        assertEquals(PcKeyboard.scancode(Key.AltLeft), TouchKeys.ALT)
        assertEquals(PcKeyboard.scancode(Key.Enter), TouchKeys.ENTER)
        assertEquals(PcKeyboard.scancode(Key.Escape), TouchKeys.ESCAPE)
        assertEquals(PcKeyboard.scancode(Key.Three), TouchKeys.THREE)
    }

    @Test
    fun `il gamepad manda gli stessi tasti dei pulsanti a tocco`() {
        assertEquals(TouchKeys.SPACE, PcKeyboard.scancode(Key.ButtonA))
        assertEquals(TouchKeys.SHIFT, PcKeyboard.scancode(Key.ButtonB))
        assertEquals(TouchKeys.CTRL, PcKeyboard.scancode(Key.ButtonX))
        assertEquals(TouchKeys.ALT, PcKeyboard.scancode(Key.ButtonY))
        assertEquals(TouchKeys.ENTER, PcKeyboard.scancode(Key.ButtonStart))
        assertEquals(TouchKeys.ESCAPE, PcKeyboard.scancode(Key.ButtonSelect))
    }
}
