package io.github.michelelopsdev.openmutantrebirth.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.michelelopsdev.openmutantrebirth.content.readGameFolder
import io.github.michelelopsdev.openmutantrebirth.ui.App
import javax.swing.UIManager

fun main() {
    // La finestra "Scegli cartella" con l'aspetto del sistema e non quello di Java.
    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    application {
        Window(onCloseRequest = ::exitApplication, title = "Open Mutant Rebirth") {
            App(
                dataFolder = dataFolder(),
                pickGameFolder = { onPicked -> pickFolder(window)?.let { onPicked(readGameFolder(it)) } },
            )
        }
    }
}
