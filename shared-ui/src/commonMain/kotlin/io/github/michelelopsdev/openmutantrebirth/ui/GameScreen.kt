package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.KeyEvent
import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import io.github.michelelopsdev.openmutantrebirth.engine.Screen
import io.github.michelelopsdev.openmutantrebirth.engine.SpeakerSound
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Avvia il gioco (VGA), ne mostra lo schermo frame dopo frame, suona lo speaker e passa i tasti; i file che il gioco
// scrive vanno a onFileSaved. Quando il motore arriva a qualcosa che non sa ancora fare si ferma sull'ultima immagine e
// lo scrive sotto.
@Composable
fun GameScreen(files: GameFiles, onFileSaved: (name: String, content: ByteArray?) -> Unit = { _, _ -> }) {
    val sound = remember { SpeakerSound(SOUND_RATE) }
    val keys = remember { Channel<KeyEvent>(Channel.UNLIMITED) }
    val game = remember {
        Game.start(files, Machine.DISPLAY_VGA).also { game ->
            game.observer = sound
            game.vm.saveFiles.onChange = onFileSaved
            // I tasti arrivano anche durante una passata: uno script può aspettare in un ciclo che un tasto si
            // rilasci (Esc), come sul PC vero.
            game.vm.beforeKeyRead = { deliverKeys(game, keys) }
        }
    }
    val player = remember { openSoundPlayer(SOUND_RATE) }
    DisposableEffect(player) { onDispose { player.close() } }
    var image by remember { mutableStateOf(imageOf(game.screen())) }
    var stopped by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(game) {
        // Il tempo segue l'orologio: ogni frame finisce dopo i suoi tick da 20 ms, contati dall'inizio, così il
        // suono non resta indietro. Se il PC è rimasto indietro di molto si riparte da adesso.
        var nextFrame = TimeSource.Monotonic.markNow()
        while (stopped == null) {
            try {
                // Il frame gira fuori dal thread della finestra, che intanto continua a ricevere i tasti.
                val ticks = withContext(Dispatchers.Default) {
                    deliverKeys(game, keys)
                    game.step()
                }
                player.play(sound.take())
                image = imageOf(game.screen())
                nextFrame += (ticks * Game.TICK_SECONDS).seconds
                if (nextFrame.elapsedNow() > 0.25.seconds) nextFrame = TimeSource.Monotonic.markNow()
                delay(-nextFrame.elapsedNow())
            } catch (closed: CancellationException) {
                throw closed // la schermata si è chiusa: non è un errore del motore
            } catch (problem: RuntimeException) {
                stopped = "Fermo al frame ${game.frame}: ${problem.message}"
            }
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    Box(
        modifier = Modifier.fillMaxSize().focusRequester(focus).focusable().onKeyEvent { event ->
            val scancode = PcKeyboard.scancode(event.key) ?: return@onKeyEvent false
            when (event.type) {
                KeyEventType.KeyDown -> keys.trySend(KeyEvent(game.frame, scancode, down = true))
                KeyEventType.KeyUp -> keys.trySend(KeyEvent(game.frame, scancode, down = false))
                else -> return@onKeyEvent false
            }
            true
        },
    ) {
        GameView(image, stopped)
    }
}

// I tasti premuti o rilasciati nella finestra dall'ultima consegna.
private fun deliverKeys(game: Game, keys: Channel<KeyEvent>) {
    while (true) {
        val event = keys.tryReceive().getOrNull() ?: return
        game.key(event.scancode, event.down)
    }
}

private const val SOUND_RATE = 44100

// L'immagine del gioco e, se c'è, un messaggio in basso.
@Composable
fun GameView(image: ImageBitmap, message: String?) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        PixelPerfect(image)
        if (message != null) {
            BasicText(
                text = message,
                style = TextStyle(color = Color(0xFFFF8A80)),
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
            )
        }
    }
}

fun imageOf(screen: Screen): ImageBitmap = imageBitmapOf(screen.argb(), Screen.WIDTH, Screen.HEIGHT)

// L'immagine ingrandita della scala intera più grande che ci sta, al centro, senza filtri: pixel nitidi.
@Composable
fun PixelPerfect(image: ImageBitmap) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scale = maxOf(1, minOf(size.width.toInt() / image.width, size.height.toInt() / image.height))
        val width = image.width * scale
        val height = image.height * scale
        drawImage(
            image = image,
            dstOffset = IntOffset((size.width.toInt() - width) / 2, (size.height.toInt() - height) / 2),
            dstSize = IntSize(width, height),
            filterQuality = FilterQuality.None,
        )
    }
}
