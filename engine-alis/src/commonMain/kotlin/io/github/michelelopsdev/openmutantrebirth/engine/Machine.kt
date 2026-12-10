package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/boot.js, Machine, START_TICKS e machine_for (MIT).

enum class DisplayAdapter { EGA, VGA, CGA, HERCULES, MDA, NONE }

// Un servizio di DOS, del BIOS o dell'hardware chiesto durante l'avvio (modo video, testo, attesa di un tasto).
data class ServiceNote(val service: String, val detail: String)

// DOS, BIOS e hardware come li vede il codice di avvio: ogni campo è la risposta che riceve.
// I valori predefiniti descrivono un PC con EGA, 640 KB, unità C: e niente mouse, joystick o scheda audio.
class Machine(
    val adapter: DisplayAdapter = DisplayAdapter.EGA,
    // Interruttori della scheda EGA (INT 10h AH=12h BL=10h, registro CL): scelgono il tipo di monitor.
    val egaSwitches: Int = 0,
    // Memoria della scheda EGA, da 0 (64 KB) a 3 (256 KB): cs:[0x41f].
    val egaMemory: Int = 3,
    // Il byte 0040:0049 del BIOS (7 = testo monocromatico).
    val biosVideoMode: Int = 0,
    val memoryKilobytes: Int = 640,
    // Unità corrente, 0 = A:.
    val drive: Int = 2,
    // AL dopo INT 21h AH=38h; null lascia AL = 0.
    val country: Int? = null,
    val countryInfo: ByteArray = ByteArray(0),
    // La riga di comando nel PSP (opzioni s, j, m: niente campioni, joystick, niente mouse).
    val commandLine: ByteArray = ByteArray(0),
    val mouse: Boolean = false,
    // null se la porta 0x201 legge 0xff, altrimenti i tempi dei quattro assi (null per un asse che non risponde).
    val joystick: List<Int?>? = null,
    // Una scheda compatibile AdLib alla porta 0x388.
    val soundDevice: Boolean = false,
    val pitCount: Int = 0,
    // Giri del ciclo di misura della velocità in due tick del timer (cs:[0x518] = speedCount / 40).
    val speedCount: Int = 21388,
    // Interrupt del timer a 50 Hz dalla misura della velocità alla prima passata (cs:[0x513]).
    val ticks: Int = 35,
    // Il contatore del BIOS 0040:006c: cresce quando i gestori del timer passano l'interrupt al BIOS.
    var clock: Int = 0x98,
    // Il valore di tutti i vettori di interrupt prima che il programma parta.
    val oldVector: FarPointer = FarPointer(0, MemoryLayout.IRET_STUB),
    // Il tasto con cui si risponde a "NOT ENOUGH MEMORY" (0x2e, 'c', continua).
    val lowMemoryKey: Int = 0x2E,
) {
    val log = mutableListOf<ServiceNote>()

    fun note(service: String, detail: String = "") {
        log.add(ServiceNote(service, detail))
    }

    companion object {
        // Tipi di display del menu iniziale.
        const val DISPLAY_CGA = 2
        const val DISPLAY_EGA = 3
        const val DISPLAY_VGA = 5
        const val DISPLAY_HERCULES = 0x80

        // START_TICKS: i tick dell'avvio dove sono diversi da 35. Con la CGA sono 34.
        private val startTicks = mapOf(DISPLAY_CGA to 34)

        // machine_for: una macchina su cui il menu iniziale può scegliere quel display.
        fun forDisplay(display: Int): Machine = when (display) {
            DISPLAY_VGA -> Machine(adapter = DisplayAdapter.VGA)
            DISPLAY_HERCULES -> Machine(adapter = DisplayAdapter.HERCULES, biosVideoMode = 7)
            else -> Machine(ticks = startTicks[display] ?: 35)
        }
    }
}
