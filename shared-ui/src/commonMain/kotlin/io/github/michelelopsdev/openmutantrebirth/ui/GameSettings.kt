package io.github.michelelopsdev.openmutantrebirth.ui

import io.github.michelelopsdev.openmutantrebirth.content.readSettings
import io.github.michelelopsdev.openmutantrebirth.content.writeSettings
import io.github.michelelopsdev.openmutantrebirth.engine.Machine

// Le scelte del giocatore nella finestra: suono, volume da 0 a 100, scheda video emulata e, su Android, i tasti a
// schermo con le posizioni scelte trascinandoli (vedi TouchControls).
data class GameSettings(
    val muted: Boolean = false,
    val volume: Int = 80,
    val display: Int = Machine.DISPLAY_VGA,
    val touchControls: Boolean = true,
    val touchOpacity: Int = 60,
    val touchPositions: Map<String, TouchPosition> = emptyMap(),
) {
    fun toMap(): Map<String, String> = buildMap {
        put("muted", muted.toString())
        put("volume", volume.toString())
        put("display", DISPLAY_NAMES[display] ?: "VGA")
        put("touchControls", touchControls.toString())
        put("touchOpacity", touchOpacity.toString())
        for ((control, position) in touchPositions) put("touch.$control", "${position.x},${position.y}")
    }

    companion object {
        // Le schede che la finestra offre, nell'ordine dei pulsanti.
        val DISPLAY_NAMES = mapOf(Machine.DISPLAY_CGA to "CGA", Machine.DISPLAY_EGA to "EGA", Machine.DISPLAY_VGA to "VGA")

        // Un valore mancante o sbagliato prende quello predefinito.
        fun fromMap(values: Map<String, String>): GameSettings {
            val defaults = GameSettings()
            return GameSettings(
                muted = values["muted"]?.toBooleanStrictOrNull() ?: defaults.muted,
                volume = values["volume"]?.toIntOrNull()?.coerceIn(0, 100) ?: defaults.volume,
                display = DISPLAY_NAMES.entries.firstOrNull { it.value == values["display"] }?.key ?: defaults.display,
                touchControls = values["touchControls"]?.toBooleanStrictOrNull() ?: defaults.touchControls,
                touchOpacity = values["touchOpacity"]?.toIntOrNull()?.coerceIn(20, 100) ?: defaults.touchOpacity,
                touchPositions = values.mapNotNull { (name, value) ->
                    val control = name.removePrefix("touch.").takeIf { name.startsWith("touch.") }
                    val position = TouchPosition.parse(value)
                    if (control != null && position != null) control to position else null
                }.toMap(),
            )
        }

        fun load(path: String): GameSettings = fromMap(readSettings(path))
    }
}

fun GameSettings.save(path: String) = writeSettings(path, toMap())
