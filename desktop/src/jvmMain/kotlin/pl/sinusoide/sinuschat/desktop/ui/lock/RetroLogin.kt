package pl.sinusoide.sinuschat.desktop.ui.lock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sinusoide.sinuschat.desktop.appIcon
import pl.sinusoide.sinuschat.desktop.ui.chat.AvatarColors
import pl.sinusoide.sinuschat.desktop.ui.chat.ChatFormat
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

data class PinUser(val name: String, val color: String?, val image: ImageBitmap?)

private val lift = TextStyle(shadow = Shadow(Color(0xA0001030), Offset(0f, 1f), 5f))
private val errorText = Color(0xFFFFE08A)

@Composable
internal fun RetroLogin(
    user: PinUser?,
    tileIcon: String,
    title: String,
    status: String,
    placeholder: String,
    pinLength: Int,
    showDots: Boolean,
    message: String,
    error: Boolean,
    shake: Int,
    canSubmit: Boolean,
    active: Boolean,
    success: Boolean,
    welcome: String?,
    danger: Boolean,
    autoLabel: String?,
    autoChecked: Boolean,
    helloLabel: String?,
    cancelLabel: String?,
    onAutoToggle: () -> Unit,
    onFieldClick: () -> Unit,
    onNext: () -> Unit,
    onHello: () -> Unit,
    onCancel: () -> Unit
) {
    val icon = remember { appIcon() }
    val offset = remember { Animatable(0f) }
    LaunchedEffect(shake) {
        if (shake == 0) return@LaunchedEffect
        for (x in listOf(10f, -9f, 7f, -5f, 3f, 0f)) offset.animateTo(x, tween(45))
    }
    val welcoming = success && welcome != null
    Box(Modifier.fillMaxSize()) {
        LogonBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 28.dp, bottom = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                Modifier.graphicsLayer { translationX = offset.value.dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserTile(user, tileIcon, danger)
                Text(
                    title, color = Color.White, fontSize = 25.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = lift,
                    modifier = Modifier.widthIn(max = 520.dp).padding(top = 14.dp)
                )
                if (welcoming) {
                    Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Spinner()
                        Spacer(Modifier.width(12.dp))
                        Text(welcome.orEmpty(), color = Color.White, fontSize = 22.sp, style = lift)
                    }
                } else {
                    Text(
                        status, color = Color.White.copy(alpha = 0.88f), fontSize = 14.sp, textAlign = TextAlign.Center, style = lift,
                        modifier = Modifier.widthIn(max = 480.dp).padding(top = 3.dp, start = 12.dp, end = 12.dp)
                    )
                    if (active) {
                        Row(Modifier.padding(top = 16.dp, start = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                            Field(pinLength, showDots, placeholder, onFieldClick)
                            Spacer(Modifier.width(6.dp))
                            GoButton(canSubmit, danger, onNext)
                        }
                    }
                    Text(
                        message, color = if (error) errorText else Color.White.copy(alpha = 0.85f), fontSize = 13.5.sp,
                        fontWeight = if (error) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center, style = lift,
                        modifier = Modifier.widthIn(max = 420.dp).heightIn(min = 20.dp).padding(top = 10.dp)
                    )
                    if (autoLabel != null) {
                        Row(
                            Modifier.padding(top = 4.dp).clip(RoundedCornerShape(3.dp)).clickable(onClick = onAutoToggle)
                                .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CheckBox(autoChecked)
                            Spacer(Modifier.width(8.dp))
                            Text(autoLabel, color = Color.White, fontSize = 13.5.sp, style = lift)
                        }
                    }
                    if (helloLabel != null || cancelLabel != null) {
                        Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (helloLabel != null) GlassButton(helloLabel, "ic_fingerprint", onHello)
                            if (cancelLabel != null) GlassButton(cancelLabel, null, onCancel)
                        }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(icon, null, Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text("SinusChat", color = Color.White.copy(alpha = 0.92f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, style = lift)
        }
    }
}

private class Wave(val amp: Float, val length: Float, val phase: Float, val y: Float, val alpha: Float, val width: Float)

private val ribbon = List(9) { k ->
    Wave(0.085f + k * 0.006f, 1.25f - k * 0.02f, 0.9f + k * 0.16f, 0.60f + k * 0.011f, if (k == 4) 0.55f else 0.10f + 0.03f * (k % 3), if (k == 4) 1.6f else 1f)
} + listOf(
    Wave(0.05f, 0.9f, 2.6f, 0.30f, 0.12f, 1f),
    Wave(0.06f, 0.95f, 2.9f, 0.32f, 0.08f, 1f),
    Wave(0.04f, 1.7f, 0.3f, 0.86f, 0.10f, 1f)
)

private val bokeh = arrayOf(
    floatArrayOf(0.14f, 0.62f, 9f, 0.20f), floatArrayOf(0.22f, 0.55f, 4f, 0.35f), floatArrayOf(0.37f, 0.66f, 16f, 0.10f),
    floatArrayOf(0.58f, 0.58f, 5f, 0.30f), floatArrayOf(0.66f, 0.70f, 12f, 0.12f), floatArrayOf(0.79f, 0.61f, 3f, 0.40f),
    floatArrayOf(0.88f, 0.67f, 8f, 0.18f), floatArrayOf(0.31f, 0.28f, 6f, 0.14f), floatArrayOf(0.72f, 0.33f, 10f, 0.09f)
)

@Composable
private fun LogonBackdrop(modifier: Modifier) {
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val big = max(w, h)
            val paths = ribbon.map { wave ->
                val path = Path()
                var x = -20f
                path.moveTo(x, h * wave.y + h * wave.amp * sin(wave.phase))
                while (x < w + 20f) {
                    x += 6f
                    path.lineTo(x, h * wave.y + h * wave.amp * sin(2f * PI.toFloat() * x / (w * wave.length) + wave.phase))
                }
                wave to path
            }
            val fade = Brush.horizontalGradient(
                0f to Color.White.copy(alpha = 0f), 0.25f to Color.White, 0.75f to Color.White, 1f to Color.White.copy(alpha = 0f),
                startX = 0f, endX = w
            )
            onDrawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(0xFF0A2F62), 0.42f to Color(0xFF1356A3), 0.62f to Color(0xFF1966B8), 1f to Color(0xFF09306A)
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFF7FD0FF).copy(alpha = 0.55f), 0.45f to Color(0xFF3C9BE8).copy(alpha = 0.25f), 1f to Color.Transparent,
                        center = Offset(w * 0.5f, h * 0.6f), radius = big * 0.6f
                    )
                )
                for ((wave, path) in paths) {
                    val base = 1.6f * wave.width
                    drawPath(path, fade, alpha = wave.alpha * 0.18f, style = Stroke(base * 18f, cap = StrokeCap.Round))
                    drawPath(path, fade, alpha = wave.alpha * 0.35f, style = Stroke(base * 6f, cap = StrokeCap.Round))
                    drawPath(path, fade, alpha = wave.alpha, style = Stroke(base, cap = StrokeCap.Round))
                }
                for (b in bokeh) {
                    val c = Offset(w * b[0], h * b[1])
                    val r = b[2] * big / 1200f * 2f
                    drawCircle(
                        Brush.radialGradient(0f to Color.White.copy(alpha = b[3]), 0.7f to Color.White.copy(alpha = b[3] * 0.4f), 1f to Color.White.copy(alpha = 0f), center = c, radius = r),
                        r, c
                    )
                }
                drawRect(
                    Brush.radialGradient(
                        0.55f to Color.Transparent, 1f to Color(0x8A00081C),
                        center = Offset(w * 0.5f, h * 0.55f), radius = big * 0.78f
                    )
                )
            }
        }
    )
}

