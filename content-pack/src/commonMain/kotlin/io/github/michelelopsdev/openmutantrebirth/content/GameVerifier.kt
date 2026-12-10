package io.github.michelelopsdev.openmutantrebirth.content

import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles

sealed interface VerificationResult {
    data object Recognized : VerificationResult

    data class MissingFiles(val names: List<String>) : VerificationResult

    data class DifferentFiles(val names: List<String>) : VerificationResult
}

// Controlla che i file scelti dall'utente siano la versione supportata.
// I file in più (METAL.EXE, HIGH, DP30.COM...) si ignorano.
class GameVerifier(private val game: SupportedGame) {
    fun verify(files: GameFiles): VerificationResult {
        val missing = game.requiredFileNames().filterNot { files.has(it) }
        if (missing.isNotEmpty()) return VerificationResult.MissingFiles(missing)

        val different = game.checkedFiles.filterNot { isSame(it, files.read(it.name)!!) }.map { it.name }
        if (different.isNotEmpty()) return VerificationResult.DifferentFiles(different)

        return VerificationResult.Recognized
    }

    private fun isSame(expected: CheckedFile, content: ByteArray): Boolean =
        content.size == expected.size && sha256Hex(content) == expected.sha256
}
