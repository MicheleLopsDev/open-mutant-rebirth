package io.github.michelelopsdev.openmutantrebirth.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Una scritta del gioco, come la stampa il motore. address è la classe e la posizione dentro la classe caricata,
// per ritrovarla; la chiave della traduzione è il testo (docs/18-traduzioni.md).
@Serializable
data class GameString(
    val address: String,
    val text: String,
    val context: String = "",
)

// Le scritte di un gioco in una lingua: strings_<lingua>.json.
@Serializable
data class TextCatalog(
    val game: String,
    val version: Int,
    val language: String,
    val strings: List<GameString>,
)

private val json = Json { prettyPrint = true }

fun parseTextCatalog(text: String): TextCatalog = json.decodeFromString(text)

fun TextCatalog.toJson(): String = json.encodeToString(this)

// Il carattere del gioco disegna alcuni segni in un posto diverso dall'ASCII: ";" è l'apostrofo, "@" il punto,
// "=" il trattino. Nel foglio si scrivono i segni veri, nel catalogo quelli del gioco.
object GameFont {
    // Lo spazio e i codici da 44 a 91 (maiuscole, cifre e alcuni segni): le sole lettere che il carattere ha.
    fun canDraw(char: Char): Boolean = char == ' ' || char.code in 44..91

    fun toReadable(gameText: String): String =
        gameText.map { char ->
            when (char) {
                ';' -> '\''
                '@' -> '.'
                '=' -> '-'
                else -> char
            }
        }.joinToString("")

    fun toGame(readable: String): String =
        readable.map { char ->
            when (char) {
                '\'' -> ';'
                '.' -> '@'
                '-' -> '='
                else -> char
            }
        }.joinToString("")
}
