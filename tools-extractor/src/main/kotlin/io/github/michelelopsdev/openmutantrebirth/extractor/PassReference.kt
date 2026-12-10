package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.Memory
import io.github.michelelopsdev.openmutantrebirth.engine.Scheduler
import io.github.michelelopsdev.openmutantrebirth.engine.ScriptVm
import java.io.File
import java.util.zip.GZIPInputStream

// Lo stato della VM che non sta in memoria, come lo salva dump-reference.mjs.
data class VmState(
    val es: Int,
    val bp: Int,
    val ds: Int,
    val si: Int,
    val dx: Int,
    val cx: Int,
    val bx: Int,
    val pitCount: Int,
    val palette: List<Int>?,
) {
    companion object {
        fun of(vm: ScriptVm) = VmState(
            vm.es, vm.bp, vm.ds, vm.si, vm.dx, vm.cx, vm.bx, vm.pitCount,
            vm.palette?.map { it.toInt() and 0xFF },
        )

        // Il JSON ha solo numeri interi e la palette come lista di numeri (o null): basta un'espressione regolare.
        fun read(file: File): VmState {
            val text = file.readText()
            val numbers = Regex("\"(\\w+)\"\\s*:\\s*(\\d+)").findAll(text)
                .associate { it.groupValues[1] to it.groupValues[2].toInt() }
            val palette = Regex("\"dac\"\\s*:\\s*\\[([0-9,\\s]*)]").find(text)?.groupValues?.get(1)
                ?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.map { it.toInt() }
            return VmState(
                numbers.getValue("es"), numbers.getValue("bp"), numbers.getValue("ds"), numbers.getValue("si"),
                numbers.getValue("dx"), numbers.getValue("cx"), numbers.getValue("bx"), numbers.getValue("pit_count"),
                palette,
            )
        }
    }
}

// Il confronto di una passata degli script con il riferimento: si parte dallo stato del riferimento prima della
// passata, si esegue la nostra e si confronta con lo stato del riferimento dopo. null se coincidono.
class PassReference(private val folder: File) {
    fun compare(files: GameFiles, display: Int, frame: Int): String? {
        val name = "pass-$display-$frame"
        val vm = ScriptVm(Memory(readImage(File(folder, "$name-before.bin.gz"))), files)
        restore(vm, VmState.read(File(folder, "$name-before.json")))
        Scheduler.scriptPass(vm)
        return compareWithAfter(vm, display, frame)
    }

    // Confronta la VM, dopo una passata, con lo stato del riferimento dopo la stessa passata.
    fun compareWithAfter(vm: ScriptVm, display: Int, frame: Int): String? {
        val name = "pass-$display-$frame"
        val difference = ReferenceImage(readImage(File(folder, "$name-after.bin.gz"))).firstDifference(vm.memory.bytes)
        if (difference != null) return difference.describe()
        val expected = VmState.read(File(folder, "$name-after.json"))
        val found = VmState.of(vm)
        if (expected != found) return "Stato diverso: atteso $expected, trovato $found."
        return null
    }

    private fun restore(vm: ScriptVm, state: VmState) {
        vm.es = state.es
        vm.bp = state.bp
        vm.ds = state.ds
        vm.si = state.si
        vm.dx = state.dx
        vm.cx = state.cx
        vm.bx = state.bx
        vm.pitCount = state.pitCount
        vm.palette = state.palette?.let { values -> ByteArray(values.size) { values[it].toByte() } }
    }

    private fun readImage(file: File): ByteArray = GZIPInputStream(file.inputStream()).use { it.readBytes() }
}