@Composable
private fun UserTile(user: PinUser?, tileIcon: String, danger: Boolean) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier.size(132.dp).shadow(14.dp, shape, ambientColor = Color(0xFF000814), spotColor = Color(0xFF000814)).clip(shape)
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.62f), 0.46f to Color.White.copy(alpha = 0.34f),
                        0.5f to Color.White.copy(alpha = 0.18f), 1f to Color.White.copy(alpha = 0.32f)
                    )
                )
                val px = 1.dp.toPx()
                val r = 9.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(px / 2f, px / 2f), Size(size.width - px, size.height - px), CornerRadius(r), style = Stroke(px))
                drawRoundRect(Color(0x55002050), Offset(px * 1.5f, px * 1.5f), Size(size.width - 3f * px, size.height - 3f * px), CornerRadius(r - px), style = Stroke(px))
            },
        contentAlignment = Alignment.Center
    ) {
        val inner = RoundedCornerShape(4.dp)
        Box(
            Modifier.size(100.dp).clip(inner).border(1.dp, Color.White.copy(alpha = 0.85f), inner),
            contentAlignment = Alignment.Center
        ) {
            when {
                user?.image != null -> Image(user.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                user != null -> {
                    val (light, dark) = remember(user.color) { AvatarColors.shades(ChatFormat.color(user.color)) }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(light, dark))), contentAlignment = Alignment.Center) {
                        Text(AvatarColors.initialOf(user.name), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.SemiBold, style = lift)
                    }
                }
                else -> {
                    val colors = if (danger) listOf(Color(0xFFF08A6E), Color(0xFFC53B22), Color(0xFF8E1E0E)) else listOf(Color(0xFF8FD0FA), Color(0xFF2F86D8), Color(0xFF15519E))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)), contentAlignment = Alignment.Center) {
                        SinusIcon(tileIcon, Color.White, Modifier.size(54.dp))
                    }
                }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to Color.White.copy(alpha = 0.28f), 0.45f to Color.White.copy(alpha = 0.06f), 0.46f to Color.Transparent)
                )
            )
        }
    }
}

