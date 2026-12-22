package pl.sinusoide.sinuschat.desktop.ui.aero

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.geom.RoundRectangle2D

object AeroStyle {
    const val BAR = 30
    const val FRAME = 8
    const val RADIUS = 8

    val font: FontFamily by lazy { systemFamily("Segoe UI") }

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    private fun systemFamily(name: String): FontFamily = runCatching {
        FontFamily(
            androidx.compose.ui.text.platform.SystemFont(name, FontWeight.Normal),
            androidx.compose.ui.text.platform.SystemFont(name, FontWeight.SemiBold),
            androidx.compose.ui.text.platform.SystemFont(name, FontWeight.Bold)
        )
    }.getOrDefault(FontFamily.SansSerif)

    private val streaks = arrayOf(
        floatArrayOf(0.02f, 26f, 0.10f), floatArrayOf(0.09f, 9f, 0.16f), floatArrayOf(0.15f, 54f, 0.06f),
        floatArrayOf(0.27f, 14f, 0.13f), floatArrayOf(0.33f, 34f, 0.07f), floatArrayOf(0.46f, 7f, 0.18f),
        floatArrayOf(0.52f, 46f, 0.06f), floatArrayOf(0.63f, 18f, 0.12f), floatArrayOf(0.71f, 30f, 0.08f),
        floatArrayOf(0.82f, 10f, 0.15f), floatArrayOf(0.88f, 40f, 0.06f), floatArrayOf(0.97f, 16f, 0.11f)
    )

    internal fun streakPaths(w: Float, h: Float): List<Pair<Path, Float>> {
        val lean = 0.62f * h
        val period = maxOf(w, 520f)
        val out = ArrayList<Pair<Path, Float>>()
        var base = -lean
        while (base < w + lean) {
            for (s in streaks) {
                val x = base + s[0] * period
                val sw = s[1]
                out += Path().apply {
                    moveTo(x, 0f)
                    lineTo(x + sw, 0f)
                    lineTo(x + sw - lean, h)
                    lineTo(x - lean, h)
                    close()
                } to s[2]
            }
            base += period
        }
        return out
    }

    val glassTop = Color(0xFF8DB7E8)
    val glassMid = Color(0xFF4C84CB)
    val glassLow = Color(0xFF3F77C1)
    private val dimTop = Color(0xFFC3D6EC)
    private val dimMid = Color(0xFF9DB7D8)
    private val dimLow = Color(0xFF93AFD3)

    internal fun DrawScope.glass(active: Boolean, bar: Float, paths: List<Pair<Path, Float>>) {
        val w = size.width
        val h = size.height
        val top = if (active) glassTop else dimTop
        val mid = if (active) glassMid else dimMid
        val low = if (active) glassLow else dimLow
        drawRect(Brush.verticalGradient(0f to top, 1f to mid, startY = 0f, endY = bar), size = Size(w, bar))
        drawRect(
            Brush.verticalGradient(0f to mid, 1f to low, startY = bar, endY = maxOf(h, bar + 1f)),
            topLeft = Offset(0f, bar), size = Size(w, maxOf(0f, h - bar))
        )
        val k = if (active) 1.6f else 0.9f
        for ((path, a) in paths) drawPath(path, Color.White.copy(alpha = (a * k).coerceAtMost(1f)))
        drawRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.50f), 1f to Color.White.copy(alpha = 0f), startY = 0f, endY = bar * 0.6f),
            size = Size(w, bar * 0.6f)
        )
    }
}

enum class CaptionGlyph { MINIMIZE, MAXIMIZE, RESTORE, CLOSE }

private val glyphInk = Color(0xFF142640)

