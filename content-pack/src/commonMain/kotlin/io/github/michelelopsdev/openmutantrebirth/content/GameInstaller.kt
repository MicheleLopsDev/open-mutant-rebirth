package io.github.michelelopsdev.openmutantrebirth.content

import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles

// Copia il gioco nella cartella dei dati dell'app, ma solo se è la versione supportata.
class GameInstaller(dataFolder: String, private val game: SupportedGame) {
    val gameFolder = "$dataFolder/games/${game.id}"
    private val propertiesPath = "$gameFolder/game.properties"

    // I file che il gioco scrive (il salvataggio SOS.FIC) stanno a parte: i file installati non cambiano mai.
    val savesFolder = "$dataFolder/saves/${game.id}"

    // game.properties si scrive per ultimo: se manca, l'installazione non è finita.
    fun isInstalled(): Boolean = fileExists(propertiesPath)

    fun install(files: GameFiles): VerificationResult {
        val result = GameVerifier(game).verify(files)
        if (result != VerificationResult.Recognized) return result

        for (name in game.requiredFileNames()) {
            writeFile("$gameFolder/$name", files.read(name)!!)
        }
        writeSettings(
            propertiesPath,
            mapOf("id" to game.id, "version" to game.version.toString(), "installedOn" to today()),
        )
        return result
    }

    // Rilegge i file del gioco installato, con sopra quelli che il gioco ha scritto.
    fun installedFiles(): GameFiles {
        val files = GameFiles()
        for (name in game.requiredFileNames()) {
            files.write(name, readFile("$gameFolder/$name") ?: error("Manca il file $name del gioco installato"))
        }
        for (name in fileNames(savesFolder).filterNot { it.endsWith(".tmp") }) {
            files.write(name, readFile("$savesFolder/$name")!!)
        }
        return files
    }

    // Tiene un file che il gioco ha scritto (null: il gioco l'ha cancellato).
    fun saveFile(name: String, content: ByteArray?) {
        val path = "$savesFolder/${name.uppercase()}"
        if (content == null) deleteFile(path) else writeFile(path, content)
    }
}
