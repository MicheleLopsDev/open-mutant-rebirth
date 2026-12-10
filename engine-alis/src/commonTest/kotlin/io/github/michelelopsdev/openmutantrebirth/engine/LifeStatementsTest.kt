package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LifeStatementsTest {
    private val files = GameFiles().also { it.write("MAIN.IO", byteArrayOf(1, 2, 3)) }

    @Test
    fun `Dos trova i file senza distinzione di maiuscole`() {
        val dos = Dos(files)
        assertNotNull(dos.open("main.io"))
        assertNotNull(dos.open("C:\\MAIN.IO"))
    }

    @Test
    fun `Dos dà null per un file che manca`() {
        assertNull(Dos(files).open("LEVEL1.IO"))
    }

    @Test
    fun `farAdd porta il riporto dell'offset nel segmento`() {
        assertEquals(FarPointer(0x2001, 0), LifeStatements.farAdd(0x1000, 0xFFF0, 0x20, 0))
    }

    @Test
    fun `farAdd conta la parola alta a blocchi di 64 KB`() {
        assertEquals(FarPointer(0x2000, 5), LifeStatements.farAdd(0x1000, 5, 0, 0x0001))
    }
}
