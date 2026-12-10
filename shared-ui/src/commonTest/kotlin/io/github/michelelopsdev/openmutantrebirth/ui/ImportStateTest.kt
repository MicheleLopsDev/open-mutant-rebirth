package io.github.michelelopsdev.openmutantrebirth.ui

import io.github.michelelopsdev.openmutantrebirth.content.VerificationResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ImportStateTest {
    @Test
    fun `gioco riconosciuto vuol dire installato`() {
        assertEquals(ImportState.Installed, importStateFor(VerificationResult.Recognized))
    }

    @Test
    fun `senza MAIN IO la cartella è quella sbagliata`() {
        val state = assertIs<ImportState.Failed>(
            importStateFor(VerificationResult.MissingFiles(listOf("MAIN.IO", "CAC40.FIC"))),
        )
        assertTrue(state.message.startsWith("Non trovo MAIN.IO in questa cartella"))
    }

    @Test
    fun `i file diversi sono elencati`() {
        val state = assertIs<ImportState.Failed>(
            importStateFor(VerificationResult.DifferentFiles(listOf("CITY.IO", "KEOPS.IO"))),
        )
        assertTrue("CITY.IO, KEOPS.IO" in state.message)
    }
}
