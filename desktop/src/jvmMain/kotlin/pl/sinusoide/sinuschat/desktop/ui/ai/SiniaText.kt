package pl.sinusoide.sinuschat.desktop.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon

internal sealed class Segment {
    class Prose(val text: String) : Segment()
    class Code(val lang: String, val code: String) : Segment()
}

private val FENCE = Regex("""```[ \t]*([A-Za-z0-9_+#-]*)[ \t]*\r?\n(.*?)(```|$)""", RegexOption.DOT_MATCHES_ALL)
private val INLINE = Regex("""\*\*(.+?)\*\*|`([^`\n]+)`|(?<![*\w])\*([^*\n]+)\*(?![*\w])""")
private val NUMBERED = Regex("""^(\d{1,3})[.)]\s+(.*)$""")

internal fun segments(text: String): List<Segment> {
    val out = ArrayList<Segment>()
    var at = 0
    for (m in FENCE.findAll(text)) {
        if (m.range.first > at) text.substring(at, m.range.first).trim('\n').takeIf { it.isNotBlank() }?.let { out += Segment.Prose(it) }
        out += Segment.Code(m.groupValues[1], m.groupValues[2].trimEnd())
        at = m.range.last + 1
    }
    if (at < text.length) text.substring(at).trim('\n').takeIf { it.isNotBlank() }?.let { out += Segment.Prose(it) }
    return out
}

private val MATH = linkedMapOf(
    "\\times" to "×", "\\cdot" to "·", "\\div" to "÷", "\\pm" to "±",
    "\\leq" to "≤", "\\geq" to "≥", "\\le" to "≤", "\\ge" to "≥",
    "\\neq" to "≠", "\\ne" to "≠", "\\approx" to "≈", "\\rightarrow" to "→",
    "\\to" to "→", "\\infty" to "∞", "\\pi" to "π", "\\sqrt" to "√", "\\degree" to "°"
)
private val DISPLAY_MATH = Regex("""\$\$(.+?)\$\$""", RegexOption.DOT_MATCHES_ALL)
private val INLINE_MATH = Regex("""(?<![\w$])\$([^$\n]{1,200}?)\$(?![\w$])""")
private val NUMERIC = Regex("""[\d\s.,+\-*/×·()<>%]+""")
private val PAREN_MATH =Regex("""\\\((.+?)\\\)|\\\[(.+?)\\\]""", RegexOption.DOT_MATCHES_ALL)

private fun latex(s: String): String {
    var r = s
    for ((k, v) in MATH) r = r.replace(k, v)
    r = r.replace(Regex("""\\frac\{([^{}]*)\}\{([^{}]*)\}"""), "$1/$2")
    r = r.replace(Regex("""\\(?:text|mathrm|mathbf|operatorname)\{([^{}]*)\}"""), "$1")
    r = r.replace(Regex("""\^\{([^{}]*)\}"""), "^$1")
    r = r.replace(Regex("""\\[a-zA-Z]+"""), "")
    return r.replace("{", "").replace("}", "")
}

internal fun tidy(text: String): String {
    var r = text
    r = r.replace(DISPLAY_MATH) { latex(it.groupValues[1].trim()) }
    r = r.replace(PAREN_MATH) { latex((it.groupValues[1].ifEmpty { it.groupValues[2] }).trim()) }
    r = r.replace(INLINE_MATH) { m ->
        val inner = m.groupValues[1]
        if (inner.any { it == '\\' || it == '^' || it == '_' || it == '=' } || NUMERIC.matches(inner)) latex(inner) else m.value
    }
    return r
}

internal fun tidyThought(text: String): String =
    text.replace(Regex("""^\s*Thinking Process:\s*""", RegexOption.IGNORE_CASE), "").trim()

internal fun prose(text: String, color: Color, codeBg: Color): AnnotatedString = buildAnnotatedString {
    val lines = tidy(text).lines()
    lines.forEachIndexed { i, raw ->
        var line = raw.trimEnd()
        var heading = false
        when {
            line.startsWith("#") -> {
                heading = true
                line = line.trimStart('#').trim()
            }
            line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> {
                val indent = line.length - line.trimStart().length
                line = " ".repeat(indent) + "•  " + line.trimStart().substring(2)
            }
            else -> NUMBERED.matchEntire(line.trimStart())?.let { line = it.groupValues[1] + ".  " + it.groupValues[2] }
        }
        if (heading) withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.5.sp)) { inline(line, color, codeBg) }
        else inline(line, color, codeBg)
        if (i < lines.lastIndex) append('\n')
    }
}

private fun AnnotatedString.Builder.inline(line: String, color: Color, codeBg: Color) {
    var at = 0
    for (m in INLINE.findAll(line)) {
        if (m.range.first > at) append(line.substring(at, m.range.first))
        when {
            m.groupValues[1].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
            m.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, fontSize = 14.sp)) {
                append(m.groupValues[2])
            }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
        }
        at = m.range.last + 1
    }
    if (at < line.length) append(line.substring(at))
}

@Composable
internal fun RichText(text: String, color: Color, onCopy: (String) -> Unit, copyLabel: String) {
    val parts = remember(text) { segments(text) }
    val codeBg = SinusColors.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (part in parts) {
            when (part) {
                is Segment.Prose -> {
                    val annotated = remember(part.text, color, codeBg) { prose(part.text, color, codeBg) }
                    Text(annotated, color = color, fontSize = 15.sp, lineHeight = 21.sp)
                }
                is Segment.Code -> CodeBox(part.lang, part.code, copyLabel) { onCopy(part.code) }
            }
        }
    }
}

@Composable
internal fun CodeBox(lang: String, code: String, copyLabel: String, onCopy: () -> Unit) {
    val shape = RoundedCornerShape(SinusColors.radius(10.dp))
    Column(Modifier.fillMaxWidth().clip(shape).background(SinusColors.background)) {
        Row(
            Modifier.fillMaxWidth().background(SinusColors.surfaceHigh).padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(lang.ifEmpty { "text" }, color = SinusColors.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCopy).pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SinusIcon("ic_copy", SinusColors.textSecondary, Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(copyLabel, color = SinusColors.textSecondary, fontSize = 12.sp)
            }
        }
        SelectionContainer {
            Text(
                code, color = SinusColors.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp,
                softWrap = false,
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(12.dp)
            )
        }
    }
}
