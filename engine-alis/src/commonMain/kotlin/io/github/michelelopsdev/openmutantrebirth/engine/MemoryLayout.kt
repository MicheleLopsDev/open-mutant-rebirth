package io.github.michelelopsdev.openmutantrebirth.engine

// Portato da metal-mutant-web, engine/boot.js e engine/vm.js (MIT).
// Dove stanno le cose nella memoria del PC originale. Accanto a ogni costante, il nome nel riferimento.
object MemoryLayout {
    const val MEMORY_SIZE = 0x200000 // MEMSZ: 2 MB
    const val ENGINE_BASE = 0x10400 // CS: inizio lineare del segmento del motore
    const val ENGINE_SEGMENT = ENGINE_BASE shr 4 // CODE_SEG: 0x1040
    const val PSP_SEGMENT = 0xFF0 // PSP_SEG: il Program Segment Prefix che DOS prepara
    const val IRET_STUB = 0x7F0 // IRET_STUB: dove puntano tutti i vettori di interrupt all'avvio
    const val ENGINE_END = 0xD255 // ENGINE_END: fine del motore; i buffer partono dal paragrafo dopo
    const val SPEED_LOOP_END = 0x7FFF // SPEED_LOOP: il ciclo che misura la velocità si ferma qui (0x76f5)
}
