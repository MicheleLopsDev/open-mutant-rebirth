package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.GameVerifier
import io.github.michelelopsdev.openmutantrebirth.content.TextCatalog
import io.github.michelelopsdev.openmutantrebirth.content.VerificationResult
import io.github.michelelopsdev.openmutantrebirth.content.loadSupportedGame
import io.github.michelelopsdev.openmutantrebirth.content.parseTextCatalog
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.content.sha256Hex
import io.github.michelelopsdev.openmutantrebirth.content.toJson
import io.github.michelelopsdev.openmutantrebirth.engine.KeyEvent
import io.github.michelelopsdev.openmutantrebirth.engine.NotPortedYet
import io.github.michelelopsdev.openmutantrebirth.engine.environmentAndTables
import io.github.michelelopsdev.openmutantrebirth.engine.parseKeys
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """Uso:
  --verify <cartella>       controlla che la cartella contenga la versione supportata di Metal Mutant
  --hashes <cartella>       stampa nome, dimensione e SHA-256 di ogni file, nel formato di supported-game.json
  --compare-memory <file>   confronta ambiente DOS e tabelle con l'immagine salvata dal riferimento
  --compare-boot <cartella del gioco> <cartella dei riferimenti>
                            avvia il motore con EGA, CGA e VGA e confronta memoria e registri con il riferimento
  --compare-pass <cartella del gioco> <cartella dei riferimenti> <frame> [primo frame]
                            per EGA, CGA e VGA esegue le passate degli script dei primi <frame> frame (o da
                            [primo frame] in poi), ognuna dallo stato del riferimento, e le confronta con il
                            riferimento, suoni compresi
  --compare-frame-end <cartella del gioco> <cartella dei riferimenti> <frame>
                            per EGA, CGA e VGA esegue la fine dei primi <frame> frame, ognuna dallo stato del
                            riferimento, e confronta memoria e memoria video con il riferimento
  --compare-frames <cartella del gioco> <cartella dei riferimenti> <frame> [tasti]
                            per EGA, CGA e VGA esegue i primi <frame> frame dal nostro avvio e dopo ognuno
                            registrato confronta memoria, registri, suoni, tick e memoria video con il riferimento
  --compare-sound <cartella del gioco> <file dei campioni> <frame> [tasti]
                            esegue i primi <frame> frame dal nostro avvio (VGA) e confronta il suono dello speaker
                            con quello salvato da dump-sound.mjs
  --screenshot <cartella del gioco> <display> <frame> <png> [tasti]
                            salva lo schermo dopo i primi <frame> frame dal nostro avvio (display 2 CGA, 3 EGA, 5 VGA)
                            [tasti] è "FRAME:SCANCODE:DURATA,...": il tasto si preme prima del frame e si rilascia
                            DURATA frame dopo (lo stesso formato di dump-reference.mjs)
  --reference-screenshot <cartella del gioco> <cartella dei riferimenti> <display> <frame> <png>
                            salva lo schermo del riferimento dopo la fine del frame <frame>
  --strings <cartella del gioco> <strings_en.json>
                            estrae le scritte del gioco, con il loro contesto (docs/18-traduzioni.md)
  --export-csv <strings_en.json> <foglio.csv>
                            crea il foglio di traduzione, con le colonne di Z-Machine Rebirth"""

