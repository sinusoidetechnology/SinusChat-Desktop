package pl.sinusoide.sinuschat.desktop.ui.aero

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.Themes
import pl.sinusoide.sinuschat.desktop.ui.icons.VectorIcons

object Aero {
    val on: Boolean get() = SinusColors.palette.key == Themes.RETRO

    fun iconColor(name: String): Color? = when {
        name.startsWith("ic_search") -> Color(0xFF2F86E0)
        name.startsWith("ic_settings") || name.startsWith("ic_tune") -> Color(0xFF8AA3BF)
        name.startsWith("ic_sinia") -> Color(0xFFF5B82E)
        name.startsWith("ic_call") || name.startsWith("ic_phone") -> Color(0xFF3DB14B)
        name.startsWith("ic_video") || name.startsWith("ic_camera") -> Color(0xFF4A9BEA)
        name.startsWith("ic_pin") -> Color(0xFFE5583F)
        name.startsWith("ic_attach") || name.startsWith("ic_clip") -> Color(0xFFB7C4D3)
        name.startsWith("ic_mic") -> Color(0xFFC9D3DE)
        name.startsWith("ic_send") -> Color(0xFF3FA9F5)
        name.startsWith("ic_emoji") || name.startsWith("ic_mood") -> Color(0xFFF5C02E)
        name.startsWith("ic_more") || name.startsWith("ic_menu") -> Color(0xFFD5DEE8)
        name.startsWith("ic_group") || name.startsWith("ic_person") || name.startsWith("ic_people") -> Color(0xFF4FA3E8)
        name.startsWith("ic_lock") || name.startsWith("ic_shield") -> Color(0xFFF2B233)
        name.startsWith("ic_notif") || name.startsWith("ic_bell") -> Color(0xFFF5C02E)
        name.startsWith("ic_delete") || name.startsWith("ic_trash") -> Color(0xFF9FB0C2)
        name.startsWith("ic_download") || name.startsWith("ic_upload") -> Color(0xFF3DB14B)
        name.startsWith("ic_info") || name.startsWith("ic_help") -> Color(0xFF2F86E0)
        name.startsWith("ic_back") || name.startsWith("ic_arrow") -> Color(0xFF3FA9F5)
        name.startsWith("ic_close") -> Color(0xFFD5DEE8)
        else -> null
    }

    fun isNeutral(c: Color): Boolean =
        c == SinusColors.textSecondary || c == SinusColors.text || c == SinusColors.textPrimary || c == SinusColors.textMuted || c == Color.White
}

@Composable
fun AeroIcon(name: String, base: Color, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val painter = rememberVectorPainter(VectorIcons.vector(name))
    Canvas(if (contentDescription != null) modifier.semantics { this.contentDescription = contentDescription } else modifier) {
        val s = size
        val u = s.minDimension / 24f
        val dark = lerp(base, Color(0xFF00102A), 0.62f)
        translate(0f, 1.1f * u) {
            with(painter) { draw(s, alpha = 0.40f, colorFilter = ColorFilter.tint(Color(0xFF000A1C))) }
        }
        val o = 0.75f * u
        for ((dx, dy) in listOf(-o to 0f, o to 0f, 0f to -o, 0f to o, -o to -o, o to o, -o to o, o to -o)) {
            translate(dx, dy) { with(painter) { draw(s, colorFilter = ColorFilter.tint(dark)) } }
        }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, s), Paint())
            with(painter) { draw(s, colorFilter = ColorFilter.tint(Color.White)) }
            drawRect(
                Brush.verticalGradient(
                    0f to lerp(base, Color.White, 0.55f), 0.5f to base, 1f to lerp(base, Color.Black, 0.22f)
                ),
                blendMode = BlendMode.SrcIn
            )
            drawRect(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.75f), 1f to Color.White.copy(alpha = 0.12f), endY = s.height * 0.48f),
                size = Size(s.width, s.height * 0.48f),
                blendMode = BlendMode.SrcAtop
            )
            canvas.restore()
        }
    }
}

