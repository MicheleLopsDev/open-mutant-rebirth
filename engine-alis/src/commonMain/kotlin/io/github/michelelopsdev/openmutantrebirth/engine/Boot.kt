package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/boot.js (MIT).
// L'avvio del motore fino alla prima passata degli script, solo dai file di dati: METAL.EXE non si legge.
//
// 1. Quello che DOS prepara per un programma (DosEnvironment).
// 2. Il segmento del motore 0x1040: zero, tranne le tabelle che il motore legge come dati (ProgramData).
// 3. L'avvio del motore 0x1554 (engineStart): DOS, BIOS e hardware, il campione di rumore, display, suono,
//    calibrazione del timer, joystick, mouse, schermo; i canali dei toni; MAIN.IO caricato come livello con
//    l'oggetto 0; i buffer delle stringhe e il salto alla prima passata. Il menu del display non si mostra:
//    il display si sceglie direttamente.
//
// DOS, BIOS e hardware sono la Machine: i suoi campi sono le risposte che riceve il codice di avvio,
// e Machine.log registra i servizi chiesti. La pila della macchina (0x10000-0x10400) non è modellata.
object Boot {
    private const val CODE_SEGMENT = MemoryLayout.ENGINE_SEGMENT
    private const val ENGINE_BASE = MemoryLayout.ENGINE_BASE
    private const val PSP = MemoryLayout.PSP_SEGMENT * 16

    // I tasti del menu del display.
    const val SCAN_F1 = 0x3B
    const val SCAN_F2 = 0x3C
    const val SCAN_F10 = 0x44

    // Il tipo di display (AL tipo, AH monitor) che le prove sulle porte di 0x9320 danno per ogni scheda.
    private val adapterPorts = mapOf(
        DisplayAdapter.CGA to 0x0202,
        DisplayAdapter.MDA to 0x0101,
        DisplayAdapter.HERCULES to 0x8001,
        DisplayAdapter.NONE to 0,
    )

    // I tipi di display per cui l'originale mostra il menu: Tandy, Amstrad, EGA (più VGA, vedi displaySetup).
    private val menuTypes = listOf(0x10, 0x11, 3)

    // La metà alta della code page 437, il set di caratteri del PC (byte 0x80-0xff); la metà bassa è ASCII.
    private const val CP437_HIGH =
        "ÇüéâäàåçêëèïîìÄÅ" +
            "ÉæÆôöòûùÿÖÜ¢£¥₧ƒ" +
            "áíóúñÑªº¿⌐¬½¼¡«»" +
            "░▒▓│┤╡╢╖╕╣║╗╝╜╛┐" +
            "└┴┬├─┼╞╟╚╔╩╦╠═╬╧" +
            "╨╤╥╙╘╒╓╫╪┘┌█▄▌▐▀" +
            "αßΓπΣσµτΦΘΩδ∞φε∩" +
            "≡±≥≤⌠⌡÷≈°∙·√ⁿ²■ "

    // ------------------------------------------------------------------ ingressi

    // La VM alla prima passata degli script: memoria, ES = heap degli oggetti, DS:SI = 1040:cs:[0x449].
    // Un display che il menu iniziale non può scegliere dà IllegalArgumentException.
    fun bootVm(files: GameFiles, display: Int = Machine.DISPLAY_EGA, machine: Machine = Machine.forDisplay(display)): ScriptVm {
        menuKey(display, machine)
        return dataStart(files, display, machine)
    }

    // La memoria (2 MB) alla prima passata degli script.
    fun boot(files: GameFiles, display: Int = Machine.DISPLAY_EGA, machine: Machine = Machine.forDisplay(display)): ByteArray =
        bootVm(files, display, machine).memory.bytes

