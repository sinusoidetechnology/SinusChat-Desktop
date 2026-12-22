package pl.sinusoide.sinuschat.desktop.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.sinusoide.sinuschat.desktop.i18n.DocsStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.security.SafeEngine
import pl.sinusoide.sinuschat.desktop.system.Platform
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.anim.SineRing
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.text.DateFormat
import java.util.Date

private enum class DocKind(val key: String, val icon: String) {
    TERMS("regulamin", "ic_document"),
    PRIVACY("prywatnosc", "ic_shield"),
    DATA("dane", "ic_lock"),
    LICENSE("licencja", "ic_key"),
    AI("modele-ai", "ic_lightbulb")
}

private class Oss(val name: String, val author: String, val license: String, val url: String)

private val OSS = listOf(
    Oss("Compose Multiplatform, Skiko", "JetBrains", "Apache-2.0", "https://github.com/JetBrains/compose-multiplatform"),
    Oss("Kotlin, kotlinx.coroutines, kotlinx.serialization", "JetBrains", "Apache-2.0", "https://kotlinlang.org"),
    Oss("WebRTC", "The WebRTC project authors", "BSD-3-Clause", "https://webrtc.org"),
    Oss("webrtc-java", "Alex Andres", "Apache-2.0", "https://github.com/devopvoid/webrtc-java"),
    Oss("Bouncy Castle", "Legion of the Bouncy Castle", "MIT (Bouncy Castle Licence)", "https://www.bouncycastle.org"),
    Oss("FFmpeg", "FFmpeg developers", "LGPL-2.1", "https://ffmpeg.org"),
    Oss("JavaCV, JavaCPP", "Bytedeco", "Apache-2.0", "https://github.com/bytedeco/javacv"),
    Oss("llama.cpp", "ggml authors", "MIT", "https://github.com/ggml-org/llama.cpp"),
    Oss("JNA", "JNA authors", "Apache-2.0 / LGPL-2.1", "https://github.com/java-native-access/jna"),
    Oss("JmDNS", "JmDNS authors", "Apache-2.0", "https://github.com/jmdns/jmdns"),
    Oss("ZXing", "ZXing authors", "Apache-2.0", "https://github.com/zxing/zxing"),
    Oss("VorbisSPI, JOrbis, Tritonus", "JavaZOOM, JCraft, Tritonus", "LGPL-2.1", "https://www.javazoom.net/vorbisspi/vorbisspi.html"),
    Oss("Roboto", "Google", "Apache-2.0", "https://github.com/googlefonts/roboto-classic"),
    Oss("Material Symbols", "Google", "Apache-2.0", "https://github.com/google/material-design-icons")
)

@Composable
internal fun DocsPage(language: String?) {
    val chat = LocalChatStrings.current
    val ds = remember(chat) { DocsStrings.of(chat) }
    var doc by remember { mutableStateOf<DocKind?>(null) }
    var oss by remember { mutableStateOf(false) }
    val lang = if (language == "pl") "pl" else "en"
    val uri = LocalUriHandler.current
    val current = doc
    when {
        current != null -> DocView(current, lang, ds) { doc = null }
        oss -> OssView(ds) { oss = false }
        else -> {
            Text(
                ds.liveNote, color = SinusColors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 14.dp)
            )
            Card {
                DocKind.entries.forEachIndexed { i, d ->
                    if (i > 0) RowDivider()
                    NavRow(d.icon, SinusColors.primary, title(d, ds), "") { doc = d }
                }
                RowDivider()
                NavRow("ic_code", SinusColors.primary, ds.ossTitle, "") { oss = true }
            }
            Text(
                ds.openSite, color = SinusColors.primary, fontSize = 13.5.sp,
                modifier = Modifier.padding(top = 14.dp, start = 6.dp)
                    .clickable { SafeEngine.openLink("https://sinusoide.pl/dokumentacja.html?lang=$lang") { uri.openUri(it) } }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(6.dp)
            )
        }
    }
}

private fun title(d: DocKind, ds: DocsStrings) = when (d) {
    DocKind.TERMS -> ds.terms
    DocKind.PRIVACY -> ds.privacy
    DocKind.DATA -> ds.data
    DocKind.LICENSE -> ds.license
    DocKind.AI -> ds.ai
}

@Composable
private fun BackRow(label: String, onBack: () -> Unit) {
    Row(
        Modifier.padding(top = 4.dp, bottom = 6.dp).clickable(onClick = onBack).pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SinusIcon("ic_back", SinusColors.primary, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = SinusColors.primary, fontSize = 14.sp)
    }
}

private fun cacheFile(d: DocKind, lang: String): File =
    File(Platform.dataDir(), "docs").apply { mkdirs() }.let { File(it, "${d.key}-$lang.txt") }