fun DrawScope.aeroHighlight(selected: Boolean, hovered: Boolean, radius: Float) {
    if (!selected && !hovered) return
    val px = 1.dp.toPx()
    val cr = CornerRadius(radius)
    val top = if (selected) Color(0x8C61B6F7) else Color(0x3DFFFFFF)
    val bottom = if (selected) Color(0x66287FD2) else Color(0x1AFFFFFF)
    drawRoundRect(Brush.verticalGradient(0f to top, 1f to bottom), cornerRadius = cr)
    drawRoundRect(
        Brush.verticalGradient(0f to Color.White.copy(alpha = if (selected) 0.35f else 0.22f), 1f to Color.White.copy(alpha = 0f), endY = size.height * 0.5f),
        size = Size(size.width, size.height * 0.5f), cornerRadius = cr
    )
    drawRoundRect(
        Color.White.copy(alpha = if (selected) 0.45f else 0.28f), Offset(px * 1.5f, px * 1.5f),
        Size(size.width - 3f * px, size.height - 3f * px), CornerRadius(radius - px), style = Stroke(px)
    )
    drawRoundRect(
        if (selected) Color(0xE67CC8FF) else Color(0x80BFE3FF), Offset(px / 2f, px / 2f),
        Size(size.width - px, size.height - px), cr, style = Stroke(px)
    )
}

fun Modifier.aeroGloss(shape: Shape, tinted: Boolean): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    val px = 1.dp.toPx()
    clipPath(path) {
        val h = minOf(size.height * 0.5f, 26.dp.toPx())
        drawRect(
            Brush.verticalGradient(0f to Color.White.copy(alpha = if (tinted) 0.34f else 0.26f), 1f to Color.White.copy(alpha = 0.04f), endY = h),
            size = Size(size.width, h)
        )
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0x1A001030), startY = size.height * 0.5f, endY = size.height),
            topLeft = Offset(0f, size.height * 0.5f), size = Size(size.width, size.height * 0.5f)
        )
    }
    drawPath(path, Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 1f to Color.White.copy(alpha = 0.12f)), style = Stroke(px * 2f))
}

fun DrawScope.aeroOrb(base: Color, pressed: Boolean, hovered: Boolean) {
    val r = size.minDimension / 2f
    val c = Offset(size.width / 2f, size.height / 2f)
    val px = 1.dp.toPx()
    val top = lerp(base, Color.White, if (hovered) 0.72f else 0.62f)
    val mid = if (pressed) lerp(base, Color.Black, 0.25f) else base
    val low = lerp(base, Color.Black, if (pressed) 0.55f else 0.42f)
    val rim = lerp(base, Color.White, 0.35f)
    drawCircle(Color(0xAA06193A), r, c)
    drawCircle(Brush.verticalGradient(0f to top, 0.48f to mid, 0.52f to low, 1f to rim, startY = c.y - r, endY = c.y + r), r - px, c)
    drawCircle(
        Brush.radialGradient(0f to rim.copy(alpha = if (hovered) 1f else 0.85f), 1f to rim.copy(alpha = 0f), center = Offset(c.x, c.y + r), radius = r * 0.95f),
        r - px, c
    )
    scale(1f, 0.55f, Offset(c.x, c.y - r * 0.45f)) {
        drawCircle(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.78f), 1f to Color.White.copy(alpha = 0.08f), startY = c.y - r * 1.25f, endY = c.y + r * 0.2f),
            r * 0.8f, Offset(c.x, c.y - r * 0.45f)
        )
    }
    drawCircle(Color.White.copy(alpha = 0.85f), r - px * 1.5f, c, style = Stroke(px))
}

object AeroKitDraw {
    fun DrawScope.highlight(selected: Boolean, hovered: Boolean, radius: Float) = aeroHighlight(selected, hovered, radius)
    fun DrawScope.orb(base: Color, pressed: Boolean, hovered: Boolean) = aeroOrb(base, pressed, hovered)
}
