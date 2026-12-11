package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

// I comandi a tocco mandano gli stessi scancode della tastiera del PC (PcKeyboard).
object TouchKeys {
    const val ESCAPE = 0x01
    const val ONE = 0x02
    const val TWO = 0x03
    const val THREE = 0x04
    const val ENTER = 0x1C
    const val CTRL = 0x1D
    const val SHIFT = 0x2A
    const val ALT = 0x38
    const val SPACE = 0x39
    const val F1 = 0x3B
    const val F2 = 0x3C
    const val F3 = 0x3D
    const val UP_LEFT = 0x47 // Home, il 7 del tastierino
    const val UP = 0x48
    const val UP_RIGHT = 0x49 // PgSu, il 9
    const val LEFT = 0x4B
    const val RIGHT = 0x4D
    const val DOWN_LEFT = 0x4F // Fine, l'1
    const val DOWN = 0x50
    const val DOWN_RIGHT = 0x51 // PgGiù, il 3

    // Oltre un terzo del raggio dal centro la croce preme la freccia.
    private const val DEAD_ZONE = 0.35f

    // Il tasto premuto con il dito in (dx, dy) dal centro della croce, di raggio radius (y cresce verso il basso).
    fun dpad(dx: Float, dy: Float, radius: Float): Set<Int> {
        val arrows = buildSet {
            if (dx < -DEAD_ZONE * radius) add(LEFT)
            if (dx > DEAD_ZONE * radius) add(RIGHT)
            if (dy < -DEAD_ZONE * radius) add(UP)
            if (dy > DEAD_ZONE * radius) add(DOWN)
        }
        return setOfNotNull(direction(arrows))
    }

    // Il gioco ha un tasto a sé per ogni diagonale (Home, PgSu, Fine, PgGiù, come 7, 9, 1, 3 del tastierino):
    // due frecce insieme fanno solo la prima mossa. Così le frecce tenute insieme diventano un tasto solo.
    fun direction(arrows: Set<Int>): Int? {
        val up = UP in arrows && DOWN !in arrows
        val down = DOWN in arrows && UP !in arrows
        val left = LEFT in arrows && RIGHT !in arrows
        val right = RIGHT in arrows && LEFT !in arrows
        return when {
            up && left -> UP_LEFT
            up && right -> UP_RIGHT
            down && left -> DOWN_LEFT
            down && right -> DOWN_RIGHT
            up -> UP
            down -> DOWN
            left -> LEFT
            right -> RIGHT
            else -> null
        }
    }

    val ARROWS = setOf(UP, DOWN, LEFT, RIGHT)
}

// Le frecce del gamepad (o della tastiera, su Android) tenute insieme diventano la diagonale del gioco: tiene le
// frecce giù e manda a send il rilascio del tasto di prima e la pressione di quello nuovo.
class ArrowCombiner(private val send: (scancode: Int, down: Boolean) -> Unit) {
    private val held = mutableSetOf<Int>()
    private var sent: Int? = null

    // Falso se il tasto non è una freccia: allora va mandato così com'è.
    fun key(scancode: Int, down: Boolean): Boolean {
        if (scancode !in TouchKeys.ARROWS) return false
        if (down) held += scancode else held -= scancode
        val now = TouchKeys.direction(held)
        if (now != sent) {
            sent?.let { send(it, false) }
            now?.let { send(it, true) }
            sent = now
        }
        return true
    }
}

// Il centro di un comando, come frazione della larghezza e dell'altezza dello schermo: vale su ogni telefono.
data class TouchPosition(val x: Float, val y: Float) {
    fun moved(dx: Float, dy: Float) = TouchPosition((x + dx).coerceIn(0f, 1f), (y + dy).coerceIn(0f, 1f))

    companion object {
        fun parse(text: String): TouchPosition? {
            val parts = text.split(",")
            val x = parts.getOrNull(0)?.toFloatOrNull() ?: return null
            val y = parts.getOrNull(1)?.toFloatOrNull() ?: return null
            return TouchPosition(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        }
    }
}

// Dove stanno i comandi se il giocatore non li ha spostati: la croce e i due tasti grandi nelle bande nere ai lati
// del gioco, i tasti del menu "Tasti" in fila al centro in alto.
object TouchLayout {
    // La banda nera accanto al gioco deve tenere almeno una croce di tre tasti da 48 dp, con un po' di margine.
    val MIN_SIDE = 160.dp
    val MAX_DPAD = 180.dp

    const val DPAD = "croce"
    const val SPACE = "spazio"
    const val SHIFT = "shift"
    const val MENU = "menu"

