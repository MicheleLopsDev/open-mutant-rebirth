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
    fun `la croce preme le frecce del PC e in diagonale i tasti delle diagonali`() {
        assertEquals(setOf(PcKeyboard.scancode(Key.DirectionRight)), TouchKeys.dpad(80f, 0f, 100f))
        assertEquals(setOf(PcKeyboard.scancode(Key.DirectionUp)), TouchKeys.dpad(0f, -80f, 100f))
        assertEquals(setOf(PcKeyboard.scancode(Key.MoveHome)), TouchKeys.dpad(-70f, -70f, 100f))
        assertEquals(setOf(PcKeyboard.scancode(Key.PageUp)), TouchKeys.dpad(70f, -70f, 100f))
        assertEquals(setOf(PcKeyboard.scancode(Key.MoveEnd)), TouchKeys.dpad(-70f, 70f, 100f))
        assertEquals(setOf(PcKeyboard.scancode(Key.PageDown)), TouchKeys.dpad(70f, 70f, 100f))
    }

    @Test
    fun `due frecce del gamepad tenute insieme diventano la diagonale e poi tornano freccia`() {
        val sent = mutableListOf<Pair<Int, Boolean>>()
        val combiner = ArrowCombiner { scancode, down -> sent += scancode to down }
        combiner.key(TouchKeys.UP, true)
        combiner.key(TouchKeys.RIGHT, true)
        combiner.key(TouchKeys.UP, false)
        combiner.key(TouchKeys.RIGHT, false)
        val expected = listOf(
            TouchKeys.UP to true,
            TouchKeys.UP to false, TouchKeys.UP_RIGHT to true,
            TouchKeys.UP_RIGHT to false, TouchKeys.RIGHT to true,
            TouchKeys.RIGHT to false,
        )
        assertEquals(expected, sent)
        assertEquals(false, combiner.key(TouchKeys.SHIFT, true))
    }

    @Test
    fun `il tastierino numerico e i tasti funzione arrivano come nel motore di riferimento`() {
        assertEquals(TouchKeys.UP_LEFT, PcKeyboard.scancode(Key.NumPad7))
        assertEquals(TouchKeys.DOWN_RIGHT, PcKeyboard.scancode(Key.NumPad3))
        assertEquals(TouchKeys.F1, PcKeyboard.scancode(Key.F1))
        assertEquals(TouchKeys.F3, PcKeyboard.scancode(Key.F3))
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
