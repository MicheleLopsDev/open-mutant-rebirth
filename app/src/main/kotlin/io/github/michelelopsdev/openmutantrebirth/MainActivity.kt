package io.github.michelelopsdev.openmutantrebirth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.ui.App

class MainActivity : ComponentActivity() {
    private var onFolderPicked: ((GameFiles) -> Unit)? = null

    // Il selettore di sistema per le cartelle: memoria interna o SD, senza chiedere permessi.
    // I file si leggono fuori dal thread dell'interfaccia (circa 600 KB) e poi si installano.
    private val openFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            Thread {
                val files = readGameFolder(contentResolver, uri)
                runOnUiThread { onFolderPicked?.invoke(files) }
            }.start()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            App(
                dataFolder = filesDir.path,
                pickGameFolder = { onPicked ->
                    onFolderPicked = onPicked
                    openFolder.launch(null)
                },
            )
        }
    }
}