    // I tasti del menu, ognuno con il suo nome per le posizioni salvate. F1-F3 cambiano forma.
    val MENU_KEYS = listOf(
        MenuKey("f1", "F1", TouchKeys.F1),
        MenuKey("f2", "F2", TouchKeys.F2),
        MenuKey("f3", "F3", TouchKeys.F3),
        MenuKey("tasto1", "1", TouchKeys.ONE),
        MenuKey("tasto2", "2", TouchKeys.TWO),
        MenuKey("tasto3", "3", TouchKeys.THREE),
        MenuKey("invio", "Invio", TouchKeys.ENTER),
        MenuKey("esc", "Esc", TouchKeys.ESCAPE),
        MenuKey("ctrl", "Ctrl", TouchKeys.CTRL),
        MenuKey("alt", "Alt", TouchKeys.ALT),
    )

    // Le posizioni per uno schermo di width x height pixel con bande nere larghe band pixel ai lati del gioco:
    // la croce al centro della banda sinistra, Spazio, Shift e "Tasti" al centro di quella destra.
    fun defaults(width: Int, height: Int, band: Int): Map<String, TouchPosition> = buildMap {
        val left = band / 2f / width
        val right = 1f - left
        put(DPAD, TouchPosition(left, 0.62f))
        put(SPACE, TouchPosition(right, 0.74f))
        put(SHIFT, TouchPosition(right, 0.47f))
        put(MENU, TouchPosition(right, 0.2f))
        MENU_KEYS.forEachIndexed { index, key -> put(key.id, TouchPosition(0.5f + (index - 4.5f) * 0.07f, 0.2f)) }
    }

    fun position(control: String, saved: Map<String, TouchPosition>, defaults: Map<String, TouchPosition>): TouchPosition =
        saved[control] ?: defaults.getValue(control)
}

data class MenuKey(val id: String, val label: String, val scancode: Int)

private val BUTTON_COLOR = Color(0x66FFFFFF)
private val MOVING_BORDER = Color(0xFFFFD54F)
private val LABEL_STYLE = TextStyle(color = Color.White, fontSize = 14.sp)

// Dopo quanti secondi senza tocchi il menu "Tasti" si chiude.
private const val MENU_SECONDS = 6

// La croce, Spazio e Shift, e un pulsante "Tasti" che mostra i tasti rari e i comandi per spostarli. Tutti hanno la
// trasparenza scelta (opacity, da 0.2 a 1). Con "Sposta" ogni tasto si trascina dove si vuole, anche quelli del menu;
// "Blocca" salva le posizioni con onMoved, "Ripristina" torna a quelle predefinite. Ogni dito si segue da solo,
// quindi si cammina e intanto si spara o si salta.
@Composable
fun TouchControls(
    saved: Map<String, TouchPosition>,
    opacity: Float,
    onKey: (scancode: Int, down: Boolean) -> Unit,
    onMoved: (Map<String, TouchPosition>) -> Unit,
) {
    var moving by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var menuUses by remember { mutableStateOf(0) }
    LaunchedEffect(menuOpen, moving, menuUses) {
        if (menuOpen && !moving) {
            delay(MENU_SECONDS.seconds)
            menuOpen = false
        }
    }
    val keyPress: ((Int, Boolean) -> Unit)? = if (moving) null else onKey
    val menuKeyPress: ((Int, Boolean) -> Unit)? = if (moving) {
        null
    } else {
        { scancode, down ->
            menuUses++
            onKey(scancode, down)
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val width = with(density) { maxWidth.toPx() }
        val height = with(density) { maxHeight.toPx() }
        val side = with(density) { TouchLayout.MIN_SIDE.roundToPx() }
        val band = ScreenLayout.band(width.toInt(), height.toInt(), side)
        val defaults = TouchLayout.defaults(width.toInt(), height.toInt(), band)
        var positions by remember(saved, defaults) { mutableStateOf(defaults.keys.associateWith { TouchLayout.position(it, saved, defaults) }) }
        // La croce sta nella banda, con un margine, senza scendere sotto tre tasti da 48 dp.
        val dpadSize = with(density) { (band * 0.92f).toDp() }.coerceIn(144.dp, TouchLayout.MAX_DPAD)
        // Il comando al suo posto; mentre si sposta, il dito lo trascina invece di premere il tasto.
        @Composable
        fun Placed(control: String, size: Dp, content: @Composable (Modifier) -> Unit) {
            val half = with(LocalDensity.current) { size.toPx() / 2 }
            val position = positions.getValue(control)
            var modifier = Modifier
                .offset { IntOffset((position.x * width - half).roundToInt(), (position.y * height - half).roundToInt()) }
                .size(size)
                .alpha(opacity)
            if (moving) {
                modifier = modifier.border(2.dp, MOVING_BORDER, CircleShape).pointerInput(control) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        positions = positions + (control to positions.getValue(control).moved(drag.x / width, drag.y / height))
                    }
                }
            }
            content(modifier)
        }
        Placed(TouchLayout.DPAD, dpadSize) { modifier -> DirectionPad(keyPress, modifier) }
        Placed(TouchLayout.SPACE, 76.dp) { modifier -> TouchButton("Spazio", TouchKeys.SPACE, keyPress, modifier) }
        Placed(TouchLayout.SHIFT, 64.dp) { modifier -> TouchButton("Shift", TouchKeys.SHIFT, keyPress, modifier) }
        Placed(TouchLayout.MENU, 52.dp) { modifier ->
            Box(
                modifier = modifier.background(BUTTON_COLOR, CircleShape).clickable(enabled = !moving) { menuOpen = !menuOpen },
                contentAlignment = Alignment.Center,
            ) { BasicText("Tasti", style = LABEL_STYLE.copy(fontSize = 12.sp)) }
        }
        if (menuOpen || moving) {
            for (key in TouchLayout.MENU_KEYS) {
                Placed(key.id, 48.dp) { modifier -> TouchButton(key.label, key.scancode, menuKeyPress, modifier) }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)
                    .background(Color(0xCC202020), RoundedCornerShape(12.dp)).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (moving) {
                    BasicText("Trascina i tasti", style = LABEL_STYLE)
                    MenuButton("Ripristina") { positions = defaults }
                    MenuButton("Blocca") {
                        moving = false
                        menuOpen = false
                        onMoved(positions)
                    }
                } else {
                    MenuButton("Sposta") { moving = true }
                    MenuButton("Chiudi") { menuOpen = false }
                }
            }
        }
    }
}

