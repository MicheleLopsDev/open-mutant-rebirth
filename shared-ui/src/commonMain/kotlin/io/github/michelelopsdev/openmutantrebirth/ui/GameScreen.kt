package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// Mostra il gioco con una barra in alto: suono, volume, pausa e scheda video, salvati in settingsPath. I file che il
// gioco scrive vanno a onFileSaved. Con touchControls (Android, senza gamepad né tastiera) si possono usare i tasti a schermo. Con combineArrows (Android) due frecce tenute insieme sul gamepad diventano la diagonale del gioco. Con inBackground (l'app non si vede, su Android) il gioco si ferma come in pausa.
@Composable
fun GameScreen(
    files: GameFiles,
    settingsPath: String? = null,
    onFileSaved: (name: String, content: ByteArray?) -> Unit = { _, _ -> },
    inBackground: Boolean = false,
    touchControls: Boolean = false,
    combineArrows: Boolean = false,
) {
    var settings by remember { mutableStateOf(settingsPath?.let { GameSettings.load(it) } ?: GameSettings()) }
    var paused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    fun change(newSettings: GameSettings) {
        settings = newSettings
        settingsPath?.let { newSettings.save(it) }
        focus.requestFocus() // i tasti tornano al gioco
    }
    // Su Android la barra sta sopra il gioco e si nasconde dopo qualche secondo senza tocchi; toccando in alto torna.
    var toolbarShown by remember { mutableStateOf(true) }
    var toolbarUses by remember { mutableStateOf(0) }
    fun use(action: () -> Unit) {
        action()
        toolbarUses++
    }
    LaunchedEffect(toolbarShown, toolbarUses) {
        if (touchControls && toolbarShown) {
            delay(TOOLBAR_SECONDS.seconds)
            toolbarShown = false
        }
    }
    val toolbar: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarButton(if (settings.muted) "Suono: no" else "Suono: sì") { use { change(settings.copy(muted = !settings.muted)) } }
            ToolbarButton("−") { use { change(settings.copy(volume = (settings.volume - 10).coerceAtLeast(0))) } }
            BasicText("Volume ${settings.volume}", style = TOOLBAR_TEXT)
            ToolbarButton("+") { use { change(settings.copy(volume = (settings.volume + 10).coerceAtMost(100))) } }
            ToolbarButton(if (paused) "Riprendi" else "Pausa") {
                use {
                    paused = !paused
                    focus.requestFocus()
                }
            }
            for ((display, name) in GameSettings.DISPLAY_NAMES) {
                ToolbarButton(name, selected = settings.display == display) { use { change(settings.copy(display = display)) } }
            }
            if (touchControls) {
                ToolbarButton(if (settings.touchControls) "Tasti a schermo: sì" else "Tasti a schermo: no") {
                    use { change(settings.copy(touchControls = !settings.touchControls)) }
                }
                ToolbarButton("−") { use { change(settings.copy(touchOpacity = (settings.touchOpacity - 10).coerceAtLeast(20))) } }
                BasicText("Tasti ${settings.touchOpacity}%", style = TOOLBAR_TEXT)
                ToolbarButton("+") { use { change(settings.copy(touchOpacity = (settings.touchOpacity + 10).coerceAtMost(100))) } }
            }
        }
    }
    // Cambiare scheda video riavvia il gioco, come sul PC vero.
    val player: @Composable () -> Unit = {
        key(settings.display) {
            GamePlayer(
                files, settings, paused || inBackground, focus, touchControls && settings.touchControls, combineArrows,
                onFileSaved,
                onTouchMoved = { positions -> change(settings.copy(touchPositions = positions)) },
            )
        }
    }
    if (!touchControls) {
        Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            toolbar(Modifier)
            player()
        }
        return
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        player()
        if (toolbarShown) {
            toolbar(Modifier.align(Alignment.TopCenter).background(Color(0xAA000000)))
        } else {
            BasicText(
                "▾",
                style = TOOLBAR_TEXT.copy(color = Color(0x66FFFFFF), textAlign = TextAlign.Center),
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(32.dp)
                    .clickable { toolbarShown = true },
            )
        }
    }
}

// Dopo quanti secondi senza tocchi la barra si nasconde, su Android.
private const val TOOLBAR_SECONDS = 4