fun main(args: Array<String>) {
    if (args.size == 3 && args[0] == "--compare-boot") {
        compareBoot(folderOrStop(File(args[1])), folderOrStop(File(args[2])))
        return
    }
    if ((args.size == 4 || args.size == 5) && args[0] == "--compare-pass") {
        val frames = args[3].toIntOrNull() ?: stopWith(USAGE)
        val first = if (args.size == 5) args[4].toIntOrNull() ?: stopWith(USAGE) else 0
        comparePasses(folderOrStop(File(args[1])), folderOrStop(File(args[2])), first, frames)
        return
    }
    if (args.size == 4 && args[0] == "--compare-frame-end") {
        val frames = args[3].toIntOrNull() ?: stopWith(USAGE)
        compareFrameEnds(folderOrStop(File(args[1])), folderOrStop(File(args[2])), frames)
        return
    }
    if ((args.size == 4 || args.size == 5) && args[0] == "--compare-frames") {
        val frames = args[3].toIntOrNull() ?: stopWith(USAGE)
        val keys = parseKeys(args.getOrElse(4) { "" })
        compareFrames(folderOrStop(File(args[1])), folderOrStop(File(args[2])), frames, keys)
        return
    }
    if ((args.size == 4 || args.size == 5) && args[0] == "--compare-sound") {
        val frames = args[3].toIntOrNull() ?: stopWith(USAGE)
        val expected = SoundReference.read(File(args[2]))
        val found = SoundReference.ourSamples(readGameFolder(folderOrStop(File(args[1]))), frames, parseKeys(args.getOrElse(4) { "" }))
        val difference = SoundReference.compare(expected, found)
        if (difference != null) stopWith(difference)
        println("Il suono dei frame da 0 a ${frames - 1} è identico al riferimento: ${found.size} campioni.")
        return
    }
    if ((args.size == 5 || args.size == 6) && args[0] == "--screenshot") {
        val display = args[2].toIntOrNull() ?: stopWith(USAGE)
        val frames = args[3].toIntOrNull() ?: stopWith(USAGE)
        val keys = parseKeys(args.getOrElse(5) { "" })
        val screen = Screenshot.afterFrames(readGameFolder(folderOrStop(File(args[1]))), display, frames, keys)
        Screenshot.save(screen, File(args[4]))
        println("Salvato ${args[4]}")
        return
    }
    if (args.size == 6 && args[0] == "--reference-screenshot") {
        val display = args[3].toIntOrNull() ?: stopWith(USAGE)
        val frame = args[4].toIntOrNull() ?: stopWith(USAGE)
        val files = readGameFolder(folderOrStop(File(args[1])))
        Screenshot.save(Screenshot.fromReference(folderOrStop(File(args[2])), files, display, frame), File(args[5]))
        println("Salvato ${args[5]}")
        return
    }
    if (args.size == 3 && args[0] == "--strings") {
        exportStrings(folderOrStop(File(args[1])), File(args[2]))
        return
    }
    if (args.size == 3 && args[0] == "--export-csv") {
        val catalog = parseTextCatalog(fileOrStop(File(args[1])).readText(Charsets.UTF_8))
        File(args[2]).bufferedWriter(Charsets.UTF_8).use { writeSheet(catalog.strings, it) }
        println("Foglio con ${catalog.strings.size} righe: ${args[2]}")
        return
    }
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

// Solo dalla versione supportata, perché la traduzione vale per quei file.
private fun exportStrings(gameFolder: File, output: File) {
    val game = loadSupportedGame()
    val files = readGameFolder(gameFolder)
    val result = GameVerifier(game).verify(files)
    if (result != VerificationResult.Recognized) stopWith("La cartella non contiene la versione supportata: $result")
    val catalog = TextCatalog(game.id, game.version, "en", extractStrings(files))
    output.parentFile?.mkdirs()
    output.writeText(catalog.toJson(), Charsets.UTF_8)
    val characters = catalog.strings.sumOf { it.text.length }
    println("${catalog.strings.size} scritte ($characters caratteri): ${output.path}")
    for (className in TEXT_CLASSES) println("  $className: ${catalog.strings.count { it.address.startsWith(className) }}")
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

private fun compareMemory(file: File) {
    val difference = ReferenceImage.read(file).firstDifference(environmentAndTables().bytes)
    if (difference == null) {
        println("Identica al riferimento: ambiente DOS e tabelle coincidono byte per byte.")
    } else {
        stopWith(difference.describe())
    }
}

private fun compareBoot(gameFolder: File, referenceFolder: File) {
    val reference = BootReference(referenceFolder)
    var allEqual = true
    for ((display, name) in BootReference.DISPLAYS) {
        val difference = reference.compare(readGameFolder(gameFolder), display)
        if (difference == null) {
            println("$name: identica al riferimento, memoria e registri.")
        } else {
            println("$name: $difference")
            allEqual = false
        }
    }
    if (!allEqual) exitProcess(1)
}

private fun comparePasses(gameFolder: File, referenceFolder: File, first: Int, frames: Int) {
    val reference = PassReference(referenceFolder)
    var allEqual = true
    for ((display, name) in BootReference.DISPLAYS) {
        for (frame in first until frames) {
            // Una passata che arriva a un'istruzione non ancora portata non ferma il confronto delle altre.
            val difference = try {
                reference.compare(readGameFolder(gameFolder), display, frame)
            } catch (missing: NotPortedYet) {
                missing.message
            }
            if (difference == null) {
                println("$name, frame $frame: passata identica al riferimento.")
            } else {
                println("$name, frame $frame: $difference")
                allEqual = false
            }
        }
    }
    if (!allEqual) exitProcess(1)
}

private fun compareFrameEnds(gameFolder: File, referenceFolder: File, frames: Int) {
    val reference = FrameReference(referenceFolder)
    var allEqual = true
    for ((display, name) in BootReference.DISPLAYS) {
        for (frame in 0 until frames) {
            val difference = reference.compareEnd(readGameFolder(gameFolder), display, frame)
            if (difference == null) {
                println("$name, frame $frame: fine del frame identica al riferimento, memoria video compresa.")
            } else {
                println("$name, frame $frame: $difference")
                allEqual = false
            }
        }
    }
    if (!allEqual) exitProcess(1)
}

private fun compareFrames(gameFolder: File, referenceFolder: File, frames: Int, keys: List<KeyEvent>) {
    val reference = FrameReference(referenceFolder)
    var allEqual = true
    for ((display, name) in BootReference.DISPLAYS) {
        val difference = reference.compareFrames(readGameFolder(gameFolder), display, frames, keys)
        if (difference == null) {
            println("$name: i frame da 0 a ${frames - 1} dal nostro avvio sono identici al riferimento, memoria video compresa.")
        } else {
            println("$name, $difference")
            allEqual = false
        }
    }
    if (!allEqual) exitProcess(1)
}
