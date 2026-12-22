package pl.sinusoide.sinuschat.desktop.ui.aero

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max
import kotlin.math.min

object AeroWallpaper {

    private class Ribbon(
        val x0: Float, val y0: Float, val x1: Float, val y1: Float,
        val x2: Float, val y2: Float, val x3: Float, val y3: Float,
        val color: Color, val strength: Float, val width: Float
    )

    private val ribbons = listOf(
        Ribbon(-0.10f, 0.80f, 0.22f, 0.74f, 0.52f, 0.40f, 1.10f, 0.33f, Color(0xFF8FE9FF), 1.00f, 1.00f),
        Ribbon(-0.10f, 0.86f, 0.30f, 0.80f, 0.62f, 0.47f, 1.10f, 0.43f, Color(0xFFE2F6FF), 0.85f, 0.80f),
        Ribbon(-0.10f, 0.72f, 0.18f, 0.64f, 0.46f, 0.31f, 1.10f, 0.22f, Color(0xFFA6F2CF), 0.55f, 0.70f),
        Ribbon(-0.10f, 0.93f, 0.36f, 0.88f, 0.72f, 0.58f, 1.10f, 0.55f, Color(0xFFFFFFFF), 0.45f, 0.60f),
        Ribbon(0.05f, 1.06f, 0.40f, 0.84f, 0.80f, 0.71f, 1.10f, 0.68f, Color(0xFFFFE2A6), 0.32f, 0.55f),
        Ribbon(-0.10f, 0.62f, 0.24f, 0.56f, 0.44f, 0.24f, 1.10f, 0.12f, Color(0xFF7FD6FF), 0.40f, 0.65f)
    )

    private val bokeh = arrayOf(
        floatArrayOf(0.16f, 0.58f, 9f, 0.20f), floatArrayOf(0.27f, 0.50f, 4f, 0.35f), floatArrayOf(0.41f, 0.43f, 15f, 0.10f),
        floatArrayOf(0.63f, 0.37f, 5f, 0.30f), floatArrayOf(0.71f, 0.47f, 12f, 0.12f), floatArrayOf(0.84f, 0.31f, 3f, 0.40f),
        floatArrayOf(0.90f, 0.40f, 8f, 0.16f), floatArrayOf(0.33f, 0.77f, 6f, 0.14f), floatArrayOf(0.77f, 0.62f, 10f, 0.09f)
    )

    fun DrawScope.paint() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return
        val big = max(w, h)
        val small = min(w, h)
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF0A2F66), 0.40f to Color(0xFF1158AA), 0.62f to Color(0xFF1462B5), 1f to Color(0xFF072656)
            )
        )
        val bloom = Offset(w * 0.56f, h * 0.44f)
        drawCircle(
            Brush.radialGradient(
                0f to Color(0x995FC0FF), 0.32f to Color(0x4D3A9BE8), 1f to Color(0x003A9BE8),
                center = bloom, radius = big * 0.62f
            ),
            radius = big * 0.62f, center = bloom
        )
        val unit = small / 420f
        for (r in ribbons) {
            val path = Path().apply {
                moveTo(r.x0 * w, r.y0 * h)
                cubicTo(r.x1 * w, r.y1 * h, r.x2 * w, r.y2 * h, r.x3 * w, r.y3 * h)
            }
            val fade = Brush.horizontalGradient(
                0f to r.color.copy(alpha = 0f), 0.22f to r.color, 0.78f to r.color, 1f to r.color.copy(alpha = 0f)
            )
            for ((mult, a) in listOf(26f to 0.07f, 9f to 0.16f, 3f to 0.34f, 1f to 0.85f)) {
                drawPath(path, fade, alpha = (a * r.strength).coerceAtMost(1f), style = Stroke(width = 1.4f * r.width * unit * mult, cap = StrokeCap.Round))
            }
        }
        for (b in bokeh) {
            val c = Offset(w * b[0], h * b[1])
            val radius = b[2] * big / 1200f * 2f
            drawCircle(
                Brush.radialGradient(
                    0f to Color.White.copy(alpha = b[3]), 0.7f to Color.White.copy(alpha = b[3] * 0.4f), 1f to Color.White.copy(alpha = 0f),
                    center = c, radius = radius
                ),
                radius = radius, center = c
            )
        }
        val core = Offset(w * 0.56f, h * 0.44f)
        drawCircle(
            Brush.radialGradient(0f to Color(0x66E8F7FF), 0.5f to Color(0x1AB8E4FF), 1f to Color(0x00B8E4FF), center = core, radius = small * 0.42f),
            radius = small * 0.42f, center = core
        )
        val vig = Offset(w * 0.5f, h * 0.46f)
        drawRect(
            Brush.radialGradient(
                0f to Color(0x0000081C), 0.55f to Color(0x0000081C), 1f to Color(0x9900081C),
                center = vig, radius = big * 0.80f
            ),
            size = Size(w, h)
        )
    }
}

@Composable
fun AeroWallpaperView(modifier: Modifier = Modifier) {
    Canvas(modifier) { with(AeroWallpaper) { paint() } }
}
