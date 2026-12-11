package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
}

private val BUTTON_COLOR = Color(0x55FFFFFF)
private val LABEL_STYLE = TextStyle(color = Color(0xCCFFFFFF), fontSize = 14.sp)

// La croce in basso a sinistra, i pulsanti grandi in basso a destra e i tasti di servizio in alto a destra, sopra il
// gioco e semitrasparenti. Ogni dito si segue da solo, quindi si può camminare e intanto sparare o saltare.
@Composable
fun TouchControls(onKey: (scancode: Int, down: Boolean) -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        DirectionPad(onKey, Modifier.align(Alignment.BottomStart))
        Column(
            modifier = Modifier.align(Alignment.BottomEnd),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TouchButton("Alt", TouchKeys.ALT, onKey)
                TouchButton("Ctrl", TouchKeys.CTRL, onKey)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TouchButton("Shift", TouchKeys.SHIFT, onKey)
                TouchButton("Spazio", TouchKeys.SPACE, onKey)
            }
        }
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for ((label, scancode) in listOf("1" to TouchKeys.ONE, "2" to TouchKeys.TWO, "3" to TouchKeys.THREE)) {
                TouchButton(label, scancode, onKey, size = 44.dp)
            }
            TouchButton("Invio", TouchKeys.ENTER, onKey, size = 56.dp)
            TouchButton("Esc", TouchKeys.ESCAPE, onKey, size = 44.dp)
        }
    }
}

// Un tasto: premuto finché il dito resta giù.
@Composable
private fun TouchButton(label: String, scancode: Int, onKey: (Int, Boolean) -> Unit, size: Dp = 72.dp) {
    Box(
        modifier = Modifier.size(size).background(BUTTON_COLOR, CircleShape).pointerInput(scancode) {
            awaitEachGesture {
                awaitFirstDown()
                onKey(scancode, true)
                waitForUpOrCancellation()
                onKey(scancode, false)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = LABEL_STYLE)
    }
}

// La croce: le frecce seguono il dito mentre scivola, finché non si alza.
@Composable
private fun DirectionPad(onKey: (Int, Boolean) -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier.size(160.dp).background(BUTTON_COLOR, RoundedCornerShape(24.dp)).pointerInput(Unit) {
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
        },
        contentAlignment = Alignment.Center,
    ) {
        BasicText("▲\n◀   ▶\n▼", style = LABEL_STYLE.copy(fontSize = 22.sp, lineHeight = 30.sp))
    }
}
