package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import pl.sinusoide.sinuschat.desktop.chat.ChatEvent
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.chat.MediaStore
import pl.sinusoide.sinuschat.desktop.chat.MediaVault
import pl.sinusoide.sinuschat.desktop.i18n.DetailStrings
import pl.sinusoide.sinuschat.desktop.i18n.FileStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalMediaStrings
import pl.sinusoide.sinuschat.desktop.ui.IconAction
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.anim.SineLoader
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.LinkFrame
import pl.sinusoide.sinuschat.util.CodeHighlighter
import pl.sinusoide.sinuschat.util.CodeSnippets

internal class CodePage(
    val title: String,
    val subtitle: String,
    val text: String,
    val syntax: CodeHighlighter.Syntax?,
    val cut: Boolean = false,
    val onSave: (() -> Unit)? = null
)

internal val LocalCodeOpener = staticCompositionLocalOf<(CodePage) -> Unit> { {} }

internal object CodeText {

    const val INLINE_LINES = 18
    private const val INLINE_CHARS = 240
    private const val PAGE_LINES = 4000
    private const val PAGE_CHARS = 2000
    private const val PAGE_BYTES = 512 * 1024
    const val MAX_FILE = 16L * 1024 * 1024

    private val ADB = Regex("""^(\$\s+|>\s*|PS[^>]*>\s*)?(sudo\s+)?(\.[\\/])?(adb|fastboot)(\.exe)?\s+\S""", RegexOption.IGNORE_CASE)

    class Shown(val lines: List<AnnotatedString>, val cut: Boolean) {
        val joined: AnnotatedString by lazy {
            AnnotatedString.Builder().apply {
                lines.forEachIndexed { i, line ->
                    if (i > 0) append('\n')
                    append(line)
                }
            }.toAnnotatedString()
        }
    }

    class Source(val text: String, val cut: Boolean)

    fun background(dark: Boolean) = if (dark) Color(0xFF0F1620) else Color(0xFFF6F8FA)
    fun ink(dark: Boolean) = if (dark) Color(0xFFD6DEEB) else Color(0xFF1F2328)
    fun dim(dark: Boolean) = if (dark) Color(0xFF7A8794) else Color(0xFF6E7781)

    private fun color(kind: CodeHighlighter.Kind, dark: Boolean): Color = when (kind) {
        CodeHighlighter.Kind.KEYWORD -> if (dark) Color(0xFFC792EA) else Color(0xFFCF222E)
        CodeHighlighter.Kind.STRING -> if (dark) Color(0xFFC3E88D) else Color(0xFF0A3069)
        CodeHighlighter.Kind.NUMBER -> if (dark) Color(0xFFF78C6C) else Color(0xFF0550AE)
        CodeHighlighter.Kind.COMMENT -> if (dark) Color(0xFF6E7F8F) else Color(0xFF6E7781)
        CodeHighlighter.Kind.FUNCTION -> if (dark) Color(0xFF82AAFF) else Color(0xFF8250DF)
        CodeHighlighter.Kind.TYPE -> if (dark) Color(0xFFFFCB6B) else Color(0xFF953800)
        CodeHighlighter.Kind.ANNOTATION -> if (dark) Color(0xFF89DDFF) else Color(0xFF0550AE)
        CodeHighlighter.Kind.TAG -> if (dark) Color(0xFFF07178) else Color(0xFF116329)
        CodeHighlighter.Kind.ATTR -> if (dark) Color(0xFFFFCB6B) else Color(0xFF0550AE)
        CodeHighlighter.Kind.KEY -> if (dark) Color(0xFF82AAFF) else Color(0xFF0550AE)
        CodeHighlighter.Kind.ADDED -> if (dark) Color(0xFF7EE787) else Color(0xFF116329)
        CodeHighlighter.Kind.REMOVED -> if (dark) Color(0xFFFF7B72) else Color(0xFFCF222E)
    }

    private fun linesOf(source: String): List<String> =
        source.replace("\r\n", "\n").replace('\r', '\n').split('\n').let { if (it.size > 1 && it.last().isEmpty()) it.dropLast(1) else it }

    fun count(source: String): Int = linesOf(source).size

