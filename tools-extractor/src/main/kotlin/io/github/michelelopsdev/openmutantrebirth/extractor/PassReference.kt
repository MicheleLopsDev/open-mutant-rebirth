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
    val sounds: List<String> = emptyList(),
) {
    // Rimette questo stato nella VM.
    fun restore(vm: ScriptVm) {
        vm.es = es
        vm.bp = bp
        vm.ds = ds
        vm.si = si
        vm.dx = dx
        vm.cx = cx
        vm.bx = bx
        vm.pitCount = pitCount
        vm.palette = palette?.let { values -> ByteArray(values.size) { values[it].toByte() } }
        vm.soundLog.clear()
        // Le registrazioni vengono da un Game, che tiene lo stato dei tasti Shift, Ctrl e Alt uguale al byte del BIOS.
        vm.shiftFlags = vm.memory.read8(0x417)
    }

    companion object {
        fun of(vm: ScriptVm) = VmState(
            vm.es, vm.bp, vm.ds, vm.si, vm.dx, vm.cx, vm.bx, vm.pitCount,
            vm.palette?.map { it.toInt() and 0xFF },
            vm.soundLog.map { it.describe() },
        )

        // Il JSON ha solo numeri interi, la palette come lista di numeri (o null) e i suoni come lista di testi senza
        // virgolette né parentesi quadre: bastano le espressioni regolari.
        fun read(file: File): VmState {
            val text = file.readText()
            val numbers = Regex("\"(\\w+)\"\\s*:\\s*(\\d+)").findAll(text)
                .associate { it.groupValues[1] to it.groupValues[2].toInt() }
            val palette = Regex("\"dac\"\\s*:\\s*\\[([0-9,\\s]*)]").find(text)?.groupValues?.get(1)
                ?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.map { it.toInt() }
            val sounds = Regex("\"sounds\"\\s*:\\s*\\[([^\\]]*)]").find(text)?.groupValues?.get(1)
                ?.let { list -> Regex("\"([^\"]*)\"").findAll(list).map { it.groupValues[1] }.toList() } ?: emptyList()
            return VmState(
                numbers.getValue("es"), numbers.getValue("bp"), numbers.getValue("ds"), numbers.getValue("si"),
                numbers.getValue("dx"), numbers.getValue("cx"), numbers.getValue("bx"), numbers.getValue("pit_count"),
                palette, sounds,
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
        VmState.read(File(folder, "$name-before.json")).restore(vm)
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

}

// Un'immagine salvata con gzip dal riferimento.
fun readImage(file: File): ByteArray = GZIPInputStream(file.inputStream()).use { it.readBytes() }
