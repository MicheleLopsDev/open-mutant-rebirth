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
// il resto è uguale su PC e Android. pickGameFolder riceve la funzione da chiamare con i file letti; inBackground
// ferma il gioco quando l'app non si vede; touchControls permette i tasti a schermo (Android senza gamepad né tastiera).
@Composable
fun App(
    dataFolder: String,
    pickGameFolder: (onPicked: (GameFiles) -> Unit) -> Unit,
    inBackground: Boolean = false,
    touchControls: Boolean = false,
    combineArrows: Boolean = false,
) {
    val installer = remember { GameInstaller(dataFolder, loadSupportedGame()) }
    var state by remember {
        mutableStateOf(if (installer.isInstalled()) ImportState.Installed else ImportState.NoGame)
    }
    if (state == ImportState.Installed) {
        GameScreen(
            files = remember { installer.installedFiles() },
            settingsPath = "$dataFolder/settings.properties",
            onFileSaved = installer::saveFile,
            inBackground = inBackground,
            touchControls = touchControls,
            combineArrows = combineArrows,
        )
        return
    }
    ImportScreen(
        state = state,
        onPickFolder = { pickGameFolder { files -> state = importStateFor(installer.install(files)) } },
    )
}