// Avvia il gioco, ne mostra lo schermo frame dopo frame, suona lo speaker e passa i tasti. Quando il motore arriva a
// qualcosa che non sa ancora fare si ferma sull'ultima immagine e lo scrive sotto.
@Composable
private fun GamePlayer(
    files: GameFiles,
    settings: GameSettings,
    paused: Boolean,
    focus: FocusRequester,
    touchControls: Boolean,
    combineArrows: Boolean,
    onFileSaved: (name: String, content: ByteArray?) -> Unit,
    onTouchMoved: (Map<String, TouchPosition>) -> Unit,
) {
    val sound = remember { SpeakerSound(SOUND_RATE) }
    val keys = remember { Channel<KeyEvent>(Channel.UNLIMITED) }
    val game = remember {
        Game.start(files, settings.display).also { game ->
            game.observer = sound
            game.vm.saveFiles.onChange = { name, content ->
                // Anche nei file di partenza, così un riavvio con un'altra scheda video ritrova il salvataggio.
                if (content == null) files.remove(name) else files.write(name, content)
                onFileSaved(name, content)
            }
            // I tasti arrivano anche durante una passata: uno script può aspettare in un ciclo un tasto (la pausa
            // con Esc), come sul PC vero.
            game.vm.beforeKeyRead = { deliverKeys(game, keys) }
        }
    }
    val arrows = remember { ArrowCombiner { scancode, down -> keys.trySend(KeyEvent(game.frame, scancode, down)) } }
    val player = remember { openSoundPlayer(SOUND_RATE) }
    DisposableEffect(player) { onDispose { player.close() } }
    var image by remember { mutableStateOf(imageOf(game.screen())) }
    var stopped by remember { mutableStateOf<String?>(null) }
    val currentSettings by rememberUpdatedState(settings)
    val currentPaused by rememberUpdatedState(paused)
    LaunchedEffect(game) {
        // Il tempo segue l'orologio: ogni frame finisce dopo i suoi tick da 20 ms, contati dall'inizio, così il
        // suono non resta indietro. Se il PC è rimasto indietro di molto si riparte da adesso.
        var nextFrame = TimeSource.Monotonic.markNow()
        while (stopped == null) {
            if (currentPaused) {
                while (keys.tryReceive().isSuccess) Unit // i tasti battuti in pausa non contano
                delay(50)
                nextFrame = TimeSource.Monotonic.markNow()
                continue
            }
            try {
                // Il frame gira fuori dal thread della finestra, che intanto continua a ricevere i tasti.
                val ticks = withContext(Dispatchers.Default) {
                    deliverKeys(game, keys)
                    game.step()
                }
                val samples = sound.take()
                val volume = if (currentSettings.muted) 0f else currentSettings.volume / 100f
                if (volume > 0f) player.play(FloatArray(samples.size) { samples[it] * volume })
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
    LaunchedEffect(focus) { focus.requestFocus() }
    Box(
        modifier = Modifier.fillMaxSize().focusRequester(focus).focusable().onKeyEvent { event ->
            val scancode = PcKeyboard.scancode(event.key) ?: return@onKeyEvent false
            val down = when (event.type) {
                KeyEventType.KeyDown -> true
                KeyEventType.KeyUp -> false
                else -> return@onKeyEvent false
            }
            if (combineArrows && arrows.key(scancode, down)) return@onKeyEvent true
            keys.trySend(KeyEvent(game.frame, scancode, down))
            true
        },
    ) {
        GameView(image, stopped ?: if (paused) "In pausa" else null, reservedSide = if (touchControls) TouchLayout.MIN_SIDE else 0.dp)
        if (touchControls) {
            TouchControls(
                saved = settings.touchPositions,
                opacity = settings.touchOpacity / 100f,
                onKey = { scancode, down -> keys.trySend(KeyEvent(game.frame, scancode, down)) },
                onMoved = onTouchMoved,
            )
        }
    }
}

private val TOOLBAR_TEXT = TextStyle(color = Color(0xFFE0E0E0), fontSize = 13.sp)

@Composable
private fun ToolbarButton(text: String, selected: Boolean = false, onClick: () -> Unit) {
    BasicText(
        text = text,
        style = TOOLBAR_TEXT.copy(color = if (selected) Color.Black else TOOLBAR_TEXT.color),
        modifier = Modifier
            .background(if (selected) Color(0xFFE0E0E0) else Color(0xFF333333))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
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
fun GameView(image: ImageBitmap, message: String?, reservedSide: Dp = 0.dp) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        PixelPerfect(image, reservedSide)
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
fun PixelPerfect(image: ImageBitmap, reservedSide: Dp = 0.dp) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val scale = ScreenLayout.gameScale(size.width.toInt(), size.height.toInt(), reservedSide.roundToPx())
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

// La scala intera del gioco (320 x 200) su uno schermo di width x height pixel, lasciando ai lati almeno side pixel
// per i tasti a schermo: se non ci stanno si scende di un passo. Mai sotto 1.
object ScreenLayout {
    fun gameScale(width: Int, height: Int, side: Int): Int =
        maxOf(1, minOf((width - 2 * side) / Screen.WIDTH, height / Screen.HEIGHT))

    // La larghezza di ognuna delle due bande nere ai lati del gioco.
    fun band(width: Int, height: Int, side: Int): Int = maxOf(0, (width - gameScale(width, height, side) * Screen.WIDTH) / 2)
}