internal fun DrawScope.captionGlyph(glyph: CaptionGlyph, cx: Float, cy: Float, strength: Float) {
    val u = 1.dp.toPx()
    val ink = glyphInk.copy(alpha = 0.78f * strength)
    val white = Color.White.copy(alpha = 0.55f + 0.45f * strength)
    fun px(v: Float) = kotlin.math.round(v)
    if (glyph == CaptionGlyph.CLOSE) {
        val ax = 4.1f * u
        val ay = 3.6f * u
        for ((color, width) in listOf(ink to 4.8f * u, white to 2.8f * u)) {
            drawLine(color, Offset(cx - ax, cy - ay), Offset(cx + ax, cy + ay), strokeWidth = width, cap = StrokeCap.Square)
            drawLine(color, Offset(cx + ax, cy - ay), Offset(cx - ax, cy + ay), strokeWidth = width, cap = StrokeCap.Square)
        }
        return
    }
    val bars: List<FloatArray> = when (glyph) {
        CaptionGlyph.MINIMIZE -> listOf(floatArrayOf(-4.5f, 2.5f, 9f, 2.5f))
        CaptionGlyph.MAXIMIZE -> listOf(
            floatArrayOf(-5f, -4f, 10f, 2.5f), floatArrayOf(-5f, 3f, 10f, 1.2f),
            floatArrayOf(-5f, -4f, 1.2f, 8.2f), floatArrayOf(3.8f, -4f, 1.2f, 8.2f)
        )
        else -> listOf(
            floatArrayOf(-2f, -5f, 7.5f, 2f), floatArrayOf(4.3f, -5f, 1.2f, 6.2f), floatArrayOf(-2f, -5f, 1.2f, 2.6f),
            floatArrayOf(2.2f, 0f, 3.3f, 1.2f),
            floatArrayOf(-5.5f, -1.8f, 7.5f, 2.2f), floatArrayOf(-5.5f, 4.2f, 7.5f, 1.2f),
            floatArrayOf(-5.5f, -1.8f, 1.2f, 7.2f), floatArrayOf(0.8f, -1.8f, 1.2f, 7.2f)
        )
    }
    val ox = px(cx)
    val oy = px(cy)
    val outline = Path()
    val fill = Path()
    for (b in bars) {
        outline.op(outline, Path().apply { addRect(Rect(ox + (b[0] - 1f) * u, oy + (b[1] - 1f) * u, ox + (b[0] + b[2] + 1f) * u, oy + (b[1] + b[3] + 1f) * u)) }, PathOperation.Union)
        fill.op(fill, Path().apply { addRect(Rect(ox + b[0] * u, oy + b[1] * u, ox + (b[0] + b[2]) * u, oy + (b[1] + b[3]) * u)) }, PathOperation.Union)
    }
    drawPath(outline, ink)
    drawPath(fill, white)
}

