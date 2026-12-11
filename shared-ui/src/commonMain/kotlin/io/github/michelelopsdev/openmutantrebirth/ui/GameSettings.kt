package io.github.michelelopsdev.openmutantrebirth.ui

import io.github.michelelopsdev.openmutantrebirth.content.readSettings
import io.github.michelelopsdev.openmutantrebirth.content.writeSettings
import io.github.michelelopsdev.openmutantrebirth.engine.Machine

// Le scelte del giocatore nella finestra: suono, volume da 0 a 100 e scheda video emulata.
data class GameSettings(
    val muted: Boolean = false,
    val volume: Int = 80,
    val display: Int = Machine.DISPLAY_VGA,
) {
    fun toMap(): Map<String, String> = mapOf(
        "muted" to muted.toString(),
        "volume" to volume.toString(),
        "display" to (DISPLAY_NAMES[display] ?: "VGA"),
    )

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
            )
        }

        fun load(path: String): GameSettings = fromMap(readSettings(path))
    }
}

fun GameSettings.save(path: String) = writeSettings(path, toMap())
