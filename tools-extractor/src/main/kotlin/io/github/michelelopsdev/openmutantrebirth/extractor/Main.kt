package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.GameVerifier
import io.github.michelelopsdev.openmutantrebirth.content.VerificationResult
import io.github.michelelopsdev.openmutantrebirth.content.loadSupportedGame
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.content.sha256Hex
import io.github.michelelopsdev.openmutantrebirth.engine.environmentAndTables
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """Uso:
  --verify <cartella>       controlla che la cartella contenga la versione supportata di Metal Mutant
  --hashes <cartella>       stampa nome, dimensione e SHA-256 di ogni file, nel formato di supported-game.json
  --compare-memory <file>   confronta ambiente DOS e tabelle con l'immagine salvata dal riferimento"""

fun main(args: Array<String>) {
    if (args.size != 2) stopWith(USAGE)
    val path = File(args[1])
    when (args[0]) {
        "--verify" -> verify(folderOrStop(path))
        "--hashes" -> printHashes(folderOrStop(path))
        "--compare-memory" -> compareMemory(fileOrStop(path))
        else -> stopWith(USAGE)
    }
}

private fun stopWith(message: String): Nothing {
    println(message)
    exitProcess(1)
}

private fun folderOrStop(folder: File): File =
    if (folder.isDirectory) folder else stopWith("Non trovo la cartella ${folder.absolutePath}")

private fun fileOrStop(file: File): File =
    if (file.isFile) file else stopWith("Non trovo il file ${file.absolutePath}")

private fun verify(folder: File) {
    val game = loadSupportedGame()
    when (val result = GameVerifier(game).verify(readGameFolder(folder))) {
        VerificationResult.Recognized -> println("Riconosciuto: ${game.title}, ${game.platform}, lingua ${game.language}")
        is VerificationResult.MissingFiles -> println("Mancano: ${result.names.joinToString(", ")}")
        is VerificationResult.DifferentFiles -> println("Diversi: ${result.names.joinToString(", ")}")
    }
}

private fun printHashes(folder: File) {
    val files = readGameFolder(folder)
    for (name in files.names()) {
        val content = files.read(name)!!
        println("""{"name": "$name", "size": ${content.size}, "sha256": "${sha256Hex(content)}"},""")
    }
}

private fun compareMemory(file: File) {
    val difference = ReferenceImage.read(file).firstDifference(environmentAndTables().bytes)
    if (difference == null) {
        println("Identica al riferimento: ambiente DOS e tabelle coincidono byte per byte.")
    } else {
        stopWith(difference.describe())
    }
}