@Composable
private fun MenuButton(label: String, onClick: () -> Unit) {
    BasicText(
        label,
        style = LABEL_STYLE,
        modifier = Modifier.background(Color(0xFF444444), RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

// Un tasto: premuto finché il dito resta giù. Senza onKey (mentre si spostano i comandi) non manda nulla.
@Composable
private fun TouchButton(label: String, scancode: Int, onKey: ((Int, Boolean) -> Unit)?, modifier: Modifier) {
    var pressing = Modifier as Modifier
    if (onKey != null) {
        pressing = Modifier.pointerInput(scancode) {
            awaitEachGesture {
                awaitFirstDown()
                onKey(scancode, true)
                waitForUpOrCancellation()
                onKey(scancode, false)
            }
        }
    }
    Box(modifier = modifier.background(BUTTON_COLOR, CircleShape).then(pressing), contentAlignment = Alignment.Center) {
        BasicText(label, style = LABEL_STYLE)
    }
}

// La croce: quattro frecce grandi a croce, su e giù sull'asse verticale, sinistra e destra su quello orizzontale.
// Si tocca tutto il quadrato, così il dito che scivola passa da una freccia all'altra; in diagonale manda il tasto
// della diagonale.
@Composable
private fun DirectionPad(onKey: ((Int, Boolean) -> Unit)?, modifier: Modifier) {
    var pressing = Modifier as Modifier
    if (onKey != null) {
        pressing = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val first = awaitFirstDown()
                var pressed = emptySet<Int>()
                fun follow(position: Offset) {
                    val radius = size.width / 2f
                    val now = TouchKeys.dpad(position.x - radius, position.y - size.height / 2f, radius)
                    (pressed - now).forEach { onKey(it, false) }
                    (now - pressed).forEach { onKey(it, true) }
                    pressed = now
                }
                follow(first.position)
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!change.pressed) break
                    follow(change.position)
                    change.consume()
                }
                pressed.forEach { onKey(it, false) }
            }
        }
    }
    Box(modifier = modifier.then(pressing)) {
        for ((alignment, degrees) in DPAD_CELLS) Arrow(degrees, Modifier.align(alignment))
    }
}

// Le otto caselle della croce, con l'angolo della freccia (0 = verso destra, in senso orario); il centro resta vuoto.
private val DPAD_CELLS = listOf(
    Alignment.TopStart to 225f, Alignment.TopCenter to 270f, Alignment.TopEnd to 315f,
    Alignment.CenterStart to 180f, Alignment.CenterEnd to 0f,
    Alignment.BottomStart to 135f, Alignment.BottomCenter to 90f, Alignment.BottomEnd to 45f,
)

// Una casella della croce, un terzo del lato, con un triangolo disegnato che punta nella direzione data.
@Composable
private fun Arrow(degrees: Float, modifier: Modifier) {
    Canvas(modifier = modifier.fillMaxSize(1f / 3f).padding(2.dp).background(BUTTON_COLOR, RoundedCornerShape(10.dp))) {
        // La punta nella direzione (dx, dy), la base dietro, perpendicolare.
        val radians = degrees / 180f * PI.toFloat()
        val dx = cos(radians)
        val dy = sin(radians)
        val tip = size.minDimension * 0.32f
        val triangle = Path().apply {
            moveTo(center.x + dx * tip, center.y + dy * tip)
            lineTo(center.x - dx * tip * 0.7f - dy * tip * 0.5f, center.y - dy * tip * 0.7f + dx * tip * 0.5f)
            lineTo(center.x - dx * tip * 0.7f + dy * tip * 0.5f, center.y - dy * tip * 0.7f - dx * tip * 0.5f)
            close()
        }
        drawPath(triangle, Color.White)
    }
}
