package io.github.michelelopsdev.openmutantrebirth

import android.content.res.Configuration
import android.hardware.input.InputManager
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.ui.App

class MainActivity : ComponentActivity() {
    private var onFolderPicked: ((GameFiles) -> Unit)? = null

    // Vero quando l'app non si vede: il gioco si ferma e riprende al ritorno.
    private val inBackground = mutableStateOf(false)

    // Vero con un gamepad o una tastiera collegati: allora i tasti a schermo non servono e si nascondono.
    private val controllerConnected = mutableStateOf(false)
    private val devices = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = checkControllers()
        override fun onInputDeviceRemoved(deviceId: Int) = checkControllers()
        override fun onInputDeviceChanged(deviceId: Int) = checkControllers()
    }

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
        showFullScreen()
        getSystemService(InputManager::class.java).registerInputDeviceListener(devices, null)
        checkControllers()
        setContent {
            App(
                dataFolder = filesDir.path,
                pickGameFolder = { onPicked ->
                    onFolderPicked = onPicked
                    openFolder.launch(null)
                },
                inBackground = inBackground.value,
                touchControls = !controllerConnected.value,
                combineArrows = true,
            )
        }
    }

    override fun onDestroy() {
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(devices)
        super.onDestroy()
    }

    // Schermo intero: le barre di sistema si nascondono e tornano per un momento con uno swipe dal bordo. Il gioco
    // usa anche la zona accanto al notch; la barra e i tasti restano nella zona sicura (safeDrawingPadding).
    private fun showFullScreen() {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    // Tornando all'app (dopo Home o un altro schermo) le barre si nascondono di nuovo.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) showFullScreen()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        checkControllers()
    }

    // La tastiera si guarda nella configurazione: tra i dispositivi i telefoni hanno anche una "tastiera" interna
    // (sul razr "uinput-fpc"), che non è una tastiera vera.
    private fun checkControllers() {
        val keyboard = resources.configuration.keyboard == Configuration.KEYBOARD_QWERTY
        val gamepad = InputDevice.getDeviceIds().any { id ->
            val device = InputDevice.getDevice(id)
            device != null && !device.isVirtual && isGamepad(device) && isExternal(device)
        }
        controllerConnected.value = keyboard || gamepad
    }

    private fun isGamepad(device: InputDevice): Boolean =
        device.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            device.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    // isExternal c'è dalla API 29; prima un gamepad si considera sempre collegato da fuori.
    private fun isExternal(device: InputDevice): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || device.isExternal

    override fun onPause() {
        inBackground.value = true
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        inBackground.value = false
    }
}
