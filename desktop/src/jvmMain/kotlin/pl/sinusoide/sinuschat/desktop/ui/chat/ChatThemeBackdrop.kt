package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import pl.sinusoide.sinuschat.desktop.chat.ThemeStore
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import kotlin.math.roundToInt

internal val LocalChatTint = staticCompositionLocalOf<Color?> { null }

internal fun themeTint(id: String, image: ImageBitmap?): Color? = when (id) {
    ThemeStore.SINUSOIDE -> Color(0xFF2AE0F5)
    ThemeStore.LOVE -> Color(0xFFFF5C8A)
    ThemeStore.AERO -> Color(0xFF3AA0E8)
    ThemeStore.CUSTOM -> image?.let { vivid(it) }
    else -> null
}

private fun vivid(img: ImageBitmap): Color? = runCatching {
    val map = img.toPixelMap()
    val stepX = (img.width / 32).coerceAtLeast(1)
    val stepY = (img.height / 64).coerceAtLeast(1)
    var r = 0.0
    var g = 0.0
    var b = 0.0
    var wsum = 0.0
    val hsv = FloatArray(3)
    var y = 0
    while (y < img.height) {
        var x = 0
        while (x < img.width) {
            val c = map[x, y]
            java.awt.Color.RGBtoHSB((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
            val w = (hsv[1] * hsv[2]).toDouble().let { it * it } + 0.002
            r += c.red * w
            g += c.green * w
            b += c.blue * w
            wsum += w
            x += stepX
        }
        y += stepY
    }
    java.awt.Color.RGBtoHSB((r / wsum * 255).toInt(), (g / wsum * 255).toInt(), (b / wsum * 255).toInt(), hsv)
    val rgb = java.awt.Color.HSBtoRGB(hsv[0], (hsv[1] * 1.3f).coerceIn(0.35f, 1f), hsv[2].coerceIn(0.55f, 1f))
    Color(rgb or 0xFF000000.toInt())
}.getOrNull()

internal fun Modifier.themeBar(tint: Color?, bottom: Boolean): Modifier {
    val base = background(SinusColors.surface)
    if (tint == null) return base
    val colors = listOf(tint.copy(alpha = 0x40 / 255f), tint.copy(alpha = 0x16 / 255f), tint.copy(alpha = 0x4A / 255f))
    return base.background(Brush.linearGradient(if (bottom) colors.reversed() else colors, Offset.Zero, Offset.Infinite))
}

internal fun onTint(tint: Color): Color = if (tint.luminance() > 0.55f) Color(0xFF10202C) else Color.White

internal fun themePrint(id: String): ColorFilter? =
    pl.sinusoide.sinuschat.desktop.ui.Paper.wallpaper(id == ThemeStore.SINUSOIDE || id == ThemeStore.LOVE)

@Composable
internal fun ChatThemeBackdrop(id: String, image: ImageBitmap, modifier: Modifier = Modifier) {
    val print = themePrint(id)
    if (id == ThemeStore.CUSTOM && image.width < image.height) {
        Canvas(modifier.fillMaxSize().clipToBounds().blur(28.dp)) { cover(image, 0.55f, print) }
        Canvas(modifier.fillMaxSize().clipToBounds()) { fit(image, print) }
    } else {
        Canvas(modifier.fillMaxSize().clipToBounds()) { cover(image, 1f, print) }
    }
}

private fun DrawScope.cover(img: ImageBitmap, alpha: Float, print: ColorFilter?) {
    val s = maxOf(size.width / img.width, size.height / img.height)
    val w = (img.width * s).roundToInt()
    val h = (img.height * s).roundToInt()
    drawImage(img, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()), dstSize = IntSize(w, h), alpha = alpha, colorFilter = print, filterQuality = FilterQuality.High)
}

private fun DrawScope.fit(img: ImageBitmap, print: ColorFilter?) {
    val s = minOf(size.width / img.width, size.height / img.height)
    val w = (img.width * s).roundToInt()
    val h = (img.height * s).roundToInt()
    drawImage(img, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()), dstSize = IntSize(w, h), colorFilter = print, filterQuality = FilterQuality.High)
}

internal class ChatPalette(
    val mine: Color,
    val mineTime: Color,
    val read: Color,
    val other: Color,
    val pill: Color,
    val pillStroke: Color,
    val pillText: Color,
    val dayText: Color,
    val dayScrim: Color
)

internal val LocalChatPalette = staticCompositionLocalOf<ChatPalette?> { null }

internal val onMineColor: Color
    @Composable get() = if (LocalChatPalette.current != null) Color.White else SinusColors.onBubbleMine

private val paperPalette = ChatPalette(
    mine = pl.sinusoide.sinuschat.desktop.ui.Paper.INK,
    mineTime = Color(0xFFC9C9C9),
    read = Color.White,
    other = Color.White,
    pill = Color.White,
    pillStroke = pl.sinusoide.sinuschat.desktop.ui.Paper.LINE,
    pillText = pl.sinusoide.sinuschat.desktop.ui.Paper.INK,
    dayText = pl.sinusoide.sinuschat.desktop.ui.Paper.INK,
    dayScrim = Color.White
)

internal fun chatPalette(id: String, tint: Color?): ChatPalette? {
    if (pl.sinusoide.sinuschat.desktop.ui.Paper.on) return paperPalette
    if (id == ThemeStore.NONE || tint == null) return null
    val p = SinusColors.palette
    if (p.key == pl.sinusoide.sinuschat.desktop.ui.Themes.FLOW || p.key == pl.sinusoide.sinuschat.desktop.ui.Themes.RETRO) return null
    val mine = when (id) {
        ThemeStore.SINUSOIDE -> Color(0xFF0E6577)
        ThemeStore.LOVE -> Color(0xFFB52D5F)
        ThemeStore.AERO -> Color(0xFF1F78C8)
        else -> darkEnough(tint)
    }
    val surface = p.surface.copy(alpha = 1f)
    val baseOther = if (p.bubbleOther.alpha > 0.75f) p.bubbleOther.copy(alpha = 1f) else p.card.copy(alpha = 1f)
    val onSurface = readableOn(tint, surface)
    return ChatPalette(
        mine = mine,
        mineTime = mix(mine, Color.White, 0.72f),
        read = mix(tint, Color.White, 0.55f),
        other = mix(baseOther, tint, if (p.dark) 0.16f else 0.10f).copy(alpha = 0xF2 / 255f),
        pill = surface.copy(alpha = 0xE6 / 255f),
        pillStroke = tint.copy(alpha = 0.5f),
        pillText = onSurface,
        dayText = p.textPrimary,
        dayScrim = surface.copy(alpha = 0xC7 / 255f)
    )
}

private fun mix(a: Color, b: Color, t: Float): Color =
    Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)

private fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

private fun darkEnough(c: Color): Color {
    var x = c.copy(alpha = 1f)
    var i = 0
    while (x.luminance() > 0.16f && i < 20) {
        x = mix(x, Color.Black, 0.1f)
        i++
    }
    return x
}

private fun readableOn(c: Color, bg: Color): Color {
    val toward = if (bg.luminance() < 0.4f) Color.White else Color.Black
    var x = c.copy(alpha = 1f)
    var i = 0
    while (contrast(x, bg) < 4.5f && i < 20) {
        x = mix(x, toward, 0.12f)
        i++
    }
    return x
}
