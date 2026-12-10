package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/boot.js, load_environment (MIT).
// Quello che DOS prepara per un programma, oltre al programma stesso.
object DosEnvironment {
    private const val IRET = 0xCF
    private const val INT = 0xCD
    private const val COMMAND_LINE_MAX = 126

    // La cartella corrente (LIFE.DOS.cwd nel riferimento) arriva nella sessione 3, con la lettura dei file.
    fun load(image: MemoryImage, machine: Machine) {
        val stub = machine.oldVector
        for (number in 0 until 256) image.setVector(number, stub.segment, stub.offset)
        image.write8(stub.segment, stub.offset, IRET)

        image.write8(0x40, 0x49, machine.biosVideoMode)
        image.write16(0x40, 0x6C, machine.clock and 0xFFFF)
        image.write16(0x40, 0x6E, machine.clock.floorDiv(0x10000))

        // Il PSP comincia con INT 20h; a 0x80 c'è la riga di comando: lunghezza, testo e un a capo.
        image.write8(MemoryLayout.PSP_SEGMENT, 0, INT)
        image.write8(MemoryLayout.PSP_SEGMENT, 1, 0x20)
        val tail = machine.commandLine.take(COMMAND_LINE_MAX)
        image.write8(MemoryLayout.PSP_SEGMENT, 0x80, tail.size)
        (tail + 0x0D.toByte()).forEachIndexed { index, byte ->
            image.write8(MemoryLayout.PSP_SEGMENT, 0x81 + index, byte.toInt())
        }
    }
}

// La memoria dopo l'ambiente DOS e le tabelle del programma: il punto che si confronta con il riferimento.
fun environmentAndTables(display: Int = Machine.DISPLAY_EGA): MemoryImage {
    val image = MemoryImage()
    DosEnvironment.load(image, Machine.forDisplay(display))
    ProgramData.install(image)
    return image
}
