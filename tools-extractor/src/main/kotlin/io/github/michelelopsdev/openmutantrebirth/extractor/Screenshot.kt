package io.github.michelelopsdev.openmutantrebirth.extractor

import io.github.michelelopsdev.openmutantrebirth.engine.EgaVideo
import io.github.michelelopsdev.openmutantrebirth.engine.Game
import io.github.michelelopsdev.openmutantrebirth.engine.KeyEvent
import io.github.michelelopsdev.openmutantrebirth.engine.GameFiles
import io.github.michelelopsdev.openmutantrebirth.engine.Memory
import io.github.michelelopsdev.openmutantrebirth.engine.Screen
import io.github.michelelopsdev.openmutantrebirth.engine.ScriptVm
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

// Le immagini dello schermo salvate come PNG, ingrandite di SCALE volte a pixel nitidi.
object Screenshot {
    const val SCALE = 3

    // Lo schermo dopo i primi frames frame dal nostro avvio.
    fun afterFrames(files: GameFiles, display: Int, frames: Int, keys: List<KeyEvent> = emptyList()): Screen {
        val game = Game.start(files, display)
        repeat(frames) {
            game.pressKeys(keys)
            game.step()
        }
        return game.screen()
    }

    // Lo schermo del riferimento dopo la fine del frame indicato: memoria, palette inviata e memoria video
    // registrate da dump-reference.mjs.
    fun fromReference(folder: File, files: GameFiles, display: Int, frame: Int): Screen {
        val name = "end-$display-$frame"
        val vm = ScriptVm(Memory(readImage(File(folder, "$name-after.bin.gz"))), files)
        VmState.read(File(folder, "$name.json")).restore(vm)
        val video = File(folder, "$name-video-after.bin.gz")
        if (video.isFile) vm.video = EgaVideo().also { readImage(video).copyInto(it.pixels) }
        return Game(vm).screen()
    }

    fun save(screen: Screen, file: File) {
        val argb = screen.argb()
        val image = BufferedImage(Screen.WIDTH * SCALE, Screen.HEIGHT * SCALE, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until image.height) {
            for (x in 0 until image.width) image.setRGB(x, y, argb[(y / SCALE) * Screen.WIDTH + x / SCALE])
        }
        file.absoluteFile.parentFile?.mkdirs()
        ImageIO.write(image, "png", file)
    }
}
