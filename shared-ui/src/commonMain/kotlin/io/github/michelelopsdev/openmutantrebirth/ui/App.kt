package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import io.github.michelelopsdev.openmutantrebirth.engine.EngineInfo

@Composable
fun App() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = "${EngineInfo.NAME}\n${EngineInfo.PHASE}",
            style = TextStyle(color = Color.White),
        )
    }
}