    // Il tasto del menu iniziale che lascia cs:[0x24] = display su questa macchina (null: niente menu).
    fun menuKey(display: Int, machine: Machine): Int? {
        if (machine.adapter != DisplayAdapter.EGA && machine.adapter != DisplayAdapter.VGA) return null
        if (display == Machine.DISPLAY_CGA) return SCAN_F1
        if (display == Machine.DISPLAY_EGA) return if (machine.adapter == DisplayAdapter.VGA) SCAN_F10 else SCAN_F2
        if (display == Machine.DISPLAY_VGA && machine.adapter == DisplayAdapter.VGA) return SCAN_F2
        throw IllegalArgumentException("display type $display cannot be chosen on adapter ${machine.adapter}")
    }

    // L'avvio dai dati: ambiente DOS, tabelle del motore in un segmento altrimenti a zero, e l'avvio 0x1554.
    // Il lettore dei campioni che 0x8bdf copierebbe da METAL.EXE non c'è: arriva con l'audio.
    fun dataStart(files: GameFiles, display: Int, machine: Machine): ScriptVm {
        val image = MemoryImage()
        DosEnvironment.load(image, machine)
        ProgramData.install(image)
        machine.note("program", "engine tables from program_data, no METAL.EXE")
        val vm = ScriptVm(image.memory, files)
        vm.pitCount = machine.pitCount
        vm.machine = machine
        engineStart(vm, machine, display)
        val chosen = vm.global16(0x24)
        require(chosen == display) { "display type ${hexWithPrefix(chosen)} on this machine, not ${hexWithPrefix(display)}" }
        return vm
    }

    // 0x1554 con SS:SP = 1000:0400: nove registri sulla pila, cs:[0x3df] = SP; 0x7270, 0x8a9a, 0x63d3;
    // gli interrupt del timer che cadono dopo la misura della velocità; poi 0x156c: i buffer delle stringhe,
    // cs:[0x381] = 0, e 0x15aa esegue l'oggetto 0 (BX = 0, SI = cs:[0x449], ES = lo heap).
    fun engineStart(vm: ScriptVm, machine: Machine, display: Int) {
        vm.setGlobal16(0x3DF, 0x400 - 9 * 2)
        hardwareSetup(vm, machine, display)
        initChannels(vm)
        loadMain(vm, machine)
        repeat(maxOf(0, machine.ticks - 2)) { timerInterrupt(vm) }
        listOf(0x4D3, 0x4D5, 0x4D7).forEachIndexed { index, global ->
            vm.setGlobal16(global, LifeStatements.STRING_BUFFERS[index])
        }
        vm.setGlobal16(0x381, 0)
        vm.ds = CODE_SEGMENT
        vm.si = vm.global16(0x449)
        vm.bx = 0
        vm.bp = 0
    }

    // ------------------------------------------------------------------ 0x7270, l'impostazione dell'hardware

