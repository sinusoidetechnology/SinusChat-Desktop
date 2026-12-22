package pl.sinusoide.sinuschat.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.installer.BinDraw
import java.io.File
import kotlin.test.Test

class BinFlipPreviewTest {

    @Test
    fun crossDrawsOnEntry() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val out = File("build/preview/installer").apply { mkdirs() }
        val scene = ImageComposeScene(240, 240, Density(1f)) {
            BinDraw(Color.White, Modifier.fillMaxSize().background(Color(0xFF04121A)))
        }
        try {
            var t = 0L
            for (at in listOf(300L, 700L, 1000L, 1600L)) {
                while (t < at) {
                    scene.render(t * 1_000_000L)
                    t += 16
                }
                scene.render(t * 1_000_000L).encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, "bin-$at.png").writeBytes(it) }
            }
        } finally {
            scene.close()
        }
    }
}
