package io.github.michelelopsdev.openmutantrebirth.ui

import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import kotlin.test.Test
import kotlin.test.assertEquals

class GameSettingsTest {
    @Test
    fun `le impostazioni tornano uguali dopo essere state scritte`() {
        val settings = GameSettings(muted = true, volume = 35, display = Machine.DISPLAY_CGA)
        assertEquals(settings, GameSettings.fromMap(settings.toMap()))
    }

    @Test
    fun `senza impostazioni il suono è acceso e il display è VGA`() {
        assertEquals(GameSettings(false, 80, Machine.DISPLAY_VGA), GameSettings.fromMap(emptyMap()))
    }

    @Test
    fun `un valore sbagliato prende quello predefinito e il volume resta tra 0 e 100`() {
        val settings = GameSettings.fromMap(mapOf("muted" to "forse", "volume" to "250", "display" to "HERCULES"))
        assertEquals(GameSettings(false, 100, Machine.DISPLAY_VGA), settings)
    }

    @Test
    fun `i tasti a schermo spostati tornano dove li ha messi il giocatore`() {
        val settings = GameSettings(
            touchControls = false,
            touchOpacity = 40,
            touchPositions = mapOf(TouchLayout.DPAD to TouchPosition(0.2f, 0.5f)),
        )
        val read = GameSettings.fromMap(settings.toMap())
        assertEquals(settings, read)
        assertEquals(TouchPosition(0.2f, 0.5f), TouchLayout.position(TouchLayout.DPAD, read.touchPositions))
        assertEquals(TouchLayout.DEFAULTS[TouchLayout.SPACE], TouchLayout.position(TouchLayout.SPACE, read.touchPositions))
    }

    @Test
    fun `un tasto trascinato resta dentro lo schermo`() {
        assertEquals(TouchPosition(1f, 0f), TouchPosition(0.9f, 0.1f).moved(0.5f, -0.5f))
        assertEquals(null, TouchPosition.parse("mezzo"))
    }

    @Test
    fun `la trasparenza dei tasti resta tra 20 e 100 e ogni tasto del menu ha un posto`() {
        assertEquals(20, GameSettings.fromMap(mapOf("touchOpacity" to "5")).touchOpacity)
        assertEquals(60, GameSettings().touchOpacity)
        for (key in TouchLayout.MENU_KEYS) assertEquals(0.2f, TouchLayout.position(key.id, emptyMap()).y)
    }
}
