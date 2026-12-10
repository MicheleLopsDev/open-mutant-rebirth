package io.github.michelelopsdev.openmutantrebirth.content

import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles

// Un gioco finto con tre file, per provare verifica e installazione senza i file veri.
private val mainScript = byteArrayOf(1, 2, 3)
private val data = byteArrayOf(4, 5)

val testGame = SupportedGame(
    id = "prova",
    title = "Prova",
    platform = "MS-DOS",
    language = "en",
    version = 1,
    checkedFiles = listOf(
        CheckedFile("MAIN.IO", mainScript.size, sha256Hex(mainScript)),
        CheckedFile("CAC40.FIC", data.size, sha256Hex(data)),
    ),
    uncheckedFiles = listOf("SOS.FIC"),
)

fun testGameFiles(): GameFiles {
    val files = GameFiles()
    files.write("MAIN.IO", mainScript)
    files.write("CAC40.FIC", data)
    files.write("SOS.FIC", byteArrayOf(7))
    return files
}
