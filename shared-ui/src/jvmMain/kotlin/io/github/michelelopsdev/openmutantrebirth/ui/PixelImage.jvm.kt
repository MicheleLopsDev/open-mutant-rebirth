package io.github.michelelopsdev.openmutantrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage

actual fun imageBitmapOf(argb: IntArray, width: Int, height: Int): ImageBitmap {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    image.setRGB(0, 0, width, height, argb, 0, width)
    return image.toComposeImageBitmap()
}