    fun highlight(source: String, syntax: CodeHighlighter.Syntax?, inline: Boolean, dark: Boolean): Shown {
        val all = linesOf(source)
        val maxChars = if (inline) INLINE_CHARS else PAGE_CHARS
        val shown = all.take(if (inline) INLINE_LINES else PAGE_LINES).map { line ->
            val t = line.replace("\t", "    ")
            if (t.length > maxChars) t.take(maxChars) + "…" else t
        }
        val text = shown.joinToString("\n")
        val tokens = syntax?.let { runCatching { CodeHighlighter.tokenize(text, it) }.getOrNull() }.orEmpty()
        val spans = tokens.mapNotNull { t ->
            val from = t.start.coerceIn(0, text.length)
            val to = t.end.coerceIn(from, text.length)
            if (to <= from) null
            else AnnotatedString.Range(
                SpanStyle(color = color(t.kind, dark), fontStyle = if (t.kind == CodeHighlighter.Kind.COMMENT) FontStyle.Italic else null), from, to
            )
        }
        val whole = AnnotatedString(text, spans)
        val lines = ArrayList<AnnotatedString>(shown.size)
        var at = 0
        for (line in shown) {
            lines += whole.subSequence(at, at + line.length)
            at += line.length + 1
        }
        return Shown(lines, all.size > shown.size)
    }

    fun decode(bytes: ByteArray): Source? {
        if (bytes.take(8192).any { it == 0.toByte() }) return null
        val head = if (bytes.size > PAGE_BYTES) bytes.copyOf(PAGE_BYTES) else bytes
        return Source(head.toString(Charsets.UTF_8).removePrefix("﻿"), bytes.size > PAGE_BYTES)
    }

    private fun isAdb(text: String): Boolean {
        val commands = text.lineSequence().take(400).map { it.trim() }.filter { t ->
            t.isNotEmpty() && !t.startsWith("#") && !t.startsWith("::") && !t.startsWith("//") &&
                !t.startsWith("rem ", ignoreCase = true) && !t.startsWith("@echo", ignoreCase = true)
        }.toList()
        val adb = commands.count { ADB.containsMatchIn(it) }
        return adb > 0 && adb * 2 >= commands.size
    }

    fun icon(lang: CodeHighlighter.Lang?, text: String): String {
        val name = lang?.name
        val shell = name == null || name.isEmpty() || name == "Shell" || name == "PowerShell" || name == "Batch"
        if (shell && isAdb(text)) return "ic_adb"
        return when (name) {
            "HTML" -> "ic_html"
            "JavaScript" -> "ic_js"
            "CSS", "SCSS" -> "ic_css"
            "PHP" -> "ic_php"
            "JSON" -> "ic_json"
            "SQL" -> "ic_sql"
            "XML" -> "ic_xml"
            "Shell", "PowerShell", "Batch" -> "ic_terminal"
            else -> "ic_code"
        }
    }

    fun copy(store: ChatStore, text: String, s: DetailStrings) {
        runCatching {
            java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
            store.emit(ChatEvent.Info(s.copied))
        }
    }
}

private val codeStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)

