package io.github.michelelopsdev.openmutantrebirth.engine

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProgramDataTest {
    private fun ByteArray.unsigned(index: Int): Int = this[index].toInt() and 0xFF

    @Test
    fun `l'inversione dei bit trasforma 0x01 in 0x80`() {
        val table = ProgramData.bitReverse()
        assertEquals(0x80, table.unsigned(0x01))
        assertEquals(0x0F, table.unsigned(0xF0))
        assertEquals(0xFF, table.unsigned(0xFF))
    }

    @Test
    fun `le potenze di dieci vanno da 10000 a 1`() {
        val table = ProgramData.powersOfTen()
        val words = (0 until 5).map { table.unsigned(2 * it) or (table.unsigned(2 * it + 1) shl 8) }
        assertEquals(listOf(10000, 1000, 100, 10, 1), words)
    }

    @Test
    fun `i passi dei suoni sono i numeri di Fibonacci con il segno`() {
        val steps = ProgramData.fibonacciDeltas().map { it.toInt() }
        assertEquals(listOf(-34, -21, -13, -8, -5, -3, -2, -1, 1, 2, 3, 5, 8, 13, 21, 34), steps)
    }

    @Test
    fun `le direzioni sono 26 voci di tre byte`() {
        val table = ProgramData.directions()
        assertEquals(1 + 26 * 3, table.size)
        assertEquals(25, table[0].toInt())
        assertContentEquals(byteArrayOf(1, 0, 0), table.copyOfRange(1, 4))
        assertContentEquals(byteArrayOf(0, 0, -1), table.copyOfRange(table.size - 3, table.size))
    }

    @Test
    fun `la maschera di un pixel al bit 0 è il bit 15`() {
        val table = ProgramData.edgeMasks()
        assertEquals(256, table.size)
        assertEquals(0x80, table.unsigned(0))
        assertEquals(0x00, table.unsigned(1))
    }

    @Test
    fun `i divisori del timer`() {
        val table = ProgramData.deviceDivisors()
        val first = table.unsigned(2) or (table.unsigned(3) shl 8)
        assertEquals(1193, first)
        assertContentEquals(table.copyOfRange(0, 2), table.copyOfRange(2, 4))
    }

    @Test
    fun `la tabella dei tasti ha 127 voci`() {
        assertEquals(127, ProgramData.keyTable.size)
    }

    @Test
    fun `nessuna tabella si sovrappone a un'altra`() {
        val tables = ProgramData.tables()
        for ((previous, next) in tables.zipWithNext()) {
            assertTrue(
                previous.offset + previous.bytes.size <= next.offset,
                "${previous.name} a ${hex(previous.offset)} si sovrappone a ${next.name} a ${hex(next.offset)}",
            )
        }
        val last = tables.last()
        assertTrue(last.offset + last.bytes.size <= 0x10000)
    }

    @Test
    fun `install scrive le tabelle nel segmento del motore`() {
        val image = MemoryImage()
        ProgramData.install(image)
        assertEquals(0x80, image.read8(MemoryLayout.ENGINE_SEGMENT, 0x91B4 + 1))
        assertEquals('M'.code, image.read8(MemoryLayout.ENGINE_SEGMENT, 0x65EA))
    }
}
