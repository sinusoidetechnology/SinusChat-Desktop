package pl.sinusoide.sinuschat.desktop.ui

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.random.Random

object Paper {

    val INK = Color(0xFF141414)
    val SHEET = Color(0xFFF6F5F0)
    val LINE = Color(0xFF2B2B2B)
    val WASH = Color(0x14141414)

    val on: Boolean get() = SinusColors.palette.key == Themes.PAPER

    private var colourful by mutableIntStateOf(0)

    private val white = floatArrayOf(SHEET.red, SHEET.green, SHEET.blue)

    private val print = Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(FloatArray(20).apply {
            for (row in 0..2) {
                this[row * 5] = 0.30f * white[row]
                this[row * 5 + 1] = 0.50f * white[row]
                this[row * 5 + 2] = 0.20f * white[row]
            }
            this[18] = 1f
        }))
    }

    private val sheen = Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(FloatArray(20).apply {
            for (row in 0..2) this[row * 6] = white[row]
            this[18] = 1f
        }))
    }

    internal val ink: Paint get() = if (colourful > 0) sheen else print

    internal val grain: ShaderBrush by lazy { ShaderBrush(ImageShader(tile(), TileMode.Repeated, TileMode.Repeated)) }

    private fun tone(k: Float, offset: Float): ColorFilter = ColorFilter.colorMatrix(ColorMatrix(FloatArray(20).apply {
        for (row in 0..2) {
            this[row * 5] = 0.30f * k
            this[row * 5 + 1] = 0.50f * k
            this[row * 5 + 2] = 0.20f * k
            this[row * 5 + 4] = offset
        }
        this[18] = 1f
    }))

    private val drawing by lazy { tone(-0.55f, 255f) }

    private val faded by lazy { tone(0.45f, 140.25f) }

    fun wallpaper(dark: Boolean): ColorFilter? = if (!on) null else if (dark) drawing else faded

    fun glow(c: Color): Color = if (on) Color.Transparent else c

    fun onDark(c: Color): Color = if (on) Color.White else c

    fun vivid(c: Color): Boolean =
        c.alpha > 0.5f && maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue) > 0.235f

    @Composable
    fun KeepColour() {
        DisposableEffect(Unit) {
            colourful++
            onDispose { colourful-- }
        }
    }

    private const val SIZE = 256

    private fun tile(): ImageBitmap {
        val rnd = Random(2009)
        val coarse = FloatArray(32 * 32) { rnd.nextFloat() }
        val soft = FloatArray(8 * 8) { rnd.nextFloat() }
        val img = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val fine = rnd.nextFloat() - 0.5f
            val v = fine * 0.55f + (sample(coarse, 32, x, y) - 0.5f) * 0.35f + (sample(soft, 8, x, y) - 0.5f) * 0.25f
            val a = (abs(v) * 30f).toInt().coerceIn(0, 22)
            img.setRGB(x, y, if (v < 0) a shl 24 else (a shl 24) or 0x00FFFFFF)
        }
        return img.toComposeImageBitmap()
    }

    private fun sample(f: FloatArray, n: Int, x: Int, y: Int): Float {
        val fx = x * n / SIZE.toFloat()
        val fy = y * n / SIZE.toFloat()
        val x0 = fx.toInt()
        val y0 = fy.toInt()
        val tx = fx - x0
        val ty = fy - y0
        fun at(i: Int, j: Int) = f[(j % n) * n + i % n]
        val a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
        val b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
        return a + (b - a) * ty
    }
}

fun Modifier.paper(grain: Boolean = false): Modifier = if (!Paper.on) this else drawWithContent {
    drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paper.ink) }
    drawContent()
    drawIntoCanvas { it.restore() }
    if (grain) drawRect(Paper.grain)
}

fun Modifier.edge(shape: Shape): Modifier = if (Paper.on) border(1.dp, Paper.LINE, shape) else this

fun Modifier.lift(elevation: Dp, shape: Shape = RectangleShape): Modifier = if (Paper.on) this else shadow(elevation, shape)

@Composable
fun paperSwitch(): androidx.compose.material3.SwitchColors = androidx.compose.material3.SwitchDefaults.colors(
    checkedTrackColor = Paper.INK,
    checkedThumbColor = Color.White,
    checkedBorderColor = Paper.INK,
    uncheckedTrackColor = Color.White,
    uncheckedThumbColor = Paper.INK,
    uncheckedBorderColor = Paper.LINE
)