    // 0x7270: opzioni, vettori 24h (errore critico) e 0 (divisione), unità e cartella correnti, il campione
    // di rumore dopo il motore, la tabella delle classi, la cima della memoria (INT 12h) meno 0x7d0 paragrafi
    // per buffer e limite delle classi; tastiera, paese, memoria scarsa, display, suono, timer, joystick, mouse;
    // il rettangolo di ritaglio a schermo intero e la pagina di lavoro pulita.
    fun hardwareSetup(vm: ScriptVm, machine: Machine, display: Int) {
        commandOptions(vm)
        swapVector(vm, 0x24, 0x52D, 0x7787)
        swapVector(vm, 0x00, 0x3ED, 0x7731)
        // 0x7381-0x73a8: tre divisioni che vanno in overflow apposta; il gestore 0x7731 lascia solo questo.
        vm.setGlobal16(0x39D, 1)
        val drive = machine.drive and 0xFF
        vm.setGlobal8(0x533, if (drive == 2) 0 else drive)
        currentDirectory(vm)
        vm.setGlobal8(0x60B, vm.global8(0x609))
        machine.note("INT 13h AH=00h", "disk reset (twice)")
        val paragraphs = (MemoryLayout.ENGINE_END shr 4) + 1
        vm.setGlobal16(0x584, CODE_SEGMENT + paragraphs)
        vm.setGlobal16(0x582, 0)
        loadNoise(vm, machine)
        vm.setGlobal16(0x405, ((paragraphs shl 4) + 0x1480) and 0xFFFF)
        vm.setGlobal16(0x407, CODE_SEGMENT)
        val lastParagraph = (((machine.memoryKilobytes shl 6) and 0xFFFF) - 1) and 0xFFFF
        val top = (lastParagraph - (0x7D00 shr 4)) and 0xFFFF
        for ((offsetGlobal, segmentGlobal) in listOf(0x8FB to 0x8FD, 0x4A1 to 0x4A3, 0x3FD to 0x3FF, 0x3D9 to 0x3DB)) {
            vm.setGlobal16(offsetGlobal, 0)
            vm.setGlobal16(segmentGlobal, top)
        }
        vm.setGlobal16(0x40B, top)
        vm.setGlobal16(0x409, 0)
        vm.setGlobal16(0x3F9, 0)
        vm.setGlobal16(0x3FB, 0xB800)
        setGlobals(vm, listOf(0x673 to 0, 0x675 to 0, 0x677 to 0x13F, 0x679 to 0xC7, 0x67B to 0x50))
        swapVector(vm, 9, 0x685, Interrupts.KEYBOARD_HANDLER)
        countryCheck(vm, machine)
        if (((vm.global16(0x40B) - vm.global16(0x407)) and 0xFFFF) <= 0x5780) lowMemoryPrompt(vm, machine)
        displaySetup(vm, machine, display)
        soundSetup(vm, machine)
        timerSetup(vm, machine)
        joystickSetup(vm, machine)
        mouseSetup(vm, machine)
        setGlobals(vm, listOf(0x497 to 0, 0x499 to 0, 0x49B to 0x13F, 0x49D to 0xC7, 0x49F to 0x50))
        if (vm.global8(0x422) == 0) {
            clearCgaBuffer(vm)
            return
        }
        clearEgaPage(vm, machine)
        vm.setGlobal16(0x3FF, 0x2000)
        vm.setGlobal16(0x3FD, 0)
        vm.setGlobal16(0x3FB, 0)
        vm.setGlobal16(0x3F9, 0)
        vm.setGlobal16(0x657, if (vm.global8(0x41F) != 0) 0x4000 else 0)
        vm.setGlobal16(0x655, 0)
        vm.setGlobal16(0x67B, 0xA0)
    }

    // 0x7270-0x733e: una lettera a PSP:0082, 0083 o 0084 (fin dove arriva la lunghezza PSP:0080) alza
    // cs:[0x51b] per s/S (niente campioni), cs:[0x51a] per j/J (joystick), cs:[0x51c] per m/M (niente mouse).
    fun commandOptions(vm: ScriptVm) {
        val length = signed8(vm.memory.read8(PSP + 0x80))
        val letters = (0 until 3).filter { length >= it + 2 }.map { vm.memory.read8(PSP + 0x82 + it) }
        for ((flag, letter) in listOf(0x51B to 0x73, 0x51A to 0x6A, 0x51C to 0x6D)) {
            if (letter in letters || letter - 0x20 in letters) vm.setGlobal8(flag, 1)
        }
    }

    // INT 21h AH=47h DL=0 a cs:0x60c: la cartella corrente del caricatore, senza unità e barra iniziale.
    fun currentDirectory(vm: ScriptVm) {
        val text = vm.loaderDos.currentDirectory.joinToString("\\").uppercase()
        text.forEachIndexed { index, character ->
            require(character.code <= 0xFF) {
                "character 0x${hex(character.code)} at position $index of the current directory has no single-byte code"
            }
            vm.setGlobal8(0x60C + index, character.code)
        }
        vm.setGlobal8(0x60C + text.length, 0)
    }

