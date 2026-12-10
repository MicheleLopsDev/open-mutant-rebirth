package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.michelelopsdev.openmutantrebirth.content.GameInstaller
import io.github.michelelopsdev.openmutantrebirth.content.loadSupportedGame
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles

// La piattaforma passa la sua cartella dei dati e il modo di scegliere la cartella del gioco;
// il resto è uguale su PC e Android. pickGameFolder riceve la funzione da chiamare con i file letti.
@Composable
fun App(
    dataFolder: String,
    pickGameFolder: (onPicked: (GameFiles) -> Unit) -> Unit,
) {
    val installer = remember { GameInstaller(dataFolder, loadSupportedGame()) }
    var state by remember {
        mutableStateOf(if (installer.isInstalled()) ImportState.Installed else ImportState.NoGame)
    }
    // Per ora, a gioco installato, la schermata resta questa: il motore arriva con la fase 1.
    ImportScreen(
        state = state,
        onPickFolder = { pickGameFolder { files -> state = importStateFor(installer.install(files)) } },
    )
}
