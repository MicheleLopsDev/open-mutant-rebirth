package io.github.michelelopsdev.openmutantrebirth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.ui.App

class MainActivity : ComponentActivity() {
    private var onFolderPicked: ((GameFiles) -> Unit)? = null

    // Vero quando l'app non si vede: il gioco si ferma e riprende al ritorno.
    private val inBackground = mutableStateOf(false)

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
        // Lo schermo resta acceso: si gioca senza toccare lo schermo per molti secondi.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            App(
                dataFolder = filesDir.path,
                pickGameFolder = { onPicked ->
                    onFolderPicked = onPicked
                    openFolder.launch(null)
                },
                inBackground = inBackground.value,
                touchControls = true,
            )
        }
    }

    override fun onPause() {
        inBackground.value = true
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        inBackground.value = false
    }
}
