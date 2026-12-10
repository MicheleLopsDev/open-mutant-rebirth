package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.MemoryLayout
import io.github.michelelopsdev.openmutantrebirth.engine.environmentAndTables
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReferenceImageTest {
    @Test
    fun `due memorie uguali non hanno differenze`() {
        assertNull(ReferenceImage(byteArrayOf(1, 2, 3)).firstDifference(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun `trova il primo byte diverso e conta gli altri`() {
        val difference = ReferenceImage(byteArrayOf(1, 2, 3, 4)).firstDifference(byteArrayOf(1, 9, 3, 8))
        assertEquals(MemoryDifference(1, 2, 9, 2), difference)
    }

    @Test
    fun `una differenza in una tabella ne dice il nome`() {
        val reference = environmentAndTables().bytes
        val ours = reference.copyOf()
        val address = MemoryLayout.ENGINE_BASE + 0x91B4 + 1
        ours[address] = 0
        val description = ReferenceImage(reference).firstDifference(ours)!!.describe()
        assertTrue("1040:91b5 (bit reversal)" in description, description)
    }

    // L'immagine del riferimento non è nel repository: la cartella si indica in local.properties
    // con "omr.reference.dir" (docs/10-sessione-2-memoria.md). Senza quella riga il test non controlla nulla.
    @Test
    fun `ambiente e tabelle sono identici al riferimento`() {
        val folder = System.getProperty("omr.reference.dir")
        if (folder == null) {
            println("ReferenceImageTest saltato: manca omr.reference.dir in local.properties")
            return
        }
        val reference = ReferenceImage.read(File(folder, "environment-and-tables.bin"))
        val difference = reference.firstDifference(environmentAndTables().bytes)
        assertNull(difference, difference?.describe())
    }
}
