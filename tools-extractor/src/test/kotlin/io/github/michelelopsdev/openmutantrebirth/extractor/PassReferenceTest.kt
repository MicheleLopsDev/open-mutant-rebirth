package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.engine.Boot
import io.github.michelelopsdev.openmutantrebirth.engine.Scheduler
import java.io.File
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PassReferenceTest {
    @Test
    fun `legge lo stato della VM dal JSON del riferimento`() {
        val file = createTempFile(suffix = ".json")
        file.writeText("""{"es":7900,"bp":116,"ds":8996,"si":4532,"dx":0,"cx":0,"bx":132,"pit_count":64914,"dac":[1,2]}""")
        assertEquals(VmState(7900, 116, 8996, 4532, 0, 0, 132, 64914, listOf(1, 2)), VmState.read(file.toFile()))
        file.toFile().delete()
    }

    // File del gioco e registrazioni del riferimento non sono nel repository: le cartelle si indicano in
    // local.properties con "omr.game.dir" e "omr.reference.dir". Senza quelle righe i test non controllano nulla.
    @Test
    fun `le passate dei frame 0, 1 e 2 sono identiche al riferimento`() {
        val (gameFolder, referenceFolder) = folders() ?: return
        val reference = PassReference(referenceFolder)
        for ((display, name) in BootReference.DISPLAYS) {
            for (frame in 0 until FRAMES) {
                assertNull(reference.compare(readGameFolder(gameFolder), display, frame), "$name, frame $frame")
            }
        }
    }

    // Il frame 3 cambia livello e crea gli oggetti; i frame 4-10 aggiungono e tolgono i nodi da disegnare (0x49, 0x4b,
    // 0xa7). Servono le registrazioni di almeno 11 frame; con meno il test non controlla nulla.
    @Test
    fun `le passate dei frame 3-10, con il cambio di livello e gli oggetti da disegnare, sono identiche al riferimento`() {
        val (gameFolder, referenceFolder) = folders() ?: return
        if (!File(referenceFolder, "pass-5-10-before.bin.gz").isFile) return println("Mancano le registrazioni dei frame 3-10")
        val reference = PassReference(referenceFolder)
        for ((display, name) in BootReference.DISPLAYS) {
            for (frame in 3..10) {
                assertNull(reference.compare(readGameFolder(gameFolder), display, frame), "$name, frame $frame")
            }
        }
    }

    // Il frame 186 fa partire il primo suono: la passata deve lasciare nel registro lo stesso tono del riferimento.
    @Test
    fun `le passate dei frame 186-190, con il primo suono, sono identiche al riferimento`() {
        val (gameFolder, referenceFolder) = folders() ?: return
        if (!File(referenceFolder, "pass-5-190-before.bin.gz").isFile) return println("Mancano le registrazioni dei frame 186-190")
        val reference = PassReference(referenceFolder)
        for ((display, name) in BootReference.DISPLAYS) {
            for (frame in 186..190) {
                assertNull(reference.compare(readGameFolder(gameFolder), display, frame), "$name, frame $frame")
            }
        }
    }

    // Il frame 516 spegne un oggetto, il 517 ne distrugge uno e scarica una classe; il 1070-1076 mandano messaggi
    // e leggono un file.
    @Test
    fun `le passate con distruzione, scaricamento, messaggi e file sono identiche al riferimento`() {
        val (gameFolder, referenceFolder) = folders() ?: return
        if (!File(referenceFolder, "pass-5-1076-before.bin.gz").isFile) return println("Mancano le registrazioni dei frame 516-1076")
        val reference = PassReference(referenceFolder)
        for ((display, name) in BootReference.DISPLAYS) {
            for (frame in (516..520) + (1070..1076)) {
                assertNull(reference.compare(readGameFolder(gameFolder), display, frame), "$name, frame $frame")
            }
        }
    }

    @Test
    fun `la passata del frame 0 dal nostro avvio è identica al riferimento`() {
        val (gameFolder, referenceFolder) = folders() ?: return
        val reference = PassReference(referenceFolder)
        for ((display, name) in BootReference.DISPLAYS) {
            val vm = Boot.bootVm(readGameFolder(gameFolder), display)
            Scheduler.scriptPass(vm)
            assertNull(reference.compareWithAfter(vm, display, 0), "$name, frame 0 dall'avvio")
        }
    }

    private fun folders(): Pair<File, File>? {
        val gameFolder = System.getProperty("omr.game.dir")
        val referenceFolder = System.getProperty("omr.reference.dir")
        if (gameFolder == null || referenceFolder == null) {
            println("PassReferenceTest saltato: mancano omr.game.dir o omr.reference.dir in local.properties")
            return null
        }
        return Pair(File(gameFolder), File(referenceFolder))
    }

    companion object {
        const val FRAMES = 3
    }
}
