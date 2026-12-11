package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.ui.input.key.Key

// I tasti della tastiera del PC come scancode dell'insieme 1, quello che il gioco legge dal controller della tastiera.
object PcKeyboard {
    private val SCANCODES: Map<Key, Int> = buildMap {
        put(Key.Escape, 0x01)
        listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine, Key.Zero)
            .forEachIndexed { index, key -> put(key, 0x02 + index) }
        put(Key.Minus, 0x0C)
        put(Key.Equals, 0x0D)
        put(Key.Backspace, 0x0E)
        put(Key.Tab, 0x0F)
        listOf(Key.Q, Key.W, Key.E, Key.R, Key.T, Key.Y, Key.U, Key.I, Key.O, Key.P)
            .forEachIndexed { index, key -> put(key, 0x10 + index) }
        put(Key.Enter, 0x1C)
        put(Key.NumPadEnter, 0x1C)
        put(Key.CtrlLeft, 0x1D)
        put(Key.CtrlRight, 0x1D)
        listOf(Key.A, Key.S, Key.D, Key.F, Key.G, Key.H, Key.J, Key.K, Key.L)
            .forEachIndexed { index, key -> put(key, 0x1E + index) }
        put(Key.ShiftLeft, 0x2A)
        listOf(Key.Z, Key.X, Key.C, Key.V, Key.B, Key.N, Key.M)
            .forEachIndexed { index, key -> put(key, 0x2C + index) }
        put(Key.ShiftRight, 0x36)
        put(Key.AltLeft, 0x38)
        put(Key.AltRight, 0x38)
        put(Key.Spacebar, 0x39)
        put(Key.CapsLock, 0x3A)
        listOf(Key.F1, Key.F2, Key.F3, Key.F4, Key.F5, Key.F6, Key.F7, Key.F8, Key.F9, Key.F10)
            .forEachIndexed { index, key -> put(key, 0x3B + index) }
        put(Key.NumLock, 0x45)
        put(Key.ScrollLock, 0x46)
        put(Key.MoveHome, 0x47)
        put(Key.DirectionUp, 0x48)
        put(Key.PageUp, 0x49)
        put(Key.DirectionLeft, 0x4B)
        put(Key.DirectionRight, 0x4D)
        put(Key.MoveEnd, 0x4F)
        put(Key.DirectionDown, 0x50)
        put(Key.PageDown, 0x51)
        put(Key.Insert, 0x52)
        put(Key.Delete, 0x53)
        // Il tastierino numerico, come nel motore di riferimento: 7, 9, 1, 3 sono le diagonali.
        put(Key.NumPad7, 0x47)
        put(Key.NumPad8, 0x48)
        put(Key.NumPad9, 0x49)
        put(Key.NumPad4, 0x4B)
        put(Key.NumPad6, 0x4D)
        put(Key.NumPad1, 0x4F)
        put(Key.NumPad2, 0x50)
        put(Key.NumPad3, 0x51)
        // Il gamepad: la croce è già quella delle frecce; i pulsanti sono quelli a tocco.
        put(Key.ButtonA, 0x39)
        put(Key.ButtonB, 0x2A)
        put(Key.ButtonX, 0x1D)
        put(Key.ButtonY, 0x38)
        put(Key.ButtonStart, 0x1C)
        put(Key.ButtonSelect, 0x01)
        put(Key.ButtonL1, 0x02)
        put(Key.ButtonR1, 0x03)
    }

    fun scancode(key: Key): Int? = SCANCODES[key]
}
