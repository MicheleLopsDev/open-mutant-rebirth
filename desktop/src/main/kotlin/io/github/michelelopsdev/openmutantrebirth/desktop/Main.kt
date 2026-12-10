package io.github.michelelopsdev.openmutantrebirth.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.michelelopsdev.openmutantrebirth.ui.App

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Open Mutant Rebirth") {
        App()
    }
}
