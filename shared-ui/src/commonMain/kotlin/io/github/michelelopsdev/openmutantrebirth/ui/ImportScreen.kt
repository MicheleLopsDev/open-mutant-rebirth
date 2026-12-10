package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.michelelopsdev.openmutantrebirth.content.VerificationResult

// Cosa mostra la schermata di importazione. La verifica dura una frazione di secondo,
// quindi non serve uno stato "verifica in corso".
sealed interface ImportState {
    data object NoGame : ImportState

    data object Installed : ImportState

    data class Failed(val message: String) : ImportState
}

@Composable
fun ImportScreen(state: ImportState, onPickFolder: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText("Open Mutant Rebirth", style = TextStyle(color = Color.White, fontSize = 28.sp))
        BasicText(
            text = when (state) {
                ImportState.NoGame -> "Per giocare serve la tua copia di Metal Mutant per MS-DOS."
                ImportState.Installed -> "Gioco installato."
                is ImportState.Failed -> state.message
            },
            style = TextStyle(color = if (state is ImportState.Failed) Color(0xFFFF8A80) else Color.White),
        )
        if (state != ImportState.Installed) {
            Box(
                modifier = Modifier
                    .background(Color(0xFF2E7D32))
                    .clickable(onClick = onPickFolder)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                BasicText("Scegli la cartella del gioco", style = TextStyle(color = Color.White))
            }
        }
    }
}

fun importStateFor(result: VerificationResult): ImportState = when (result) {
    VerificationResult.Recognized -> ImportState.Installed
    is VerificationResult.MissingFiles ->
        if ("MAIN.IO" in result.names) {
            ImportState.Failed("Non trovo MAIN.IO in questa cartella. Scegli la cartella METALMUT, quella con i file .IO.")
        } else {
            ImportState.Failed("Mancano questi file: ${result.names.joinToString(", ")}.")
        }
    is VerificationResult.DifferentFiles ->
        ImportState.Failed(
            "Questi file sono diversi da quelli della versione supportata: ${result.names.joinToString(", ")}. " +
                "Non ho copiato nulla.",
        )
}
