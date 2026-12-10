package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.GameVerifier
import io.github.michelelopsdev.openmutantrebirth.content.VerificationResult
import io.github.michelelopsdev.openmutantrebirth.content.loadSupportedGame
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.content.sha256Hex
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """Uso:
  --verify <cartella>   controlla che la cartella contenga la versione supportata di Metal Mutant
  --hashes <cartella>   stampa nome, dimensione e SHA-256 di ogni file, nel formato di supported-game.json"""

fun main(args: Array<String>) {
    if (args.size != 2) {
        println(USAGE)
        exitProcess(1)
    }
    val folder = File(args[1])
    if (!folder.isDirectory) {
        println("Non trovo la cartella ${folder.absolutePath}")
        exitProcess(1)
    }
    when (args[0]) {
        "--verify" -> verify(folder)
        "--hashes" -> printHashes(folder)
        else -> {
            println(USAGE)
            exitProcess(1)
        }
    }
}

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