    // 0x71f5: apre blancpc.io (cs:0x71ea), legge fino a 0x9c4 byte a far cs:[0x582] e chiude. Il campione di
    // rumore comincia a +0x36: cs:[0x586]:[0x588] e cs:[0x58a]:[0x58c] puntano lì, il secondo 0xa0 paragrafi
    // più in alto, dove si fa una copia più bassa di volume: 0x74 byte di intestazione così come sono, poi 0x98c
    // byte avvicinati a 0x20 di (b - 0x20) >> 2 (con segno; gli zeri restano zeri). La copia legge oltre i 0x834
    // byte del file, in quello che segue in memoria.
    fun loadNoise(vm: ScriptVm, machine: Machine) {
        val name = ENGINE_BASE + 0x71EA
        IoStatements.openFileRoutine(vm, name, 2, 0)
        val segment = vm.global16(0x584)
        val offset = vm.global16(0x582)
        val (read, count) = IoStatements.dosRead(vm, vm.global16(0x435), segment * 16 + offset, 0x9C4)
        if (!read) IoStatements.fatalError(vm, 0xD)
        IoStatements.closeFile(vm)
        val fileName = FlowStatements.latin1(FlowStatements.cstring(vm.memory, name))
        machine.note("file", "$fileName: $count bytes at ${hex(segment, 4)}:${hex(offset, 4)}")
        vm.setGlobal16(0x586, offset + 0x36)
        vm.setGlobal16(0x58A, offset + 0x36)
        vm.setGlobal16(0x588, segment)
        vm.setGlobal16(0x58C, segment + 0xA0)
        val source = segment * 16
        val destination = (segment + 0xA0) * 16
        var si = (offset + 0x36) and 0xFFFF
        var di = si
        val memory = vm.memory
        repeat(0x74) {
            memory.write8(destination + di, memory.read8(source + si))
            si = (si + 1) and 0xFFFF
            di = (di + 1) and 0xFFFF
        }
        repeat(0x98C) {
            var byte = memory.read8(source + si)
            if (byte != 0) byte = ((signed8(byte - 0x20) shr 2) + 0x20) and 0xFF
            memory.write8(destination + di, byte)
            si = (si + 1) and 0xFFFF
            di = (di + 1) and 0xFFFF
        }
    }

    // 0x7617: INT 21h AH=38h AL=0 (informazioni sul paese a cs:0x70c1). cs:[0x534] = 0 per Francia e Belgio,
    // 2 per Germania, Svizzera e Austria, altrimenti 1; ogni valore diverso da 1 fa uscire dal programma.
    fun countryCheck(vm: ScriptVm, machine: Machine) {
        machine.countryInfo.forEachIndexed { index, byte -> vm.setGlobal8(0x70C1 + index, byte.toInt()) }
        val al = machine.country ?: 0
        machine.note("INT 21h AH=38h", "AL = 0x${hex(al, 2)}")
        when (al) {
            0x21, 0x20 -> vm.setGlobal8(0x534, 0)
            0x31, 0x29, 0x2B -> vm.setGlobal8(0x534, 2)
            else -> vm.setGlobal8(0x534, 1)
        }
        if (vm.global8(0x534) != 1) throw ProgramExit("country check 0x7617")
    }

    // 0x75bf: "NOT ENOUGH MEMORY [A]bort [C]ontinue" (cs:0x75eb, INT 21h AH=9), poi si legge cs:[0x689]
    // finché arriva 'a'/'A' (si esce) o 'c'/'C' (si continua).
    fun lowMemoryPrompt(vm: ScriptVm, machine: Machine) {
        val text = vm.memory.bytes.copyOfRange(ENGINE_BASE + 0x75EB, ENGINE_BASE + 0x7700)
        val end = text.indexOf(0x24.toByte())
        machine.note("INT 21h AH=09h", cp437(if (end < 0) text else text.copyOf(end)))
        Interrupts.keyEvent(vm, machine.lowMemoryKey, down = true)
        val key = vm.global8(Interrupts.LAST_KEY)
        Interrupts.keyEvent(vm, machine.lowMemoryKey, down = false)
        if (key == 0x61 || key == 0x41) throw ProgramExit("not enough memory")
        if (key != 0x63 && key != 0x43) throw EngineHang("the memory prompt waits for 'a' or 'c'")
    }