private fun fetchDoc(url: String): String? = runCatching {
    val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
        instanceFollowRedirects = true
        useCaches = false
        setRequestProperty("User-Agent", "SinusChat-Desktop")
        setRequestProperty("Cache-Control", "no-cache")
    }
    try {
        if (conn.responseCode != 200) return@runCatching null
        if (!conn.url.protocol.equals("https", ignoreCase = true)) return@runCatching null
        if (conn.contentType.orEmpty().contains("html", ignoreCase = true)) return@runCatching null
        val bytes = conn.inputStream.use { it.readNBytes(400_001) }
        if (bytes.size > 400_000) null else String(bytes, Charsets.UTF_8).takeIf { it.isNotBlank() }
    } finally {
        conn.disconnect()
    }
}.getOrNull()

private sealed interface DocState {
    data object Loading : DocState
    class Shown(val text: String, val fresh: Boolean?, val cachedAt: Long) : DocState
    data object Failed : DocState
}

@Composable
private fun DocView(d: DocKind, lang: String, ds: DocsStrings, onBack: () -> Unit) {
    var state by remember(d, lang) { mutableStateOf<DocState>(DocState.Loading) }
    LaunchedEffect(d, lang) {
        val file = cacheFile(d, lang)
        val cached = withContext(Dispatchers.IO) { runCatching { file.takeIf { it.length() > 0 }?.readText() }.getOrNull() }
        if (cached != null) state = DocState.Shown(cached, null, file.lastModified())
        val fresh = withContext(Dispatchers.IO) { fetchDoc("https://sinusoide.pl/assets/docs/${d.key}-$lang.txt") }
        state = when {
            fresh != null -> {
                if (fresh != cached) withContext(Dispatchers.IO) { runCatching { file.writeText(fresh) } }
                DocState.Shown(fresh, true, System.currentTimeMillis())
            }
            cached != null -> DocState.Shown(cached, false, file.lastModified())
            else -> DocState.Failed
        }
    }
    BackRow(ds.back, onBack)
    Text(title(d, ds), color = SinusColors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
    when (val s = state) {
        DocState.Loading -> {
            Text(ds.loading, color = SinusColors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 6.dp, top = 4.dp))
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                SineRing(null, Modifier.size(44.dp), color = SinusColors.primary)
            }
        }
        DocState.Failed -> Text(ds.failed, color = SinusColors.textSecondary, fontSize = 13.5.sp, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
        is DocState.Shown -> {
            val status = when (s.fresh) {
                null -> ds.checking
                true -> ds.updatedNow
                false -> ds.offline.format(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(s.cachedAt)))
            }
            Text(status, color = SinusColors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 12.dp))
            val accent = SinusColors.primary
            val body = remember(s.text, accent) { render(s.text, accent) }
            Card {
                SelectionContainer {
                    Text(body, color = SinusColors.textPrimary, fontSize = 14.5.sp, lineHeight = 21.sp, modifier = Modifier.padding(18.dp))
                }
            }
        }
    }
}

private fun render(raw: String, accent: androidx.compose.ui.graphics.Color): AnnotatedString = buildAnnotatedString {
    val lines = raw.replace("\r\n", "\n").split('\n')
    var i = 0
    var first = true
    fun gap() { if (!first) append("\n") ; first = false }
    while (i < lines.size) {
        val line = lines[i].trimEnd()
        val next = lines.getOrNull(i + 1)?.trim().orEmpty()
        when {
            line.isBlank() -> {}
            next.length >= 3 && next.all { it == '=' } -> i++
            next.length >= 3 && next.all { it == '-' } -> {
                gap()
                withStyle(ParagraphStyle(lineHeight = 26.sp)) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accent, fontSize = 16.sp)) { append(line.trim()) }
                }
                i++
            }
            line.trimStart().startsWith("! ") -> {
                gap()
                withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 8.sp, restLine = 8.sp))) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(line.trimStart().removePrefix("! ").trim()) }
                }
            }
            line.trimStart().startsWith("- ") -> {
                gap()
                withStyle(ParagraphStyle(textIndent = TextIndent(firstLine = 8.sp, restLine = 22.sp))) {
                    append("•  ")
                    append(line.trimStart().removePrefix("- ").trim())
                }
            }
            else -> {
                gap()
                withStyle(ParagraphStyle()) { append(line.trim()) }
            }
        }
        i++
    }
}

@Composable
private fun OssView(ds: DocsStrings, onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    BackRow(ds.back, onBack)
    Text(ds.ossTitle, color = SinusColors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
    Text(ds.ossDesc, color = SinusColors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 14.dp))
    Card {
        OSS.forEachIndexed { i, o ->
            if (i > 0) RowDivider(16.dp)
            Column(
                Modifier.fillMaxWidth().clickable { SafeEngine.openLink(o.url) { uri.openUri(it) } }
                    .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(o.name, color = SinusColors.textPrimary, fontSize = 15.sp)
                Text("${o.author}  ·  ${o.license}", color = SinusColors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}
