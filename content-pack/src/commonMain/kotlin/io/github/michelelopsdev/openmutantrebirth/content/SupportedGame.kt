package io.github.michelelopsdev.openmutantrebirth.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Un file controllato: il gioco è quello giusto solo se nome, dimensione e impronta coincidono.
@Serializable
data class CheckedFile(
    val name: String,
    val size: Int,
    val sha256: String,
)

// La versione del gioco supportata (docs/07-versione-del-gioco.md). Si riconosce dai singoli file,
// mai dall'archivio che li contiene, perché ogni copia in giro sta in un archivio diverso.
@Serializable
data class SupportedGame(
    val id: String,
    val title: String,
    val platform: String,
    val language: String,
    val version: Int,
    val checkedFiles: List<CheckedFile>,
    // Servono al gioco ma cambiano giocando, per esempio SOS.FIC: basta che ci siano.
    val uncheckedFiles: List<String>,
) {
    fun requiredFileNames(): List<String> = checkedFiles.map { it.name } + uncheckedFiles
}

fun loadSupportedGame(): SupportedGame = parseSupportedGame(readResourceText("supported-game.json"))

fun parseSupportedGame(json: String): SupportedGame = Json.decodeFromString(json)
