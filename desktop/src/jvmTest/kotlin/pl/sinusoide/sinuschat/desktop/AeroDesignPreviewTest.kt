package pl.sinusoide.sinuschat.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.ui.aero.AeroCaption
import pl.sinusoide.sinuschat.desktop.ui.aero.AeroFrame
import pl.sinusoide.sinuschat.desktop.ui.aero.AeroWallpaperView
import pl.sinusoide.sinuschat.desktop.ui.aero.CaptionGlyph
import pl.sinusoide.sinuschat.desktop.ui.aero.captionButtonArt
import java.io.File
import kotlin.test.Test

class AeroDesignPreviewTest {

    private fun shot(name: String, w: Int, h: Int, density: Float = 1f, content: @androidx.compose.runtime.Composable () -> Unit) {
        val out = File("build/preview/aero7").apply { mkdirs() }
        val scene = ImageComposeScene(w, h, Density(density)) { content() }
        try {
            scene.render(0L)
            scene.render(16_000_000L).encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, "$name.png").writeBytes(it) }
        } finally {
            scene.close()
        }
    }

    @Test
    fun renderWallpaper() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        shot("wall-phone", 540, 1200) { AeroWallpaperView(Modifier.fillMaxSize()) }
        shot("wall-desktop", 1280, 800) { AeroWallpaperView(Modifier.fillMaxSize()) }
    }

    @Test
    fun renderFrame() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        for ((name, active, maximized) in listOf(Triple("frame-active", true, false), Triple("frame-inactive", false, false), Triple("frame-max", true, true))) {
            shot(name, 1000, 360, 2f) {
                Box(Modifier.fillMaxSize().background(Color(0xFF2A6FC0))) {
                    AeroFrame(active, maximized, caption = {
                        AeroCaption("SinusChat", ColorPainter(Color(0xFF3FA9F5)), active, maximized, {}, {}, {})
                    }) {
                        AeroWallpaperView(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    @Test
    fun renderButtons() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        shot("buttons", 520, 300, 4f) {
            Column(Modifier.fillMaxSize().background(Color(0xFF6F9FD8)).padding(6.dp)) {
                for ((label, state) in listOf("normal" to Triple(true, false, false), "hover" to Triple(true, true, false),
                        "pressed" to Triple(true, true, true), "inactive" to Triple(false, false, false))) {
                    Row {
                        for ((g, w) in listOf(CaptionGlyph.MINIMIZE to 26, CaptionGlyph.MAXIMIZE to 27, CaptionGlyph.CLOSE to 45)) {
                            Canvas(Modifier.size(w.dp, 20.dp)) {
                                captionButtonArt(g, g == CaptionGlyph.MINIMIZE, g == CaptionGlyph.CLOSE, state.first, state.second, state.third)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Canvas(Modifier.size(27.dp, 20.dp)) {
                            captionButtonArt(CaptionGlyph.RESTORE, false, false, state.first, state.second, state.third)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
