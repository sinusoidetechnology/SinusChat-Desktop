package pl.sinusoide.sinuschat.desktop.ui.aero

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
    const val FRAME = 7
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

    internal fun DrawScope.glass(active: Boolean, bar: Float, paths: List<Pair<Path, Float>>) {
        val w = size.width
        val h = size.height
        val top = if (active) Color(0xFFC6DDF6) else Color(0xFFE3ECF7)
        val mid = if (active) Color(0xFF94B9E6) else Color(0xFFCADBF0)
        val low = if (active) Color(0xFF86AEE0) else Color(0xFFC2D5EC)
        drawRect(Brush.verticalGradient(0f to top, 1f to mid, startY = 0f, endY = bar), size = Size(w, bar))
        drawRect(Brush.verticalGradient(0f to mid, 1f to low, startY = bar, endY = maxOf(h, bar + 1f)), topLeft = Offset(0f, bar), size = Size(w, maxOf(0f, h - bar)))
        val k = if (active) 1.5f else 0.8f
        for ((path, a) in paths) drawPath(path, Color.White.copy(alpha = a * k))
        drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 1f to Color.White.copy(alpha = 0f), startY = 0f, endY = bar * 0.55f), size = Size(w, bar * 0.55f))
    }
}

private enum class Glyph { MINIMIZE, MAXIMIZE, RESTORE, CLOSE }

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
            Modifier.fillMaxSize().padding(start = edge + 3.dp, end = 110.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(icon, null, Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            val glow = if (active) 0.75f else 0.5f
            Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).drawBehind {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val ry = size.height / 2f + 5.dp.toPx()
                    val rx = size.width / 2f + 16.dp.toPx()
                    scale(rx / ry, 1f, c) {
                        drawCircle(
                            Brush.radialGradient(
                                0f to Color.White.copy(alpha = glow), 0.55f to Color.White.copy(alpha = glow * 0.6f), 1f to Color.White.copy(alpha = 0f),
                                center = c, radius = ry
                            ),
                            ry, c
                        )
                    }
                },
                style = TextStyle(
                    color = if (active) Color(0xFF0E1D30) else Color(0xFF5E6F85), fontSize = 12.5.sp, fontFamily = AeroStyle.font
                )
            )
        }
        Row(Modifier.align(Alignment.TopEnd).padding(end = edge, top = if (maximized) 0.dp else 1.dp)) {
            CaptionButton(Glyph.MINIMIZE, 26, roundLeft = true, roundRight = false, active = active, onClick = onMinimize)
            CaptionButton(if (maximized) Glyph.RESTORE else Glyph.MAXIMIZE, 27, roundLeft = false, roundRight = false, active = active, onClick = onMaximize)
            CaptionButton(Glyph.CLOSE, 45, roundLeft = false, roundRight = true, active = active, onClick = onClose)
        }
    }
}

@Composable
private fun CaptionButton(glyph: Glyph, width: Int, roundLeft: Boolean, roundRight: Boolean, active: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val close = glyph == Glyph.CLOSE
    Canvas(
        Modifier.size(width.dp, 20.dp).clickable(interactionSource = source, indication = null, onClick = onClick)
    ) {
        val w = size.width
        val h = size.height
        val r = 4.dp.toPx()
        val px = 1.dp.toPx()
        fun shape(inset: Float) = Path().apply {
            addRoundRect(
                RoundRect(
                    inset, -r, w - inset, h - inset,
                    CornerRadius.Zero, CornerRadius.Zero,
                    if (roundRight) CornerRadius(r - inset) else CornerRadius.Zero,
                    if (roundLeft) CornerRadius(r - inset) else CornerRadius.Zero
                )
            )
        }
        val outer = shape(px / 2f)
        val red = close && (active || hovered || pressed)
        val fill = when {
            red && pressed -> listOf(Color(0xFFD9826C), Color(0xFFB2391E), Color(0xFF8E1F0A), Color(0xFFB03A1F))
            red && hovered -> listOf(Color(0xFFFFB9A6), Color(0xFFF26A4C), Color(0xFFE0341A), Color(0xFFFF7A52))
            red -> listOf(Color(0xFFE9A99A), Color(0xFFD2735C), Color(0xFFC0442B), Color(0xFFD0674B))
            pressed -> listOf(Color(0xFF9CC0E6), Color(0xFF4F86C6), Color(0xFF2C5D9E), Color(0xFF4F86C6))
            hovered -> listOf(Color(0xFFDFF3FF), Color(0xFF9CD6F8), Color(0xFF55B4EE), Color(0xFF8ED8FF))
            active -> listOf(Color(0xFFE8F0FA), Color(0xFFC9DAEF), Color(0xFFAFC6E6), Color(0xFFC5D9F1))
            else -> listOf(Color(0xFFF1F5FB), Color(0xFFE2EAF5), Color(0xFFD6E1F0), Color(0xFFE0E9F5))
        }
        clipPath(outer) {
            drawRect(Brush.verticalGradient(0f to fill[0], 0.48f to fill[1], 0.52f to fill[2], 1f to fill[3]))
            drawRect(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.5f), 1f to Color.White.copy(alpha = 0.08f), endY = h * 0.48f),
                size = Size(w, h * 0.48f)
            )
            if (hovered && !pressed) {
                drawCircle(
                    Brush.radialGradient(0f to Color.White.copy(alpha = 0.55f), 1f to Color.White.copy(alpha = 0f), center = Offset(w / 2f, h), radius = w * 0.6f),
                    w * 0.6f, Offset(w / 2f, h)
                )
            }
        }
        drawPath(shape(px * 1.5f), Color.White.copy(alpha = if (active) 0.55f else 0.4f), style = Stroke(px))
        drawPath(outer, if (active) Color(0xFF3B5578).copy(alpha = 0.9f) else Color(0xFF8193AB), style = Stroke(px))
        if (!close) drawLine(Color(0xFF3B5578).copy(alpha = if (active) 0.55f else 0.35f), Offset(w - px / 2f, 0f), Offset(w - px / 2f, h), px)
        glyph(glyph, if (active || hovered) 1f else 0.6f)
    }
}

