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
        val defaults = TouchLayout.defaults(2992, 1224, 536)
        assertEquals(TouchPosition(0.2f, 0.5f), TouchLayout.position(TouchLayout.DPAD, read.touchPositions, defaults))
        assertEquals(defaults[TouchLayout.SPACE], TouchLayout.position(TouchLayout.SPACE, read.touchPositions, defaults))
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
        val defaults = TouchLayout.defaults(2992, 1224, 536)
        for (key in TouchLayout.MENU_KEYS) assertEquals(0.2f, TouchLayout.position(key.id, emptyMap(), defaults).y)
    }

    // Il razr in orizzontale: 2992 x 1224 pixel a 3,275 pixel per dp, quindi 160 dp sono 524 pixel.
    @Test
    fun `sul razr il gioco resta a scala 6 e la croce sta nella banda nera di sinistra`() {
        assertEquals(6, ScreenLayout.gameScale(2992, 1224, 524))
        val band = ScreenLayout.band(2992, 1224, 524)
        assertEquals(536, band)
        val dpad = TouchLayout.defaults(2992, 1224, band).getValue(TouchLayout.DPAD)
        assertEquals(268f / 2992, dpad.x)
    }

    @Test
    fun `se la banda è troppo stretta il gioco scende di un passo`() {
        assertEquals(3, ScreenLayout.gameScale(1280, 720, 0))
        assertEquals(2, ScreenLayout.gameScale(1280, 720, 200))
        assertEquals(1, ScreenLayout.gameScale(100, 100, 400))
    }
}
