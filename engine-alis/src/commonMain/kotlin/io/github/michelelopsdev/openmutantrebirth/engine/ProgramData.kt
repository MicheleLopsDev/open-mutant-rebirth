package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/program_data.js (MIT).
// I dati che il motore legge dal suo segmento, per partire senza METAL.EXE.
// Il programma originale tiene variabili e tabelle nel segmento del motore: le variabili partono da zero,
// e il motore legge come dati solo queste tabelle. Una parte si calcola con le stesse formule del riferimento,
// identica byte per byte all'originale; il resto sono le costanti del gioco, scritte così come sono
// nel riferimento MIT: tasti, schemi dello speaker, palette iniziale, codici dei display, nomi di file e messaggi.

// Una tabella: dove sta nel segmento del motore, i suoi byte e un nome per i messaggi.
class ProgramTable(val offset: Int, val bytes: ByteArray, val name: String)

object ProgramData {
    const val PIT_HZ = 1193182 // frequenza d'ingresso del chip del timer

    // ------------------------------------------------------------------ tabelle calcolate

    // cs:0x1c04, per la stampa dei numeri (0x1b80): le parole 10000, 1000, 100, 10, 1.
    fun powersOfTen(): ByteArray {
        val values = mutableListOf<Int>()
        var power = 10000
        while (power >= 1) {
            values.add(power)
            power /= 10
        }
        return words(values)
    }

    // cs:0x7de0, per la conversione dei suoni compressi (0x8187): i 16 passi del codice a 4 bit,
    // -34, -21, ... -1, 1, 2, ... 34 (i numeri di Fibonacci da 1), come byte con segno.
    fun fibonacciDeltas(): ByteArray {
        val fibonacci = mutableListOf(1, 2)
        while (fibonacci.size < 8) fibonacci.add(fibonacci[fibonacci.size - 1] + fibonacci[fibonacci.size - 2])
        val negative = fibonacci.reversed().map { -it and 0xFF }
        return bytesOf(negative + fibonacci)
    }

    // Otto passi in senso antiorario a partire da +x.
    private val compassX = listOf(1, 1, 0, -1, -1, -1, 0, 1)

    // cs:0x55fa, la tabella delle direzioni dell'istruzione 0x5f per le classi che non ne hanno una:
    // un byte (voci - 1 = 25), poi 26 voci di tre byte con segno (x, y, z): gli otto passi della bussola
    // a z = 0, gli stessi a z = +1, (0, 0, +1), gli stessi a z = -1, (0, 0, -1).
    fun directions(): ByteArray {
        val compass = (0 until 8).map { k -> Pair(compassX[k], compassX[(k + 6) % 8]) }
        val entries = compass.map { (x, y) -> listOf(x, y, 0) }.toMutableList()
        for (z in listOf(1, -1)) {
            for ((x, y) in compass) entries.add(listOf(x, y, z))
            entries.add(listOf(0, 0, z))
        }
        return bytesOf(listOf(entries.size - 1) + entries.flatten().map { it and 0xFF })
    }

    // cs:0x90b4, per i bordi in EGA (render.edges): 128 parole. La voce 8 * (n - 1) + k è un tratto di
    // n = 1..16 pixel che parte dal bit k = 0..7 di un byte: n bit a uno dal bit 15 in giù, spostati a destra
    // di k, salvati con il byte alto per primo. I tratti che uscirebbero dal secondo byte (n + k > 16,
    // mai chiesti) contengono la voce di n - 8.
    fun edgeMasks(): ByteArray {
        val bytes = mutableListOf<Int>()
        for (n in 1..16) {
            for (k in 0 until 8) {
                val length = if (n + k <= 16) n else n - 8
                val mask = ((0xFFFF shl (16 - length)) and 0xFFFF) shr k
                bytes.add(mask shr 8)
                bytes.add(mask and 0xFF)
            }
        }
        return bytesOf(bytes)
    }

    // cs:0x91b4, per i disegni specchiati in EGA: ogni byte con gli 8 bit in ordine inverso.
    fun bitReverse(): ByteArray = ByteArray(256) { byte ->
        var reversed = 0
        for (k in 0 until 8) {
            if (byte and (1 shl k) != 0) reversed = reversed or (0x80 shr k)
        }
        reversed.toByte()
    }

    // cs:0xc060, per i disegni specchiati in CGA: ogni byte con i quattro pixel da 2 bit in ordine inverso.
    fun cgaReverse(): ByteArray = ByteArray(256) { byte ->
        ((byte and 3) shl 6 or ((byte shr 2 and 3) shl 4) or ((byte shr 4 and 3) shl 2) or (byte shr 6)).toByte()
    }

