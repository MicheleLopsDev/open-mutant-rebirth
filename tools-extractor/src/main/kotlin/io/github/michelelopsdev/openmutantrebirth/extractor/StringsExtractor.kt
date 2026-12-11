package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.GameFont
import io.github.michelelopsdev.openmutantrebirth.content.GameString
import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.LifeStatements
import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import io.github.michelelopsdev.openmutantrebirth.engine.MemoryLayout
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import java.io.Writer

// Le classi che contengono le scritte del pannello (docs/18-traduzioni.md).
val TEXT_CLASSES = listOf("TEXTE.IO", "CONSOLE.IO")

// Il gioco arriva al menu dopo circa 1080 frame: da lì le classi si caricano come fa lo script.
private const val MENU_FRAME = 1080

// Un id di classe che non c'è: così la classe si carica di nuovo anche se è già in memoria.
private const val UNKNOWN_CLASS = 0xFFF0

private const val CLASS_SIZE_LIMIT = 0x20000

// Carica ogni classe con il nostro motore in una partita nuova e raccoglie le stringhe con lo zero finale scritte
// solo con le lettere del carattere del gioco. Ogni testo compare una volta sola, alla sua prima posizione.
fun extractStrings(files: GameFiles): List<GameString> {
    val strings = mutableListOf<GameString>()
    for (className in TEXT_CLASSES) {
        val found = stringsOfClass(files, className)
        found.forEachIndexed { index, (offset, text) ->
            val before = found.getOrNull(index - 1)?.second?.let { "prima: ${GameFont.toReadable(it)}" }
            val after = found.getOrNull(index + 1)?.second?.let { "dopo: ${GameFont.toReadable(it)}" }
            strings += GameString(
                address = "$className:${offset.toString(16).padStart(4, '0')}",
                text = text,
                context = listOfNotNull(before, after).joinToString(" | "),
            )
        }
    }
    return strings.distinctBy { it.text }
}

// Le stringhe della classe, con la posizione dall'inizio della classe caricata. Si carica come 0x668c
// (LifeStatements.loadClass), ma tenendo dove comincia la classe in memoria.
private fun stringsOfClass(files: GameFiles, className: String): List<Pair<Int, String>> {
    val game = Game.start(files, Machine.DISPLAY_VGA)
    repeat(MENU_FRAME) { game.step() }
    val vm = game.vm
    vm.setGlobal16(0x383, UNKNOWN_CLASS)
    val file = LifeStatements.openFile(vm, className)
    LifeStatements.readFile(vm, file, MemoryLayout.ENGINE_SEGMENT, 0xF6C, 6)
    val (segment, offset, _) = LifeStatements.loadBody(vm, file, 6)
    val start = segment * 16 + offset
    val memory = vm.memory.bytes
    val result = mutableListOf<Pair<Int, String>>()
    var text = StringBuilder()
    for (address in start until minOf(memory.size, start + CLASS_SIZE_LIMIT)) {
        val char = (memory[address].toInt() and 0xFF).toChar()
        if (GameFont.canDraw(char)) {
            text.append(char)
            continue
        }
        if (char.code == 0 && looksLikeText(text)) result += Pair(address - text.length - start, text.toString())
        text = StringBuilder()
    }
    return result
}

// Almeno quattro segni e due lettere di fila: il resto sono byte di codice o di grafica che per caso sembrano testo.
private fun looksLikeText(text: CharSequence): Boolean =
    text.length >= 4 && Regex("[A-Z]{2}").containsMatchIn(text)

private val SHEET_COLUMNS = arrayOf("indirizzo", "tipo", "oggetto", "inglese", "contesto", "bozza", "traduzione")

// Il foglio di traduzione, con le stesse colonne di Z-Machine Rebirth. L'inglese è scritto con i segni veri
// (apostrofo, punto, trattino); "#" davanti all'indirizzo perché il foglio non lo prenda per un numero.
fun writeSheet(strings: List<GameString>, output: Writer) {
    val format = CSVFormat.DEFAULT.builder().setHeader(*SHEET_COLUMNS).get()
    CSVPrinter(output, format).use { printer ->
        for (string in strings) {
            printer.printRecord("#" + string.address, "messaggio", "", GameFont.toReadable(string.text), string.context, "", "")
        }
    }
}