    // Il testo dei byte nella code page 437.
    fun cp437(bytes: ByteArray): String = buildString {
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            append(if (value < 0x80) value.toChar() else CP437_HIGH[value - 0x80])
        }
    }

    // ------------------------------------------------------------------ display

    // 0x9320: il tipo di display in AL (e il monitor in AH) in cs:[0x908a]. La VGA risponde a INT 10h AX=1A00h
    // (codice 8, tabella cs:0x9300), la EGA a INT 10h AH=12h (AH dalla tabella cs:0x931a secondo gli
    // interruttori), le altre schede alle prove sulle porte. Restituisce AL.
    fun detectAdapter(vm: ScriptVm, machine: Machine): Int {
        vm.setGlobal16(0x908A, 0)
        val ax = when (machine.adapter) {
            DisplayAdapter.VGA -> vm.global16(0x9300 + 2 * 8)
            DisplayAdapter.EGA -> 0x0003 or (vm.global8(0x931A + ((machine.egaSwitches and 0xFF) shr 1)) shl 8)
            else -> adapterPorts.getValue(machine.adapter)
        }
        vm.setGlobal16(0x908A, ax)
        machine.note("display detection", "${machine.adapter.name.lowercase()}: AX = 0x${hex(ax, 4)}")
        return ax and 0xFF
    }

    // Quello che il menu del display avrebbe scelto, senza mostrarlo: cs:[0x24] = 2 (F1), il tipo rilevato (F2)
    // o 3 (F10 sulla VGA). Il testo del menu e l'attesa del tasto non lasciano altre tracce in memoria.
    fun displayChoice(vm: ScriptVm, machine: Machine, display: Int) {
        if (display == Machine.DISPLAY_CGA) {
            vm.setGlobal16(0x24, 2)
        } else if (vm.global16(0x24) == 5 && display == Machine.DISPLAY_EGA) {
            vm.setGlobal16(0x24, 3)
        } else {
            require(display == vm.global16(0x24)) {
                "display type ${hexWithPrefix(display)} cannot be chosen in the menu of type ${hexWithPrefix(vm.global16(0x24))}"
            }
        }
        machine.note("display menu", "not shown: display type ${hexWithPrefix(vm.global16(0x24))} chosen")
    }

    // 0x83a2: cs:[0x24] = tipo rilevato. CGA e Hercules vanno avanti; Tandy, Amstrad, EGA e VGA avrebbero il
    // menu (qui displayChoice); gli altri tipi diventano 2. Poi 0x8467: cs:[0x422] = cs:[0x423] = 0; modo BIOS 7
    // -> Hercules; tipo 2 -> modo 4 (CGA); altrimenti cs:[0x422] = 1, VGA -> cs:[0x423] = 1 e tipo 5,
    // cs:[0x41f] = memoria della EGA.
    fun displaySetup(vm: ScriptVm, machine: Machine, display: Int) {
        val kind = detectAdapter(vm, machine)
        vm.setGlobal16(0x24, kind)
        if (kind != 2 && kind != 0x80) {
            var hasMenu = kind in menuTypes
            if (!hasMenu && (kind == 4 || kind == 5)) {
                hasMenu = true
                vm.setGlobal16(0x24, 5)
            }
            if (hasMenu) displayChoice(vm, machine, display) else vm.setGlobal16(0x24, 2)
        }
        vm.setGlobal8(0x422, 0)
        vm.setGlobal8(0x423, 0)
        if (vm.memory.read8(0x449) == 7) {
            herculesSetup(vm, machine)
            vm.setGlobal16(0x24, 0x80)
            return
        }
        if (vm.global16(0x24) == 2) {
            machine.note("INT 10h AX=0004h", "CGA 320x200, 4 colours")
            return
        }
        vm.setGlobal8(0x422, 1)
        if (vm.global16(0x24) == 4 || vm.global16(0x24) == 5) {
            vm.setGlobal8(0x423, 1)
            vm.setGlobal16(0x24, 5)
        }
        vm.setGlobal8(0x41F, machine.egaMemory)
        val palette = if (vm.global8(0x423) == 1) "DAC 0x9592" else "attribute registers 0x94b4"
        machine.note("INT 10h AX=000Dh", "EGA 320x200, 16 colours; palette $palette from cs:0x9494")
    }

    // 0x8544: registri grafici della Hercules, byte del modo BIOS = 4, bit 4 del byte dell'equipaggiamento
    // azzerato, memoria video b000:0000 azzerata (0xfffe parole: l'offset gira dentro il segmento),
    // cs:[0x51c] = 1 (niente mouse).
    fun herculesSetup(vm: ScriptVm, machine: Machine) {
        vm.memory.write8(0x449, 4)
        vm.memory.write8(0x410, vm.memory.read8(0x410) and 0xEF)
        var di = 0
        repeat(0xFFFE) {
            vm.memory.write16(0xB0000 + di, 0)
            di = (di + 2) and 0xFFFF
        }
        vm.setGlobal8(0x51C, 1)
        machine.note("Hercules", "graphics mode registers")
    }

    // ------------------------------------------------------------------ suono, timer, joystick, mouse

    // 0x8ab0: nel record del canale dei toni a cs:di si azzerano stato, modo, priorità, volume e altezza bassa.
    fun initChannel(vm: ScriptVm, di: Int) {
        vm.setGlobal8(di, 0)
        vm.setGlobal8(di + 2, 0)
        vm.setGlobal8(di + 1, 0)
        vm.setGlobal16(di + 6, 0)
        vm.setGlobal8(di + 0xA, 0)
    }

    // 0x8a9a: i tre record dei canali dei toni.
    fun initChannels(vm: ScriptVm) {
        for (di in listOf(0x8FF, 0x90D, 0x91B)) initChannel(vm, di)
    }

    // 0x8a1c: interrupt 0Fh -> 1040:8a15, i canali dei toni, il vettore e il divisore del timer del gioco per i
    // lettori dei campioni (cs:[0x87fa] = 1040:70e1, cs:[0x87fe] = 0x5d2a); con una scheda AdLib cs:[0x87e0] = 1
    // e il bit 0x20 di cs:[0x516].
    fun soundSetup(vm: ScriptVm, machine: Machine) {
        swapVector(vm, 0x0F, 0x8808, 0x8A15)
        initChannels(vm)
        vm.setGlobal16(0x87FA, Interrupts.TIMER_HANDLER)
        vm.setGlobal16(0x87FC, CODE_SEGMENT)
        vm.setGlobal16(0x87FE, 0x5D2A)
        vm.setGlobal8(0x87E0, 0)
        if (machine.soundDevice) {
            vm.setGlobal8(0x87E0, 1)
            vm.setGlobal16(0x516, vm.global16(0x516) or 0x20)
        }
    }

    // 0x765d: interrupt 8 -> il gestore di calibrazione 0x85ab finché scrive un conteggio in cs:[0x527];
    // cs:[0x510] = cs:[0x511] = conteggio / 0x5d2a (o 1); timer a 50 Hz; cs:[0x514] = cs:[0x515] = 0x10;
    // interrupt 8 -> 0x70e1; poi il ciclo di misura della velocità finché il timer porta cs:[0x513] a 2:
    // cs:[0x518] = giri / 40.
    fun timerSetup(vm: ScriptVm, machine: Machine) {
        swapVector(vm, 8, 0x529, Interrupts.CALIBRATION_HANDLER)
        vm.setGlobal16(0x527, 0)
        var counted = false
        for (attempt in 0 until 0x10000) {
            timerInterrupt(vm)
            if (vm.global16(0x527) != 0) {
                counted = true
                break
            }
        }
        if (!counted) throw EngineHang("the timer count reads 0 every time")
        vm.setGlobal8(0x510, 1)
        vm.setGlobal8(0x511, 1)
        val ticksPerBiosTick = vm.global16(0x527) / 0x5D2A
        if (ticksPerBiosTick != 0) {
            vm.setGlobal8(0x511, ticksPerBiosTick)
            vm.setGlobal8(0x510, ticksPerBiosTick)
        }
        machine.note("timer", "channel 0 divisor 0x5d2a (50 Hz)")
        vm.setGlobal8(0x514, 0x10)
        vm.setGlobal8(0x515, 0x10)
        vm.memory.write16(0x20, Interrupts.TIMER_HANDLER)
        vm.memory.write16(0x22, CODE_SEGMENT)
        vm.setGlobal8(0x513, 0)
        val count = minOf(machine.speedCount, MemoryLayout.SPEED_LOOP_END)
        while (vm.global8(0x513) != 2) timerInterrupt(vm)
        vm.setGlobal16(0x518, count.floorDiv(0x28))
    }

    // 0x7910: cs:[0x5b6e] = cs:[0x5b6f] = 0; con gli assi 1 e 2 presenti cs:[0x5b6a], cs:[0x5b6c], cs:[0x5b6e] = 1
    // e il bit 1 di cs:[0x516]; con gli assi 3 e 4 cs:[0x5b6f] = 1 e il bit 2 di cs:[0x516].
    fun joystickSetup(vm: ScriptVm, machine: Machine) {
        vm.setGlobal8(0x5B6E, 0)
        vm.setGlobal8(0x5B6F, 0)
        val axes = machine.joystick ?: emptyList()
        val axis1 = axes.getOrNull(0)
        val axis2 = axes.getOrNull(1)
        val axis3 = axes.getOrNull(2)
        val axis4 = axes.getOrNull(3)
        if (axis1 != null) {
            vm.setGlobal16(0x5B6A, axis1)
            if (axis2 != null) {
                vm.setGlobal16(0x5B6C, axis2)
                vm.setGlobal8(0x5B6E, 1)
                vm.setGlobal16(0x516, vm.global16(0x516) or 1)
            }
        }
        if (axis3 != null && axis4 != null) {
            vm.setGlobal8(0x5B6F, 1)
            vm.setGlobal16(0x516, vm.global16(0x516) or 2)
        }
    }

    // 0x7a19: se l'opzione m non l'ha già alzato, cs:[0x51c] = 1 e INT 33h AX=0; con il driver, sulla EGA e VGA
    // il puntatore va a (0xa0, 0x64), cs:[0x51c] = 0 e il bit 4 di cs:[0x516]. Poi cs:[0x46c] = 0xff (puntatore nascosto).
    fun mouseSetup(vm: ScriptVm, machine: Machine) {
        if (vm.global8(0x51C) == 0) {
            vm.setGlobal8(0x51C, 1)
            machine.note("INT 33h AX=0000h", if (machine.mouse) "driver present" else "no driver")
            if (machine.mouse) {
                vm.mouse = Mouse()
                if (vm.global8(0x422) == 1) IoStatements.mouseSetPosition(vm, 0xA0, 0x64)
                vm.setGlobal8(0x51C, 0)
                vm.setGlobal16(0x516, vm.global16(0x516) or 4)
            }
        }
        vm.setGlobal8(0x46C, 0xFF)
    }

    // ------------------------------------------------------------------ pagina di lavoro

    // 0xd12c: azzera il rettangolo di ritaglio cs:[0x497..0x49f] nel buffer di lavoro della CGA (segmento
    // cs:[0x3ff]; righe pari e dispari a 0x2000 di distanza), cs:[0x49f] parole per riga.
    fun clearCgaBuffer(vm: ScriptVm) {
        val x0 = vm.global16(0x497)
        val y0 = vm.global16(0x499)
        val y1 = vm.global16(0x49D)
        val words = vm.global16(0x49F)
        var di = (0x50 * ((signed16(y0) shr 1) and 0xFFFF) + (x0 shr 2)) and 0xFFFF
        if ((y0 and 1) != 0) di = di xor 0x2000
        val segment = vm.global16(0x3FF)
        var rows = (y1 - y0 + 1) and 0xFFFF
        val step = (0x50 - 2 * words) and 0xFFFF
        while (true) {
            repeat(words) {
                vm.memory.write16(segment * 16 + di, 0)
                di = (di + 2) and 0xFFFF
            }
            rows = (rows - 1) and 0xFFFF
            if (rows == 0) return
            di = ((di + step) and 0xFFFF) xor 0x2000
            if ((di and 0x2000) != 0) di = (di - 0x50) and 0xFFFF
        }
    }

    // 0x9709: cs:[0x403] = 0x2000 (la pagina di lavoro); azzera il rettangolo di ritaglio lì attraverso il
    // controller grafico (write mode 2, tutti i piani, colore 0): byte a000:(0x2000 + 40 y + x / 8),
    // (x1 - x0) / 8 + 1 per riga.
    fun clearEgaPage(vm: ScriptVm, machine: Machine) {
        vm.setGlobal16(0x403, 0x2000)
        val x0 = vm.global16(0x497)
        val y0 = vm.global16(0x499)
        val rowStart = (((y0 * 5) and 0xFFFF) shl 6) and 0xFFFF
        var di = ((rowStart + x0) and 0xFFFF) shr 3
        di = (di + vm.global16(0x403)) and 0xFFFF
        var width = (vm.global16(0x49B) - x0) and 0xFFFF
        if (width == 0) return
        width = width shr 3
        val skip = (0x27 - width) and 0xFFFF
        var rows = (vm.global16(0x49D) - y0 + 1) and 0xFFFF
        width += 1
        machine.note("EGA", "write mode 2, colour 0")
        while (true) {
            repeat(width) {
                vm.memory.write8(0xA0000 + di, 0)
                di = (di + 1) and 0xFFFF
            }
            di = (di + skip) and 0xFFFF
            rows = (rows - 1) and 0xFFFF
            if (rows == 0) return
        }
    }

    // ------------------------------------------------------------------ MAIN.IO

    // 0x63d3: cs:[0x383] = cs:[0x381] = 0 e la classe 0 da MAIN.IO (cs:0x65ea), che si carica come livello.
    fun loadMain(vm: ScriptVm, machine: Machine) {
        vm.setGlobal16(0x383, 0)
        vm.setGlobal16(0x381, 0)
        val name = FlowStatements.latin1(FlowStatements.cstring(vm.memory, ENGINE_BASE + 0x65EA))
        LifeStatements.loadClass(vm, name)
        machine.note("file", "$name: level loaded, object heap at segment ${hex(vm.es, 4)}")
    }

    // ------------------------------------------------------------------ aiuti

    // Un interrupt del timer: il gestore a cui punta il vettore, poi quello del BIOS se il primo glielo passa.
    fun timerInterrupt(vm: ScriptVm) {
        if (Interrupts.dispatchTimer(vm)) Interrupts.biosTimer(vm)
    }

    // INT 21h AH=35h / AH=25h: salva il vettore n in cs:[save] (offset, segmento) e lo punta a 1040:handler.
    fun swapVector(vm: ScriptVm, number: Int, save: Int, handler: Int) {
        val segment = vm.memory.read16(4 * number + 2)
        val offset = vm.memory.read16(4 * number)
        vm.setGlobal16(save, offset)
        vm.setGlobal16(save + 2, segment)
        vm.memory.write16(4 * number, handler)
        vm.memory.write16(4 * number + 2, CODE_SEGMENT)
    }

    private fun setGlobals(vm: ScriptVm, values: List<Pair<Int, Int>>) {
        for ((offset, value) in values) vm.setGlobal16(offset, value)
    }

    // Esadecimale con il prefisso 0x (dopo il segno), per i messaggi.
    private fun hexWithPrefix(value: Int): String =
        if (value < 0) "-0x" + (-value).toString(16) else "0x" + value.toString(16)
}