    // cs:0xc160, per il riempimento in CGA: il colore 0..3 in tutti e quattro i pixel di un byte.
    fun cgaFillBytes(): ByteArray = bytesOf((0..3).map { 0x55 * it })

    // cs:0x8e40, per il lettore di campioni della scheda audio (0x8e6a): il divisore del timer per la
    // velocità r = 1..20 (r mila interrupt al secondo) alla parola 2 * r; la parola 0 ripete la velocità 1.
    fun deviceDivisors(): ByteArray = words((0 until 21).map { r -> PIT_HZ.floorDiv(1000 * maxOf(r, 1)) })

    // ------------------------------------------------------------------ costanti del gioco

    // cs:0x78b: l'interrupt della tastiera (0x78b6) traduce lo scancode s = 1..0x7f nel tasto all'indice s - 1;
    // 0xfe sono Ctrl, Shift, Alt e Caps Lock (nessun tasto), 0xbb..0xc4 sono F1..F10.
    val keyTable = bytesOf(
        0x1B, 0x26, 0x82, 0x22, 0x27, 0x28, 0x60, 0x8A, 0x21, 0x87, 0x85, 0x29, 0x2D, 0x08, 0x09, 0x71,
        0x77, 0x65, 0x72, 0x74, 0x79, 0x75, 0x69, 0x6F, 0x70, 0x5E, 0x24, 0x0D, 0xFE, 0x61, 0x73, 0x64,
        0x66, 0x67, 0x68, 0x6A, 0x6B, 0x6C, 0x3B, 0x97, 0xE6, 0xFE, 0x3C, 0x7A, 0x78, 0x63, 0x76, 0x62,
        0x6E, 0x6D, 0x3B, 0x2E, 0x2F, 0xFE, 0x2A, 0xFE, 0x20, 0xFE, 0xBB, 0xBC, 0xBD, 0xBE, 0xBF, 0xC0,
        0xC1, 0xC2, 0xC3, 0xC4, 0xFF, 0xFF, 0x37, 0x38, 0x39, 0x2D, 0x34, 0x35, 0x36, 0x2B, 0x31, 0x32,
        0x33, 0x30, 0x2E, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF,
        0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF,
        0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF, 0xFF,
    )

    // cs:0x8ade: lo schema di uscita del lettore di campioni dello speaker per la velocità 1..20:
    // ruota a ogni interrupt del timer e suona il campione dopo quando esce un bit a uno.
    val speakerPatterns = bytesOf(
        0x01, 0x01, 0x11, 0x11, 0x11, 0x1A, 0x1A, 0x1A, 0xAA, 0xAA, 0xAB, 0xAB, 0xBB, 0xBB, 0xBF, 0xBF,
        0xBF, 0xFF, 0xFF, 0xFF,
    )

    // cs:0x9494: i 16 colori che il cambio di modo EGA/VGA programma (0x93cc); parole con il rosso nel byte 0
    // e verde << 4 | blu nel byte 1, livelli 0..7.
    val startPalette = bytesOf(
        0x00, 0x00, 0x00, 0x03, 0x00, 0x30, 0x00, 0x33, 0x03, 0x00, 0x03, 0x03, 0x04, 0x20, 0x03, 0x33,
        0x01, 0x11, 0x00, 0x07, 0x00, 0x70, 0x00, 0x77, 0x07, 0x00, 0x00, 0x00, 0x07, 0x70, 0x07, 0x77,
    )

    // cs:0x9300: il riconoscimento della scheda video (0x9320) trasforma il codice c = 0..0xc di
    // INT 10h AX=1A00h nella parola a 2 * c: tipo di display (byte basso; 5 = VGA) e monitor.
    val displayCodes = bytesOf(
        0x00, 0x00, 0x01, 0x01, 0x02, 0x02, 0x00, 0x00, 0x03, 0x03, 0x03, 0x01, 0x00, 0x00, 0x05, 0x04,
        0x05, 0x05, 0x00, 0x00, 0x04, 0x03, 0x04, 0x04, 0x04, 0x05,
    )

    // cs:0x931a: il codice del monitor per gli interruttori EGA 0..0xb (indice interruttori / 2).
    val egaMonitors = bytesOf(0x02, 0x03, 0x01, 0x02, 0x03, 0x01)

    // cs:0x8d74..0x8d77: l'ultima cosa mandata alla scheda audio (parola del tono, volume, modo);
    // 0xff vuol dire niente, così il primo tono si manda sempre.
    val deviceSent = bytesOf(0xFF, 0xFF, 0xFF, 0xFF)