private fun DrawScope.glyph(glyph: Glyph, strength: Float) {
    val u = 1.dp.toPx()
    val cx = size.width / 2f
    val cy = size.height / 2f + 0.5f * u
    val dark = Color(0xFF1C2B40).copy(alpha = 0.75f * strength)
    val white = Color.White.copy(alpha = strength)
    if (glyph == Glyph.CLOSE) {
        val a = 4.2f * u
        drawLine(dark, Offset(cx - a, cy - a), Offset(cx + a, cy + a), strokeWidth = 4.6f * u, cap = StrokeCap.Square)
        drawLine(dark, Offset(cx + a, cy - a), Offset(cx - a, cy + a), strokeWidth = 4.6f * u, cap = StrokeCap.Square)
        drawLine(white, Offset(cx - a, cy - a), Offset(cx + a, cy + a), strokeWidth = 2.6f * u, cap = StrokeCap.Square)
        drawLine(white, Offset(cx + a, cy - a), Offset(cx - a, cy + a), strokeWidth = 2.6f * u, cap = StrokeCap.Square)
        return
    }
    val bars = when (glyph) {
        Glyph.MINIMIZE -> listOf(floatArrayOf(-4.5f, 2f, 9f, 3f))
        Glyph.MAXIMIZE -> listOf(
            floatArrayOf(-4.5f, -4f, 9f, 3f), floatArrayOf(-4.5f, 3f, 9f, 1.4f),
            floatArrayOf(-4.5f, -4f, 1.4f, 8.4f), floatArrayOf(3.1f, -4f, 1.4f, 8.4f)
        )
        else -> listOf(
            floatArrayOf(-2f, -5f, 7f, 2f), floatArrayOf(3.6f, -5f, 1.4f, 6f),
            floatArrayOf(-2f, -5f, 1.4f, 3f), floatArrayOf(2f, -0.4f, 3f, 1.4f),
            floatArrayOf(-5f, -2f, 7f, 2.4f), floatArrayOf(-5f, 3.6f, 7f, 1.4f),
            floatArrayOf(-5f, -2f, 1.4f, 7f), floatArrayOf(0.6f, -2f, 1.4f, 7f)
        )
    }
    for (b in bars) drawRect(dark, Offset(cx + (b[0] - 1f) * u, cy + (b[1] - 1f) * u), Size((b[2] + 2f) * u, (b[3] + 2f) * u))
    for (b in bars) drawRect(white, Offset(cx + b[0] * u, cy + b[1] * u), Size(b[2] * u, b[3] * u))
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
            drawRect(Color.White.copy(alpha = if (active) 0.7f else 0.55f), Offset(l - px / 2f, t - px / 2f), Size(r - l + px, b - t + px), style = Stroke(px))
            drawRect(if (active) Color(0xFF4F6F98) else Color(0xFF8EA2BD), Offset(l + px / 2f, t + px / 2f), Size(r - l - px, b - t - px), style = Stroke(px))
            if (!maximized) {
                val radius = AeroStyle.RADIUS.dp.toPx()
                drawRoundRect(
                    Color.White.copy(alpha = 0.6f), Offset(px * 1.5f, px * 1.5f), Size(size.width - 3f * px, size.height - 3f * px),
                    CornerRadius(radius - px), style = Stroke(px)
                )
                drawRoundRect(
                    if (active) Color(0xFF2A4364) else Color(0xFF7A8DA8), Offset(px / 2f, px / 2f), Size(size.width - px, size.height - px),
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
