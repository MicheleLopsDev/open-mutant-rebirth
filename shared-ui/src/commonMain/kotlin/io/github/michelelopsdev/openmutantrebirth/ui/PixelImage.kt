package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap

// Un'immagine fatta di colori 0xAARRGGBB, riga per riga. Ogni piattaforma ha il suo tipo di bitmap.
expect fun imageBitmapOf(argb: IntArray, width: Int, height: Int): ImageBitmap
