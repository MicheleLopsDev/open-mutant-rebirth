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
}