@Composable
private fun CodeCard(
    label: String,
    icon: String,
    shown: CodeText.Shown,
    footer: String?,
    copyLabel: String,
    width: Dp,
    onCopy: () -> Unit,
    onOpen: () -> Unit
) {
    val dark = SinusColors.palette.dark
    val dim = CodeText.dim(dark)
    Column(
        Modifier.width(width).clip(RoundedCornerShape(SinusColors.radius(12.dp))).background(CodeText.background(dark))
            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SinusIcon(icon, dim, Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = dim, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onCopy).pointerHoverIcon(PointerIcon.Hand),
                contentAlignment = Alignment.Center
            ) {
                SinusIcon("ic_copy", dim, Modifier.size(16.dp), copyLabel)
            }
        }
        Box(
            Modifier.padding(top = 2.dp).fillMaxWidth().pointerHoverIcon(PointerIcon.Hand)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onOpen)
                .horizontalScroll(rememberScrollState())
        ) {
            Text(
                shown.joined, color = CodeText.ink(dark), style = codeStyle, softWrap = false,
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp, end = 8.dp)
            )
        }
        if (footer != null) {
            Text(
                footer, color = SinusColors.primary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onOpen)
                    .pointerHoverIcon(PointerIcon.Hand).padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
internal fun rememberSnippets(m: ChatMessage, text: String): List<CodeSnippets.Segment>? =
    remember(m.id, text) { runCatching { CodeSnippets.segments(text) }.getOrNull() }

@Composable
internal fun SnippetList(store: ChatStore, segments: List<CodeSnippets.Segment>, width: Dp, plain: @Composable (String) -> Unit) {
    val chat = LocalChatStrings.current
    val s = remember(chat) { DetailStrings.of(chat) }
    val open = LocalCodeOpener.current
    val dark = SinusColors.palette.dark
    Column(Modifier.padding(start = 3.dp, end = 3.dp, bottom = 3.dp)) {
        segments.forEachIndexed { i, seg ->
            if (i > 0) Spacer(Modifier.height(6.dp))
            if (!seg.code) {
                plain(seg.text)
                return@forEachIndexed
            }
            val lang = seg.lang
            val label = if (lang == null) s.codeGeneric else lang.name.ifEmpty { s.codePlain }
            val syntax = lang?.syntax ?: CodeHighlighter.GENERIC
            val shown = remember(seg.text, dark) { CodeText.highlight(seg.text, syntax, inline = true, dark = dark) }
            val lines = remember(seg.text) { CodeText.count(seg.text) }
            CodeCard(
                label, remember(seg.text) { CodeText.icon(lang, seg.text) }, shown,
                if (shown.cut) "${s.codeShowAll}  ·  ${s.codeLines(lines)}" else null,
                s.codeCopy, width,
                onCopy = { CodeText.copy(store, seg.text, s) },
                onOpen = { open(CodePage(s.codeSnippet, "$label  ·  ${s.codeLines(lines)}", seg.text, syntax)) }
            )
        }
    }
}

internal fun hasCodePreview(m: ChatMessage): Boolean =
    m.kind == ChatMessage.KIND_FILE && !m.viewOnce && m.size in 1..CodeText.MAX_FILE && CodeHighlighter.isCode(m.fileName.orEmpty())

private suspend fun loadBytes(store: ChatStore, m: ChatMessage): MediaStore.Result = withContext(Dispatchers.IO) {
    store.media.vault.read(MediaVault.fileKey(m.id))?.let { return@withContext MediaStore.Result.Bytes(it, "", "") }
    suspendCancellableCoroutine<MediaStore.Result> { cont ->
        store.media.fetch(m.conv, m.id, LinkFrame.MEDIA_FILE, null) { r ->
            if (r is MediaStore.Result.Bytes) {
                store.media.vault.putAsync(MediaVault.fileKey(m.id), r.data, MediaVault.Meta(m.conv, ChatMessage.KIND_FILE))
            }
            if (cont.isActive) cont.resumeWith(Result.success(r))
        }
    }
}

@Composable
internal fun CodeFilePreview(store: ChatStore, m: ChatMessage, expanded: Boolean, width: Dp, onFailed: () -> Unit) {
    val chat = LocalChatStrings.current
    val s = remember(chat) { DetailStrings.of(chat) }
    val open = LocalCodeOpener.current
    val dark = SinusColors.palette.dark
    val name = m.fileName.orEmpty()
    val lang = remember(name) { CodeHighlighter.language(name) }
    var source by remember(m.id) { mutableStateOf<CodeText.Source?>(null) }
    var problem by remember(m.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(m.id, expanded) {
        if (!expanded || source != null) return@LaunchedEffect
        problem = null
        when (val r = loadBytes(store, m)) {
            is MediaStore.Result.Bytes -> {
                source = withContext(Dispatchers.Default) { CodeText.decode(r.data) }
                if (source == null) problem = s.codeNotText
            }
            is MediaStore.Result.Failed -> {
                if (r.error != MediaStore.ERROR_CANCELLED) store.emit(ChatEvent.MediaFailed(r.error))
                onFailed()
            }
            else -> onFailed()
        }
    }
    AnimatedVisibility(
        visible = expanded && (source != null || problem != null),
        enter = expandVertically(tween(240)) + fadeIn(tween(200)),
        exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
    ) {
        Box(Modifier.padding(top = 4.dp)) {
            val src = source
            if (src == null) {
                Text(
                    problem.orEmpty(), color = CodeText.dim(dark), fontSize = 12.sp,
                    modifier = Modifier.width(width).clip(RoundedCornerShape(SinusColors.radius(12.dp))).background(CodeText.background(dark)).padding(12.dp)
                )
            } else {
                val shown = remember(src, dark) { CodeText.highlight(src.text, lang?.syntax, inline = true, dark = dark) }
                val lines = remember(src) { CodeText.count(src.text) }
                val size = MediaActions.formatSize(m.size)
                val label = lang?.name?.ifEmpty { null } ?: s.codePlain
                val length = if (src.cut) size else s.codeLines(lines)
                CodeCard(
                    label, remember(src) { CodeText.icon(lang, src.text) }, shown,
                    if (shown.cut || src.cut) "${s.codeShowFile}  ·  $length" else null,
                    s.codeCopy, width,
                    onCopy = { CodeText.copy(store, src.text, s) },
                    onOpen = {
                        open(CodePage(
                            name, listOf(label, if (src.cut) "" else s.codeLines(lines), size).filter { it.isNotEmpty() }.joinToString("  ·  "),
                            src.text, lang?.syntax, src.cut
                        ) { MediaActions.requestSave(store, m, FileStrings.of(chat)) })
                    }
                )
            }
        }
    }
}

@Composable
internal fun CodeViewer(store: ChatStore, page: CodePage, onClose: () -> Unit) {
    val chat = LocalChatStrings.current
    val ms = LocalMediaStrings.current
    val s = remember(chat) { DetailStrings.of(chat) }
    val dark = SinusColors.palette.dark
    val ink = CodeText.ink(dark)
    val dim = CodeText.dim(dark)
    val shown by produceState<CodeText.Shown?>(null, page, dark) {
        value = withContext(Dispatchers.Default) { CodeText.highlight(page.text, page.syntax, inline = false, dark = dark) }
    }
    Column(
        Modifier.fillMaxSize().background(CodeText.background(dark))
            .clickable(remember { MutableInteractionSource() }, null) {}
    ) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction("ic_back", ms.close, ink, Modifier.size(44.dp), onClick = onClose)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(page.title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                Text(page.subtitle, color = dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            page.onSave?.let { save -> IconAction("ic_download", ms.save, ink, Modifier.size(44.dp), onClick = save) }
            IconAction("ic_copy", s.codeCopy, ink, Modifier.size(44.dp)) { CodeText.copy(store, page.text, s) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (dark) Color(0x22FFFFFF) else Color(0x1F000000)))
        val lines = shown
        if (lines == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SineLoader(SinusColors.primary, Modifier.size(40.dp)) }
            return@Column
        }
        if (page.cut || lines.cut) {
            Text(s.codeTruncated, color = dim, fontSize = 12.5.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
        }
        val style = codeStyle.copy(fontSize = 13.sp, lineHeight = 19.sp)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val charWidth = remember(density) { with(density) { measurer.measure("0".repeat(20), style).size.width.toDp() } / 20 }
        val longest = remember(lines) { lines.lines.maxOfOrNull { it.length } ?: 0 }
        val numbers = charWidth * lines.lines.size.toString().length + 2.dp
        val list = rememberLazyListState()
        val sideways = rememberScrollState()
        Box(Modifier.fillMaxSize()) {
            SelectionContainer {
                Box(Modifier.fillMaxSize().horizontalScroll(sideways)) {
                    LazyColumn(state = list, modifier = Modifier.fillMaxHeight().padding(vertical = 10.dp)) {
                        items(lines.lines.size) { i ->
                            Row(Modifier.width(numbers + charWidth * (longest + 4) + 46.dp)) {
                                DisableSelection {
                                    Text(
                                        "${i + 1}", color = dim, style = style, textAlign = TextAlign.End, maxLines = 1, softWrap = false,
                                        modifier = Modifier.padding(start = 12.dp, end = 14.dp).width(numbers)
                                    )
                                }
                                Text(lines.lines[i], color = ink, style = style, softWrap = false, maxLines = 1)
                            }
                        }
                    }
                }
            }
            val bars = defaultScrollbarStyle().copy(unhoverColor = dim.copy(alpha = 0.35f), hoverColor = dim.copy(alpha = 0.7f))
            VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight(), style = bars)
            HorizontalScrollbar(rememberScrollbarAdapter(sideways), Modifier.align(Alignment.BottomCenter).fillMaxWidth(), style = bars)
        }
    }
}