internal fun DrawScope.captionButtonArt(
    glyph: CaptionGlyph, roundLeft: Boolean, roundRight: Boolean,
    active: Boolean, hovered: Boolean, pressed: Boolean
) {
    val w = size.width
    val h = size.height
    val r = 4.5.dp.toPx()
    val px = 1.dp.toPx()
    fun rr(l: Float, t: Float, rt: Float, b: Float, rad: Float) = Path().apply {
        addRoundRect(
            RoundRect(
                l, t, rt, b,
                CornerRadius.Zero, CornerRadius.Zero,
                if (roundRight) CornerRadius(rad) else CornerRadius.Zero,
                if (roundLeft) CornerRadius(rad) else CornerRadius.Zero
            )
        )
    }
    val body = rr(0f, -r, w, h, r)
    val close = glyph == CaptionGlyph.CLOSE
    val red = close && (active || hovered || pressed)
    val stops: List<Color> = when {
        red && pressed -> listOf(Color(0xFFD48B79), Color(0xFFB0472D), Color(0xFF8A1C08), Color(0xFFA9341A))
        red && hovered -> listOf(Color(0xFFF7B9A6), Color(0xFFEC7A5C), Color(0xFFD8381A), Color(0xFFF05A30))
        red -> listOf(Color(0xFFE6AD9D), Color(0xFFD27D66), Color(0xFFC0462B), Color(0xFFC85A3E))
        pressed -> listOf(Color(0xFF9EC2E8), Color(0xFF5A8FCC), Color(0xFF235A9E), Color(0xFF3F79BE))
        hovered -> listOf(Color(0xFFE3F4FF), Color(0xFFA9DCFB), Color(0xFF4DB0F0), Color(0xFF7CD0FF))
        active -> listOf(Color(0xCCE9F1FB), Color(0xB3C4D8EF), Color(0x998DAFDB), Color(0xA6A8C3E6))
        else -> listOf(Color(0x8CF0F4FA), Color(0x73D9E3F0), Color(0x59BFCFE5), Color(0x66CBD8EA))
    }
    clipPath(body) {
        drawRect(Brush.verticalGradient(0f to stops[0], 0.47f to stops[1], 0.53f to stops[2], 1f to stops[3]))
        drawRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 1f to Color.White.copy(alpha = 0.06f), endY = h * 0.47f),
            size = Size(w, h * 0.47f)
        )
        val glow = when {
            pressed -> Color.Transparent
            red && hovered -> Color(0xFFFFC2A0)
            red -> Color(0xFFF08A68)
            hovered -> Color(0xFFB8F2FF)
            else -> Color.Transparent
        }
        if (glow != Color.Transparent) {
            val c = Offset(w / 2f, h)
            scale(w / h, 1f, c) {
                drawCircle(
                    Brush.radialGradient(0f to glow.copy(alpha = 0.95f), 0.55f to glow.copy(alpha = 0.35f), 1f to glow.copy(alpha = 0f), center = c, radius = h * 0.78f),
                    h * 0.78f, c
                )
            }
        }
    }
    clipRect(0f, 0f, w, h) {
        drawPath(
            rr(if (roundLeft) 1.5f * px else 0.5f * px, -r, w - 1.5f * px, h - 1.5f * px, r - px),
            Color.White.copy(alpha = if (active || hovered) 0.62f else 0.40f), style = Stroke(px)
        )
        drawPath(
            rr(if (roundLeft) px / 2f else -2f * px, -r, w - px / 2f, h - px / 2f, r - px / 2f),
            if (red) Color(0xF2421410) else if (active) Color(0xF21B2F4C) else Color(0xB34E6280), style = Stroke(px)
        )
    }
    captionGlyph(glyph, w / 2f, h / 2f + 0.5f * px, if (active || hovered || pressed) 1f else 0.55f)
}

@Composable
fun AeroCaptionButtons(
    active: Boolean,
    maximized: Boolean,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val h = if (maximized) 18 else 20
    Row(modifier) {
        CaptionButton(CaptionGlyph.MINIMIZE, 26, h, roundLeft = true, roundRight = false, active = active, onClick = onMinimize)
        CaptionButton(if (maximized) CaptionGlyph.RESTORE else CaptionGlyph.MAXIMIZE, 27, h, roundLeft = false, roundRight = false, active = active, onClick = onMaximize)
        CaptionButton(CaptionGlyph.CLOSE, 45, h, roundLeft = false, roundRight = true, active = active, onClick = onClose)
    }
}

@Composable
private fun CaptionButton(glyph: CaptionGlyph, width: Int, height: Int, roundLeft: Boolean, roundRight: Boolean, active: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    Canvas(
        Modifier.size(width.dp, height.dp)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
    ) {
        captionButtonArt(glyph, roundLeft, roundRight, active, hovered, pressed)
    }
}

@Composable
fun AeroCaption(
    title: String,
    icon: Painter,
    active: Boolean,
    maximized: Boolean,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val edge = if (maximized) 2.dp else (AeroStyle.FRAME - 1).dp
    Box(modifier.fillMaxWidth().height(AeroStyle.BAR.dp)) {
        Row(
            Modifier.fillMaxSize().padding(start = edge + 2.dp, end = 112.dp, bottom = if (maximized) 0.dp else 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(icon, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).drawBehind { titleGlow(active) },
                style = TextStyle(
                    color = if (active) Color(0xFF000000) else Color(0xFF4D5A6B),
                    fontSize = 12.sp, fontFamily = AeroStyle.font
                )
            )
        }
        AeroCaptionButtons(
            active, maximized, onMinimize, onMaximize, onClose,
            Modifier.align(Alignment.TopEnd).padding(end = if (maximized) 2.dp else (AeroStyle.FRAME - 2).dp)
        )
    }
}