@Composable
private fun Field(length: Int, showDots: Boolean, placeholder: String, onClick: () -> Unit) {
    val blink = rememberInfiniteTransition()
    val caret by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(530), RepeatMode.Reverse))
    val shape = RoundedCornerShape(3.dp)
    Row(
        Modifier.width(236.dp).height(28.dp).clip(shape).background(Color.White)
            .drawBehind {
                drawRect(Brush.verticalGradient(0f to Color(0x30000000), 1f to Color.Transparent, endY = 4.dp.toPx()), size = Size(size.width, 4.dp.toPx()))
            }
            .border(1.dp, Color(0xFF2C4A72), shape)
            .clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Text).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bar: @Composable () -> Unit = {
            Box(Modifier.width(1.dp).fillMaxHeight(0.6f).graphicsLayer { alpha = if (caret > 0.5f) 1f else 0f }.background(Color(0xFF10203A)))
        }
        if (showDots && length > 0) {
            Text("●".repeat(length), color = Color(0xFF10203A), fontSize = 11.sp, letterSpacing = 2.sp, maxLines = 1, modifier = Modifier.padding(end = 2.dp))
            bar()
        } else {
            bar()
            if (length == 0) Text(placeholder, color = Color(0xFF8C97A6), fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(start = 2.dp))
        }
    }
}

@Composable
private fun GoButton(enabled: Boolean, danger: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    Canvas(
        Modifier.size(30.dp).graphicsLayer { alpha = if (enabled) 1f else 0.6f }
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
    ) {
        val c = center
        val r = size.minDimension / 2f
        val px = 1.dp.toPx()
        val colors = when {
            danger -> listOf(Color(0xFFFFB49E), Color(0xFFE2572F), Color(0xFFA9250C), Color(0xFFE86A3E))
            pressed -> listOf(Color(0xFF8CC4F0), Color(0xFF1F6FC0), Color(0xFF0E3F80), Color(0xFF2C7FD0))
            else -> listOf(Color(0xFFB3E2FF), Color(0xFF3896E6), Color(0xFF15589F), Color(0xFF4FB8F6))
        }
        drawCircle(Color(0xAA0A1E3C), r, c)
        drawCircle(
            Brush.verticalGradient(0f to colors[0], 0.48f to colors[1], 0.52f to colors[2], 1f to colors[3], startY = c.y - r, endY = c.y + r),
            r - px, c
        )
        drawCircle(
            Brush.radialGradient(0f to colors[3].copy(alpha = 0.9f), 1f to colors[3].copy(alpha = 0f), center = Offset(c.x, c.y + r), radius = r * 0.9f),
            r - px, c
        )
        scale(1f, 0.55f, Offset(c.x, c.y - r * 0.45f)) {
            drawCircle(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.75f), 1f to Color.White.copy(alpha = 0.1f), startY = c.y - r * 1.2f, endY = c.y + r * 0.2f),
                r * 0.78f, Offset(c.x, c.y - r * 0.45f)
            )
        }
        if (hovered && enabled && !pressed) drawCircle(Color.White.copy(alpha = 0.18f), r - px, c)
        drawCircle(Color.White.copy(alpha = 0.9f), r - px * 1.5f, c, style = Stroke(px))
        val a = r * 0.36f
        val shadow = Color(0x66001030)
        for ((color, dy) in listOf(shadow to px, Color.White to 0f)) {
            drawLine(color, Offset(c.x - a, c.y + dy), Offset(c.x + a * 0.9f, c.y + dy), 2.6f * px, StrokeCap.Round)
            drawLine(color, Offset(c.x + a * 0.95f, c.y + dy), Offset(c.x + a * 0.05f, c.y - a * 0.85f + dy), 2.6f * px, StrokeCap.Round)
            drawLine(color, Offset(c.x + a * 0.95f, c.y + dy), Offset(c.x + a * 0.05f, c.y + a * 0.85f + dy), 2.6f * px, StrokeCap.Round)
        }
    }
}

