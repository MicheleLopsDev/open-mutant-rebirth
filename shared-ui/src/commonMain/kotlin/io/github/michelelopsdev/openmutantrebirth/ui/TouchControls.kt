package io.github.michelelopsdev.openmutantrebirth.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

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
    const val UP = 0x48
    const val LEFT = 0x4B
    const val RIGHT = 0x4D
    const val DOWN = 0x50

    // Oltre un terzo del raggio dal centro la croce preme la freccia; in diagonale ne preme due.
    private const val DEAD_ZONE = 0.35f

    // Le frecce premute con il dito in (dx, dy) dal centro della croce, di raggio radius (y cresce verso il basso).
    fun dpad(dx: Float, dy: Float, radius: Float): Set<Int> = buildSet {
        if (dx < -DEAD_ZONE * radius) add(LEFT)
        if (dx > DEAD_ZONE * radius) add(RIGHT)
        if (dy < -DEAD_ZONE * radius) add(UP)
        if (dy > DEAD_ZONE * radius) add(DOWN)
    }

    // I tasti rari, nel menu a comparsa.
    val MENU_KEYS = listOf("1" to ONE, "2" to TWO, "3" to THREE, "Invio" to ENTER, "Esc" to ESCAPE, "Ctrl" to CTRL, "Alt" to ALT)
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

// Dove stanno i comandi se il giocatore non li ha spostati: nelle bande nere ai lati del gioco, in orizzontale.
object TouchLayout {
    const val DPAD = "croce"
    const val SPACE = "spazio"
    const val SHIFT = "shift"
    const val MENU = "menu"

    val DEFAULTS = mapOf(
        DPAD to TouchPosition(0.09f, 0.62f),
        SPACE to TouchPosition(0.93f, 0.72f),
        SHIFT to TouchPosition(0.93f, 0.44f),
        MENU to TouchPosition(0.93f, 0.16f),
    )

    fun position(control: String, saved: Map<String, TouchPosition>): TouchPosition =
        saved[control] ?: DEFAULTS.getValue(control)
}

private val BUTTON_COLOR = Color(0x44FFFFFF)
private val MOVING_BORDER = Color(0xFFFFD54F)
private val LABEL_STYLE = TextStyle(color = Color(0xBBFFFFFF), fontSize = 14.sp)

// La croce, Spazio e Shift, e un pulsante "Tasti" che apre i tasti rari e i comandi per spostarli.
// Con "Sposta" si trascinano dove si vuole; "Blocca" salva le posizioni con onMoved, "Ripristina" torna a quelle
// predefinite. Ogni dito si segue da solo, quindi si cammina e intanto si spara o si salta.
@Composable
fun TouchControls(
    saved: Map<String, TouchPosition>,
    onKey: (scancode: Int, down: Boolean) -> Unit,
    onMoved: (Map<String, TouchPosition>) -> Unit,
) {
    var positions by remember(saved) { mutableStateOf(TouchLayout.DEFAULTS.keys.associateWith { TouchLayout.position(it, saved) }) }
    var moving by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val width = with(LocalDensity.current) { maxWidth.toPx() }
        val height = with(LocalDensity.current) { maxHeight.toPx() }
        // Il comando al suo posto; mentre si sposta, il dito lo trascina invece di premere il tasto.
        @Composable
        fun Placed(control: String, size: Dp, content: @Composable (Modifier) -> Unit) {
            val half = with(LocalDensity.current) { size.toPx() / 2 }
            val position = positions.getValue(control)
            var modifier = Modifier
                .offset { IntOffset((position.x * width - half).roundToInt(), (position.y * height - half).roundToInt()) }
                .size(size)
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
        Placed(TouchLayout.DPAD, 150.dp) { modifier -> DirectionPad(if (moving) null else onKey, modifier) }
        Placed(TouchLayout.SPACE, 76.dp) { modifier -> TouchButton("Spazio", TouchKeys.SPACE, if (moving) null else onKey, modifier) }
        Placed(TouchLayout.SHIFT, 64.dp) { modifier -> TouchButton("Shift", TouchKeys.SHIFT, if (moving) null else onKey, modifier) }
        Placed(TouchLayout.MENU, 52.dp) { modifier ->
            Box(
                modifier = modifier.background(BUTTON_COLOR, CircleShape).clickable(enabled = !moving) { menuOpen = !menuOpen },
                contentAlignment = Alignment.Center,
            ) { BasicText("Tasti", style = LABEL_STYLE.copy(fontSize = 12.sp)) }
        }
        if (menuOpen || moving) {
            Row(
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
                    .background(Color(0xCC202020), RoundedCornerShape(12.dp)).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (moving) {
                    BasicText("Trascina i tasti", style = LABEL_STYLE)
                    MenuButton("Ripristina") { positions = TouchLayout.DEFAULTS }
                    MenuButton("Blocca") {
                        moving = false
                        menuOpen = false
                        onMoved(positions)
                    }
                } else {
                    for ((label, scancode) in TouchKeys.MENU_KEYS) {
                        TouchButton(label, scancode, onKey, Modifier.size(48.dp))
                    }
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
        style = LABEL_STYLE.copy(color = Color.White),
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

// La croce: le frecce seguono il dito mentre scivola, finché non si alza.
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
    Box(
        modifier = modifier.background(BUTTON_COLOR, RoundedCornerShape(24.dp)).then(pressing),
        contentAlignment = Alignment.Center,
    ) {
        BasicText("▲\n◀   ▶\n▼", style = LABEL_STYLE.copy(fontSize = 22.sp, lineHeight = 30.sp))
    }
}