internal fun DrawScope.titleGlow(active: Boolean) {
    val glow = if (active) 0.82f else 0.55f
    val c = Offset(size.width / 2f, size.height / 2f)
    val ry = size.height / 2f + 6.dp.toPx()
    val rx = size.width / 2f + 18.dp.toPx()
    scale(rx / ry, 1f, c) {
        drawCircle(
            Brush.radialGradient(
                0f to Color.White.copy(alpha = glow), 0.5f to Color.White.copy(alpha = glow * 0.75f), 1f to Color.White.copy(alpha = 0f),
                center = c, radius = ry
            ),
            ry, c
        )
    }
}

@Composable
fun AeroFrame(active: Boolean, maximized: Boolean, caption: @Composable () -> Unit, content: @Composable () -> Unit) {
    val frame = if (maximized) 0.dp else AeroStyle.FRAME.dp
    Column(
        Modifier.fillMaxSize().drawWithCache {
            val paths = AeroStyle.streakPaths(size.width, size.height)
            onDrawBehind {
                val bar = AeroStyle.BAR.dp.toPx()
                val f = frame.toPx()
                val px = 1.dp.toPx()
                with(AeroStyle) { glass(active, bar, paths) }
                val l = f - px
                val t = bar - px
                val r = size.width - f + px
                val b = size.height - f + px
                drawRect(Color.White.copy(alpha = if (active) 0.55f else 0.45f), Offset(l - px / 2f, t - px / 2f), Size(r - l + px, b - t + px), style = Stroke(px))
                drawRect(if (active) Color(0xFF2B4A72) else Color(0xFF7F95B3), Offset(l + px / 2f, t + px / 2f), Size(r - l - px, b - t - px), style = Stroke(px))
                if (!maximized) {
                    val radius = AeroStyle.RADIUS.dp.toPx()
                    drawRoundRect(
                        Color.White.copy(alpha = 0.55f), Offset(px * 1.5f, px * 1.5f), Size(size.width - 3f * px, size.height - 3f * px),
                        CornerRadius(radius - px), style = Stroke(px)
                    )
                    drawRoundRect(
                        if (active) Color(0xFF1C3150) else Color(0xFF6E83A0), Offset(px / 2f, px / 2f), Size(size.width - px, size.height - px),
                        CornerRadius(radius), style = Stroke(px)
                    )
                }
            }
        }
    ) {
        caption()
        Box(Modifier.weight(1f).fillMaxWidth().padding(start = frame, end = frame, bottom = frame)) { content() }
    }
}

internal fun usableBounds(window: java.awt.Window): java.awt.Rectangle {
    val gc = window.graphicsConfiguration
    val b = gc.bounds
    val ins = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
    return java.awt.Rectangle(b.x + ins.left, b.y + ins.top, b.width - ins.left - ins.right, b.height - ins.top - ins.bottom)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FrameWindowScope.AeroWindow(
    title: String,
    icon: Painter,
    state: WindowState,
    active: Boolean,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val maximized = state.placement == WindowPlacement.Maximized
    fun toggle() {
        if (state.placement == WindowPlacement.Maximized) {
            state.placement = WindowPlacement.Floating
        } else {
            runCatching { window.maximizedBounds = usableBounds(window) }
            state.placement = WindowPlacement.Maximized
        }
    }
    DisposableEffect(window, maximized) {
        fun reshape() {
            runCatching {
                window.shape = if (maximized) null else {
                    val d = AeroStyle.RADIUS * 2.0
                    RoundRectangle2D.Double(0.0, 0.0, window.width.toDouble(), window.height.toDouble(), d, d)
                }
            }
        }
        val listener = object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent?) = reshape()
        }
        window.addComponentListener(listener)
        reshape()
        onDispose {
            window.removeComponentListener(listener)
            runCatching { window.shape = null }
        }
    }
    AeroFrame(
        active, maximized,
        caption = {
            WindowDraggableArea(
                Modifier.onPointerEvent(PointerEventType.Press) { if (it.awtEventOrNull?.clickCount == 2) toggle() }
            ) {
                AeroCaption(title, icon, active, maximized, { state.isMinimized = true }, ::toggle, onClose)
            }
        },
        content = content
    )
}
