package io.github.michelelopsdev.openmutantrebirth.content

import kotlin.test.Test
import kotlin.test.assertEquals

// Valori di riferimento pubblicati nello standard FIPS 180-2.
class Sha256Test {
    @Test
    fun `impronta della stringa abc`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex("abc".encodeToByteArray()),
        )
    }

    @Test
    fun `impronta di un file vuoto`() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            sha256Hex(ByteArray(0)),
        )
    }
}
