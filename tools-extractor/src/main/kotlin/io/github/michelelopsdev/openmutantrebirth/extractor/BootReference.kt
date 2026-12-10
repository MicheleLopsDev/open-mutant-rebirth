package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.Boot
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import java.io.File

// I registri della VM alla prima passata degli script.
data class BootRegisters(val es: Int, val ds: Int, val si: Int, val bx: Int, val bp: Int)

// Il confronto dell'avvio con il riferimento per un display: null se memoria e registri coincidono.
class BootReference(private val folder: File) {
    fun compare(files: GameFiles, display: Int): String? {
        val vm = Boot.bootVm(files, display)
        val difference = ReferenceImage.read(File(folder, "boot-$display.bin")).firstDifference(vm.memory.bytes)
        if (difference != null) return difference.describe()
        val expected = readRegisters(File(folder, "boot-$display-registers.json"))
        val found = BootRegisters(vm.es, vm.ds, vm.si, vm.bx, vm.bp)
        if (expected != found) return "Registri diversi: attesi $expected, trovati $found."
        return null
    }

    companion object {
        // I display che si confrontano, con il nome da mostrare.
        val DISPLAYS = mapOf(
            Machine.DISPLAY_EGA to "EGA",
            Machine.DISPLAY_CGA to "CGA",
            Machine.DISPLAY_VGA to "VGA",
        )

        // Il JSON scritto da dump-reference.mjs ha solo numeri interi: basta un'espressione regolare.
        fun readRegisters(file: File): BootRegisters {
            val values = Regex("\"(\\w+)\"\\s*:\\s*(\\d+)").findAll(file.readText())
                .associate { it.groupValues[1] to it.groupValues[2].toInt() }
            return BootRegisters(
                values.getValue("es"),
                values.getValue("ds"),
                values.getValue("si"),
                values.getValue("bx"),
                values.getValue("bp"),
            )
        }
    }
}
