package pl.sinusoide.sinuschat.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import pl.sinusoide.sinuschat.desktop.ui.chat.ZoomState
import pl.sinusoide.sinuschat.desktop.ui.chat.ZoomableImage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZoomImageTest {

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun wheelZoomsAroundPointerAndBack() {
        val bmp = Bitmap().apply { allocN32Pixels(400, 300) }
        val canvas = Canvas(bmp)
        canvas.clear(0xFF2266CC.toInt())
        canvas.drawRect(Rect.makeXYWH(180f, 130f, 40f, 40f), Paint().apply { color = 0xFFFFFFFF.toInt() })
        val image = org.jetbrains.skia.Image.makeFromBitmap(bmp).toComposeImageBitmap()
        val state = ZoomState()
        val scene = ImageComposeScene(400, 300, Density(1f)) {
            ZoomableImage(image, Modifier.fillMaxSize(), state)
        }
        try {
            scene.render(0L)
            val at = Offset(300f, 100f)
            repeat(4) { i ->
                scene.sendPointerEvent(PointerEventType.Move, at)
                scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, -1f))
                scene.render((i + 1) * 16_000_000L)
            }
            assertTrue(state.scale > 1.9f, "skala po przewinięciu w górę: ${state.scale}")
            assertTrue(state.offset.x < 0f && state.offset.y > 0f, "zoom nie trzyma się kursora: ${state.offset}")
            val out = File("build/preview").apply { mkdirs() }
            scene.render(200_000_000L).encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, "zoom-in.png").writeBytes(it) }
            repeat(10) { i ->
                scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, 1f))
                scene.render(300_000_000L + i * 16_000_000L)
            }
            assertEquals(1f, state.scale)
            assertEquals(Offset.Zero, state.offset)
        } finally {
            scene.close()
        }
    }
}
