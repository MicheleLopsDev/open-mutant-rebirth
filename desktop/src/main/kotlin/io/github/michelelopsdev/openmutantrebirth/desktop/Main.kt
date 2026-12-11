package io.github.michelelopsdev.openmutantrebirth.desktop

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.ui.App
import javax.swing.UIManager

fun main() {
    // La finestra "Scegli cartella" con l'aspetto del sistema e non quello di Java.
    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    application {
        // Lo schermo del gioco alla scala 3 (960 x 600) più la barra in alto e il bordo della finestra.
        val state = rememberWindowState(width = 980.dp, height = 680.dp)
        // La versione arriva dal pacchetto (desktop/build.gradle.kts); avviato da Gradle non c'è.
        val version = System.getProperty("omr.version")?.let { " $it" } ?: ""
        Window(
            onCloseRequest = ::exitApplication,
            title = "Open Mutant Rebirth$version",
            icon = painterResource("icon.png"),
            state = state,
        ) {
            App(
                dataFolder = dataFolder(),
                pickGameFolder = { onPicked -> pickFolder(window)?.let { onPicked(readGameFolder(it)) } },
            )
        }
    }
}