    // Nomi di file, il separatore dei percorsi e i testi che il motore stampa.
    val strings = listOf(
        Pair(0x609, text("\\")), // separatore dei percorsi (0x7270, 0x63ee)
        Pair(0x6442, text("main.io\u0000")), // livello dell'istruzione 0x45 per la classe 0 (0x63ee)
        Pair(0x65EA, text("MAIN.IO\u0000")), // prima classe, caricata all'avvio (0x63d3)
        Pair(0x71EA, text("blancpc.io\u0000")), // campione del rumore (0x71f5)
        Pair(0x75EB, text("NOT ENOUGH MEMORY [A]bort [C]ontinue    \$")), // poca memoria (0x75bf)
        Pair(0x85FC, text("Erreur\u0000")), // errore fatale 0x85c2: "Erreur", il codice,
        Pair(0x8603, text(" :\u0000")), // " :" e il messaggio della tabella qui sotto
    )

    // cs:0x87c3: l'errore fatale (0x85c2) stampa il testo a cui punta la parola a 2 * codice;
    // i codici 0..13 hanno una voce (il 13 punta allo zero subito prima della tabella).
    const val ERROR_TABLE = 0x87C3
    val errorMessages = listOf(
        Pair(0x8606, "..."),
        Pair(0x860A, "open"),
        Pair(0x86B2, "Erreur fatale, formattage imprimante en cours"),
        Pair(0x86E0, "Erreur  fatale,microprocesseur fondu"),
        Pair(0x876C, "Erreur fatale, l'ecran va exploser"),
        Pair(0x8637, "trop d'entites vivantes"),
        Pair(0x864F, "programme main attendu"),
        Pair(0x8666, "write"),
        Pair(0x866C, "create"),
        Pair(0x8673, "del"),
        Pair(0x8677, "trop de sprites"),
        Pair(0x8687, "debordement programmes"),
        Pair(0x869E, "debordement entites"),
        Pair(0x87C2, ""),
    )

    // Tutte le tabelle, in ordine di indirizzo.
    fun tables(): List<ProgramTable> {
        val tables = mutableListOf(
            ProgramTable(0x1C04, powersOfTen(), "powers of ten"),
            ProgramTable(0x55FA, directions(), "built-in directions"),
            ProgramTable(0x7DE0, fibonacciDeltas(), "sound delta steps"),
            ProgramTable(0x90B4, edgeMasks(), "EGA edge masks"),
            ProgramTable(0x91B4, bitReverse(), "bit reversal"),
            ProgramTable(0xC060, cgaReverse(), "CGA pixel reversal"),
            ProgramTable(0xC160, cgaFillBytes(), "CGA fill bytes"),
            ProgramTable(0x8E40, deviceDivisors(), "sound-device timer divisors"),
            ProgramTable(0x78B, keyTable, "key translation"),
            ProgramTable(0x8ADE, speakerPatterns, "speaker rate patterns"),
            ProgramTable(0x9494, startPalette, "start-up palette"),
            ProgramTable(0x9300, displayCodes, "display combination codes"),
            ProgramTable(0x931A, egaMonitors, "EGA monitor codes"),
            ProgramTable(0x8D74, deviceSent, "sound-device output state"),
            ProgramTable(ERROR_TABLE, words(errorMessages.map { it.first }), "fatal error messages"),
        )
        for ((offset, bytes) in strings) tables.add(ProgramTable(offset, bytes, "string"))
        for ((offset, message) in errorMessages) {
            if (message.isNotEmpty()) tables.add(ProgramTable(offset, text(message + "\u0000"), "fatal error message"))
        }
        return tables.sortedBy { it.offset }
    }

    // Scrive tutte le tabelle nel segmento del motore; il resto resta a zero.
    fun install(image: MemoryImage) {
        for (table in tables()) table.bytes.copyInto(image.bytes, MemoryLayout.ENGINE_BASE + table.offset)
    }

    private fun words(values: List<Int>): ByteArray {
        val bytes = ByteArray(2 * values.size)
        values.forEachIndexed { k, value ->
            bytes[2 * k] = (value and 0xFF).toByte()
            bytes[2 * k + 1] = ((value shr 8) and 0xFF).toByte()
        }
        return bytes
    }

    private fun bytesOf(values: List<Int>): ByteArray = ByteArray(values.size) { values[it].toByte() }

    private fun bytesOf(vararg values: Int): ByteArray = bytesOf(values.toList())

    // Testi con caratteri sotto 256, un byte per carattere.
    private fun text(value: String): ByteArray = ByteArray(value.length) { value[it].code.toByte() }
}
