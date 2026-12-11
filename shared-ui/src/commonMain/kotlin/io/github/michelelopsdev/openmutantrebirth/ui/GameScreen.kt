package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.Machine
import io.github.michelelopsdev.openmutantrebirth.engine.Screen
import io.github.michelelopsdev.openmutantrebirth.engine.SpeakerSound
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// Avvia il gioco (VGA), ne mostra lo schermo frame dopo frame e suona lo speaker. Quando il motore arriva a qualcosa
// che non sa ancora fare si ferma sull'ultima immagine e lo scrive sotto.
@Composable
fun GameScreen(files: GameFiles) {
    val sound = remember { SpeakerSound(SOUND_RATE) }
    val game = remember { Game.start(files, Machine.DISPLAY_VGA).also { it.observer = sound } }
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
                val ticks = game.step()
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
    GameView(image, stopped)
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
