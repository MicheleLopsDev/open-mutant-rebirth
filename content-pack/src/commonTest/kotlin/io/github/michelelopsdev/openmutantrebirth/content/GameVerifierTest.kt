package io.github.michelelopsdev.openmutantrebirth.content

import kotlin.test.Test
import kotlin.test.assertEquals

class GameVerifierTest {
    private val verifier = GameVerifier(testGame)

    @Test
    fun `i file giusti sono riconosciuti`() {
        assertEquals(VerificationResult.Recognized, verifier.verify(testGameFiles()))
    }

    @Test
    fun `i nomi in minuscolo vanno bene`() {
        val files = testGameFiles()
        val content = files.read("MAIN.IO")!!
        files.remove("MAIN.IO")
        files.write("main.io", content)
        assertEquals(VerificationResult.Recognized, verifier.verify(files))
    }

    @Test
    fun `dice quali file mancano`() {
        val files = testGameFiles()
        files.remove("MAIN.IO")
        files.remove("SOS.FIC")
        assertEquals(VerificationResult.MissingFiles(listOf("MAIN.IO", "SOS.FIC")), verifier.verify(files))
    }

    @Test
    fun `dice quali file sono diversi`() {
        val files = testGameFiles()
        files.write("CAC40.FIC", byteArrayOf(4, 6))
        assertEquals(VerificationResult.DifferentFiles(listOf("CAC40.FIC")), verifier.verify(files))
    }

    @Test
    fun `un file più lungo è diverso`() {
        val files = testGameFiles()
        files.write("MAIN.IO", byteArrayOf(1, 2, 3, 0))
        assertEquals(VerificationResult.DifferentFiles(listOf("MAIN.IO")), verifier.verify(files))
    }

    @Test
    fun `SOS FIC modificato si accetta`() {
        val files = testGameFiles()
        files.write("SOS.FIC", byteArrayOf(1, 2, 3, 4, 5, 6))
        assertEquals(VerificationResult.Recognized, verifier.verify(files))
    }

    @Test
    fun `i file in più si ignorano`() {
        val files = testGameFiles()
        files.write("DP30.COM", byteArrayOf(0))
        files.write("METAL.EXE", byteArrayOf(0))
        assertEquals(VerificationResult.Recognized, verifier.verify(files))
    }
}