@Composable
private fun GlassButton(label: String, icon: String?, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(3.dp)
    Row(
        Modifier.height(30.dp).widthIn(min = 118.dp).clip(shape)
            .drawBehind {
                val k = when {
                    pressed -> 0.55f
                    hovered -> 1.45f
                    else -> 1f
                }
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.40f * k), 0.48f to Color.White.copy(alpha = 0.18f * k),
                        0.5f to Color.White.copy(alpha = 0.06f * k), 1f to Color.White.copy(alpha = 0.20f * k)
                    )
                )
                if (hovered) {
                    drawCircle(
                        Brush.radialGradient(0f to Color(0xFF9FE0FF).copy(alpha = 0.55f), 1f to Color.Transparent, center = Offset(size.width / 2f, size.height), radius = size.width * 0.55f),
                        size.width * 0.55f, Offset(size.width / 2f, size.height)
                    )
                }
                val px = 1.dp.toPx()
                val r = 3.dp.toPx()
                drawRoundRect(Color(0x99001A3C), Offset(px / 2f, px / 2f), Size(size.width - px, size.height - px), CornerRadius(r), style = Stroke(px))
                drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(px * 1.5f, px * 1.5f), Size(size.width - 3f * px, size.height - 3f * px), CornerRadius(r - px), style = Stroke(px))
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            SinusIcon(icon, Color.White, Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(label, color = Color.White, fontSize = 14.sp, style = lift)
    }
}

@Composable
private fun CheckBox(checked: Boolean) {
    Canvas(Modifier.size(15.dp)) {
        val px = 1.dp.toPx()
        drawRect(Color(0xFF8E8F8F))
        drawRect(Brush.verticalGradient(listOf(Color(0xFFDCDCDC), Color.White)), Offset(px, px), Size(size.width - 2f * px, size.height - 2f * px))
        drawRect(Brush.verticalGradient(listOf(Color(0xFFE6E6E6), Color(0xFFF8F8F8))), Offset(3f * px, 3f * px), Size(size.width - 6f * px, size.height - 6f * px))
        if (checked) {
            val path = Path().apply {
                moveTo(size.width * 0.2f, size.height * 0.52f)
                lineTo(size.width * 0.42f, size.height * 0.74f)
                lineTo(size.width * 0.8f, size.height * 0.24f)
            }
            drawPath(path, Color(0xFF4A5F97), style = Stroke(2.2f * px, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun Spinner() {
    val spin = rememberInfiniteTransition()
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)))
    Canvas(Modifier.size(26.dp)) {
        val r = size.minDimension / 2f - 2.dp.toPx()
        rotate(angle) {
            for (i in 0 until 12) {
                val a = (i / 12f) * 2f * PI.toFloat()
                val p = Offset(center.x + r * kotlin.math.cos(a), center.y + r * sin(a))
                drawCircle(Color.White.copy(alpha = 0.15f + 0.85f * (i / 11f)), 2.2.dp.toPx() * (0.6f + 0.4f * i / 11f), p)
            }
        }
    }
}
