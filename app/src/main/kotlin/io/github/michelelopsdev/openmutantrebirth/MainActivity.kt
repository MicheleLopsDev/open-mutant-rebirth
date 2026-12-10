package io.github.michelelopsdev.openmutantrebirth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.michelelopsdev.openmutantrebirth.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La scelta della cartella su Android (Storage Access Framework) arriva con la fase 7.
        setContent { App(dataFolder = filesDir.path, pickGameFolder = {}) }
    }
}
