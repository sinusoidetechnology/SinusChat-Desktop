package pl.sinusoide.sinuschat.desktop.ui.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.sinusoide.sinuschat.desktop.ai.AiArtifacts
import pl.sinusoide.sinuschat.desktop.ai.AiCatalog
import pl.sinusoide.sinuschat.desktop.ai.AiChat
import pl.sinusoide.sinuschat.desktop.ai.AiFamily
import pl.sinusoide.sinuschat.desktop.ai.AiFileState
import pl.sinusoide.sinuschat.desktop.ai.AiLoad
import pl.sinusoide.sinuschat.desktop.ai.AiMessage
import pl.sinusoide.sinuschat.desktop.ai.AiModel
import pl.sinusoide.sinuschat.desktop.ai.AiNotice
import pl.sinusoide.sinuschat.desktop.ai.AiStore
import pl.sinusoide.sinuschat.desktop.ai.AiSystem
import pl.sinusoide.sinuschat.desktop.chat.Downloads
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.SiniaStrings
import pl.sinusoide.sinuschat.desktop.ui.IconAction
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.anim.Anim
import pl.sinusoide.sinuschat.desktop.ui.anim.Reveal
import pl.sinusoide.sinuschat.desktop.ui.anim.rememberLast
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.desktop.ui.settings.ConfirmDialog
import pl.sinusoide.sinuschat.desktop.ui.settings.Pill
import pl.sinusoide.sinuschat.desktop.ui.settings.SectionTitle
import pl.sinusoide.sinuschat.desktop.ui.settings.SwitchRow
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private enum class Page { CHAT, MODELS, HISTORY }

private class Toast(val text: String, val file: File? = null)

@Composable
fun SiniaPane(ai: AiStore, locale: Locale, onClose: () -> Unit) {
    val chatStrings = LocalChatStrings.current
    val s = remember(chatStrings) { SiniaStrings.of(chatStrings) }
    val files by ai.files.collectAsState()
    val prefs by ai.prefs.collectAsState()
    val load by ai.load.collectAsState()
    val generating by ai.generating.collectAsState()
    val selected = AiCatalog.model(prefs.modelId)?.takeIf { files[it.id] is AiFileState.Ready }
    var page by remember { mutableStateOf(Page.CHAT) }
    var toast by remember { mutableStateOf<Toast?>(null) }
    val scope = rememberCoroutineScope()

    fun show(t: Toast) {
        toast = t
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(if (toast?.file != null) 6_000 else 3_800)
            toast = null
        }
    }
    LaunchedEffect(Unit) {
        ai.notices.collect { n ->
            val text = when (n) {
                AiNotice.NO_SPACE -> s.noSpace
                AiNotice.BAD_FILE -> s.badFile
                AiNotice.DOWNLOAD_FAILED -> s.downloadFailed
                AiNotice.LOAD_FAILED -> s.loadFailed
                AiNotice.GPU_FALLBACK -> s.gpuFallback
                AiNotice.CUT -> s.cut
                AiNotice.TOO_LONG -> s.tooLong
                AiNotice.REPLY_FAILED -> s.failed
                AiNotice.UNSUPPORTED -> s.unsupported
                AiNotice.SAVED -> s.saved
                AiNotice.SAVE_FAILED -> s.saveFailed
            }
            show(Toast(text))
        }
    }
    LaunchedEffect(selected?.id) { if (selected != null) ai.preload() }

    val shownPage = if (selected == null && page == Page.CHAT) Page.MODELS else page

    fun copy(text: String) {
        runCatching {
            java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
        }
        show(Toast(s.copied))
    }

    fun save(a: AiArtifacts.Artifact) {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching { Downloads.reserve(a.name).also { AiArtifacts.write(a, it) } }.getOrNull()
            }
            show(if (file != null) Toast(s.saved, file) else Toast(s.saveFailed))
        }
    }

    Column(Modifier.fillMaxSize().background(SinusColors.background)) {
        Header(s, selected, load, generating, prefs.thinking, prefs.incognito, shownPage, ai.supported,
            onThinking = { on ->
                ai.setThinking(on)
                show(Toast(if (on) s.thinkOn else s.thinkOff))
            },
            onIncognito = { on ->
                ai.setIncognito(on)
                show(Toast(if (on) s.incognitoOn else s.incognitoOff))
            },
            onNew = { ai.newChat(); page = Page.CHAT },
            onPage = { page = if (page == it) Page.CHAT else it },
            onClose = onClose
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !ai.supported -> Center(s.unsupported, "ic_warning")
                shownPage == Page.MODELS -> ModelsPage(ai, s, locale, files, prefs.modelId, prefs.useGpu, prefs.incognito, load,
                    onUse = { m -> ai.select(m); page = Page.CHAT },
                    onBack = if (selected != null) ({ page = Page.CHAT }) else null
                )
                shownPage == Page.HISTORY -> HistoryPage(ai, s, locale) { id -> ai.openChat(id); page = Page.CHAT }
                selected != null -> ChatPage(ai, s, selected, load, generating, ::copy, ::save)
            }
            val last = rememberLast(toast)
            Reveal(
                visible = toast != null,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp),
                enter = Anim.toastIn,
                exit = Anim.toastOut
            ) {
                last?.let { t ->
                    Row(
                        Modifier.widthIn(max = 520.dp).shadow(6.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                            .background(SinusColors.surfaceHigh).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t.text, color = SinusColors.textPrimary, fontSize = 13.5.sp, modifier = Modifier.weight(1f, fill = false))
                        t.file?.let { f ->
                            Spacer(Modifier.width(12.dp))
                            Text(
                                f.name, color = SinusColors.primary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp).clip(RoundedCornerShape(8.dp))
                                    .clickable { Downloads.reveal(f) }.pointerHoverIcon(PointerIcon.Hand).padding(4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    s: SiniaStrings,
    model: AiModel?,
    load: AiLoad,
    generating: Boolean,
    thinking: Boolean,
    incognito: Boolean,
    page: Page,
    supported: Boolean,
    onThinking: (Boolean) -> Unit,
    onIncognito: (Boolean) -> Unit,
    onNew: () -> Unit,
    onPage: (Page) -> Unit,
    onClose: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(SinusColors.surface).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bielik = model?.family == AiFamily.BIELIK
        val tint = if (bielik) SinusColors.warning else SinusColors.primary
        Box(Modifier.size(42.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            SinusIcon(if (bielik) "ic_language" else "ic_sinia", tint, Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(model?.title ?: "Sinia", color = SinusColors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (incognito) {
                    Spacer(Modifier.width(8.dp))
                    Pill(s.incognito, SinusColors.textSecondary)
                }
            }
            val status = when {
                model == null -> s.tagline
                generating && load is AiLoad.Ready -> s.writingNow
                load is AiLoad.Loading -> s.statusLoading
                load is AiLoad.Ready -> if (load.gpu) s.statusGpu else s.statusCpu
                load is AiLoad.Failed -> s.statusFailed
                else -> s.statusIdle
            }
            Text(
                status, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (load is AiLoad.Failed && model != null) SinusColors.danger else SinusColors.textSecondary
            )
        }
        if (supported && model != null) {
            if (model.custom) {
                IconAction("ic_lightbulb", s.thinking, if (thinking) SinusColors.warning else SinusColors.textSecondary) { onThinking(!thinking) }
            }
            IconAction("ic_visibility_off", s.incognito, if (incognito) SinusColors.primary else SinusColors.textSecondary) { onIncognito(!incognito) }
            IconAction("ic_add_circle", s.newChat, SinusColors.textSecondary) { if (!generating) onNew() }
            IconAction("ic_history", s.history, if (page == Page.HISTORY) SinusColors.primary else SinusColors.textSecondary) { onPage(Page.HISTORY) }
            IconAction("ic_settings", s.settings, if (page == Page.MODELS) SinusColors.primary else SinusColors.textSecondary) { onPage(Page.MODELS) }
        }
        IconAction("ic_close", s.close, SinusColors.textSecondary, onClick = onClose)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(SinusColors.border))
}

@Composable
private fun Center(text: String, icon: String) {
    Column(Modifier.fillMaxSize().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        SinusIcon(icon, SinusColors.textSecondary, Modifier.size(40.dp))
        Spacer(Modifier.height(14.dp))
        Text(text, color = SinusColors.textSecondary, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 460.dp))
    }
}

@Composable
private fun ChatPage(
    ai: AiStore,
    s: SiniaStrings,
    model: AiModel,
    load: AiLoad,
    generating: Boolean,
    onCopy: (String) -> Unit,
    onSave: (AiArtifacts.Artifact) -> Unit
) {
    val chat by ai.chat.collectAsState()
    val list = rememberLazyListState()
    val messages = chat.messages
    val tail = messages.lastOrNull()
    LaunchedEffect(chat.id) { list.scrollToItem(0) }
    LaunchedEffect(messages.size) { if (messages.size >= 2 && messages[messages.size - 2].user) list.scrollToItem(0) }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val maxBubble = (maxWidth * 0.78f).coerceAtMost(760.dp)
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                reverseLayout = true,
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages.asReversed(), key = { it.id }) { m ->
                    if (m.user) UserBubble(m, maxBubble, onCopy, s)
                    else AssistantBubble(
                        m, s, maxBubble,
                        live = generating && m.id == tail?.id,
                        generating = generating,
                        onCopy = onCopy, onSave = onSave,
                        onRetry = { ai.retry() }
                    )
                }
                item(key = "greeting") {
                    Column {
                        AssistantBubble(
                            AiMessage("greeting", false, if (model.custom) s.greetingSinia else s.greetingBielik, at = 0L),
                            s, maxBubble, live = false, generating = false, onCopy = onCopy, onSave = onSave, onRetry = {}
                        )
                        if (!model.custom) {
                            Text(
                                s.bielikNote, color = SinusColors.textMuted, fontSize = 12.sp,
                                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                            )
                        }
                        if (load is AiLoad.Loading && messages.isEmpty()) {
                            Row(Modifier.padding(start = 6.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = SinusColors.primary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(s.loadingWait, color = SinusColors.textSecondary, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
        Composer(ai, s, model, generating)
    }
}

@Composable
private fun UserBubble(m: AiMessage, maxWidth: androidx.compose.ui.unit.Dp, onCopy: (String) -> Unit, s: SiniaStrings) {
    val big = SinusColors.radius(16.dp)
    val small = SinusColors.radius(4.dp)
    val shape = RoundedCornerShape(big, big, small, big)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        HoverCopy(s.copy) { onCopy(m.text) }
        SelectionContainer {
            Text(
                m.text, color = SinusColors.onBubbleMine, fontSize = 15.sp, lineHeight = 21.sp,
                modifier = Modifier.widthIn(max = maxWidth).shadow(1.dp, shape).clip(shape).background(SinusColors.bubbleMine)
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun HoverCopy(label: String, onClick: () -> Unit) {
    Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Hand), contentAlignment = Alignment.Center) {
        SinusIcon("ic_copy", SinusColors.textMuted, Modifier.size(15.dp), label)
    }
    Spacer(Modifier.width(4.dp))
}

@Composable
private fun AssistantBubble(
    m: AiMessage,
    s: SiniaStrings,
    maxWidth: androidx.compose.ui.unit.Dp,
    live: Boolean,
    generating: Boolean,
    onCopy: (String) -> Unit,
    onSave: (AiArtifacts.Artifact) -> Unit,
    onRetry: () -> Unit
) {
    val big = SinusColors.radius(16.dp)
    val small = SinusColors.radius(4.dp)
    val shape = RoundedCornerShape(small, big, big, big)
    var showThought by remember(m.id) { mutableStateOf(false) }
    val building = live && AiArtifacts.streaming(m.text)
    val shownText = if (live && building) AiArtifacts.visiblePart(m.text) else m.text
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.widthIn(max = maxWidth).shadow(1.dp, shape).clip(shape).background(SinusColors.bubbleOther)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (m.model.isNotEmpty()) {
                Text(m.model, color = SinusColors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
            }
            if (m.thought.isNotBlank()) {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { showThought = !showThought }.pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SinusIcon("ic_lightbulb", SinusColors.warning, Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (live && m.text.isEmpty()) s.thinkingNow else s.thought,
                        color = SinusColors.textSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium
                    )
                    SinusIcon(if (showThought) "ic_arrow_down" else "ic_chevron_right", SinusColors.textMuted, Modifier.size(14.dp))
                }
                AnimatedVisibility(showThought || (live && m.text.isEmpty()), enter = expandVertically(tween(180)) + fadeIn(), exit = shrinkVertically(tween(160)) + fadeOut()) {
                    Text(
                        tidyThought(m.thought), color = SinusColors.textMuted, fontSize = 13.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp).heightIn(max = 260.dp).verticalScroll(rememberScrollState())
                    )
                }
            }
            when {
                shownText.isNotBlank() -> SelectionContainer {
                    RichText(shownText, SinusColors.textPrimary, onCopy, s.copy)
                }
                live && m.thought.isBlank() -> TypingDots()
                m.failed -> Text(s.failed, color = SinusColors.danger, fontSize = 14.sp)
            }
            if (building) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = SinusColors.primary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.buildingFile, color = SinusColors.textSecondary, fontSize = 13.sp)
                }
            }
            m.artifact?.let { a -> FileCard(a, s, onSave) }
            if (m.failed && !generating) {
                Text(
                    s.retry, color = SinusColors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onRetry)
                        .pointerHoverIcon(PointerIcon.Hand).padding(vertical = 2.dp, horizontal = 2.dp)
                )
            }
        }
        if (!live && m.text.isNotBlank() && m.at > 0L) {
            Spacer(Modifier.width(4.dp))
            HoverCopy(s.copy) { onCopy(tidy(m.text)) }
        }
    }
}

@Composable
private fun TypingDots() {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = SinusColors.textSecondary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun FileCard(a: AiArtifacts.Artifact, s: SiniaStrings, onSave: (AiArtifacts.Artifact) -> Unit) {
    val (icon, kind) = when (a.kind) {
        AiArtifacts.Kind.PPTX -> "ic_slides" to s.filePptx
        AiArtifacts.Kind.DOCX -> "ic_document" to s.fileDocx
        AiArtifacts.Kind.XLSX -> "ic_table" to s.fileXlsx
        AiArtifacts.Kind.HTML -> "ic_html" to s.fileHtml
        AiArtifacts.Kind.CODE -> "ic_code" to s.fileCode
    }
    Row(
        Modifier.padding(top = 10.dp).widthIn(min = 260.dp).clip(RoundedCornerShape(SinusColors.radius(12.dp)))
            .background(SinusColors.surfaceVariant).border(1.dp, SinusColors.border, RoundedCornerShape(SinusColors.radius(12.dp)))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(SinusColors.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            SinusIcon(icon, SinusColors.primary, Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f, fill = false).widthIn(max = 320.dp)) {
            Text(a.name, color = SinusColors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(kind, color = SinusColors.textSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier.clip(RoundedCornerShape(18.dp)).background(SinusColors.primary).clickable { onSave(a) }
                .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SinusIcon("ic_download", Color.White, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(s.saveFile, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Composer(ai: AiStore, s: SiniaStrings, model: AiModel, generating: Boolean) {
    var value by remember { mutableStateOf(TextFieldValue("")) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(model.id) { runCatching { focus.requestFocus() } }
    fun submit() {
        if (generating) return
        if (ai.send(value.text)) value = TextFieldValue("")
    }
    Column(Modifier.fillMaxWidth().background(SinusColors.surface)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom) {
            val inputShape = RoundedCornerShape(22.dp)
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(inputShape).background(SinusColors.surfaceVariant)
                    .border(1.dp, SinusColors.border, inputShape).padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.text.isEmpty()) {
                    Text(if (model.custom) s.inputSinia else s.inputBielik, color = SinusColors.textMuted, fontSize = 16.sp, maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    textStyle = TextStyle(color = SinusColors.textPrimary, fontSize = 16.sp, lineHeight = 22.sp),
                    cursorBrush = SolidColor(SinusColors.primary),
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) {
                            if (e.isShiftPressed) {
                                val t = value.text
                                val sel = value.selection
                                value = TextFieldValue(t.substring(0, sel.min) + "\n" + t.substring(sel.max), TextRange(sel.min + 1))
                            } else submit()
                            true
                        } else false
                    }
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.size(44.dp).shadow(2.dp, CircleShape).clip(CircleShape)
                    .background(if (generating) SinusColors.danger else SinusColors.primary)
                    .clickable { if (generating) ai.stop() else submit() }
                    .pointerHoverIcon(PointerIcon.Hand),
                contentAlignment = Alignment.Center
            ) {
                if (generating) SinusIcon("ic_stop", Color.White, Modifier.size(20.dp), s.stop)
                else SinusIcon("ic_send", Color.White, Modifier.size(22.dp), s.send)
            }
        }
        Text(
            s.privacy, color = SinusColors.textMuted, fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
        )
    }
}

@Composable
private fun ModelsPage(
    ai: AiStore,
    s: SiniaStrings,
    locale: Locale,
    files: Map<String, AiFileState>,
    activeId: String?,
    useGpu: Boolean,
    incognito: Boolean,
    load: AiLoad,
    onUse: (AiModel) -> Unit,
    onBack: (() -> Unit)?
) {
    val engine by ai.engineFile.collectAsState()
    val history by ai.history.collectAsState()
    var deleting by remember { mutableStateOf<AiModel?>(null) }
    var clearing by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(SinusColors.radius(20.dp))).background(SinusColors.card).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(60.dp).clip(CircleShape).background(SinusColors.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    SinusIcon("ic_sinia", SinusColors.primary, Modifier.size(32.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(s.tagline, color = SinusColors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    (if (ai.ramGb > 0) s.ramInfo(ai.ramGb) + ". " else "") + s.onceHint,
                    color = SinusColors.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center
                )
                if (activeId == null && AiCatalog.MODELS.none { files[it.id] is AiFileState.Ready }) {
                    Spacer(Modifier.height(8.dp))
                    Pill(s.needModel, SinusColors.primary)
                }
            }
            EngineLine(engine, s, locale)
            Spacer(Modifier.height(10.dp))
            SectionTitle(s.modelsTitle)
            for (model in AiCatalog.MODELS) {
                ModelCard(
                    model, s, locale, files[model.id] ?: AiFileState.Missing, model.id == activeId, AiSystem.fit(model, ai.ramGb),
                    onDownload = { ai.download(model) },
                    onCancel = { ai.cancelDownload(model) },
                    onDelete = { deleting = model },
                    onUse = { onUse(model) }
                )
                Spacer(Modifier.height(10.dp))
            }
            SectionTitle(s.settings)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SinusColors.radius(16.dp))).background(SinusColors.card)) {
                SwitchRow("ic_harddrive", SinusColors.primary, s.gpu, s.gpuDesc, useGpu) { ai.setGpu(it) }
                SwitchRow("ic_visibility_off", SinusColors.textSecondary, s.incognito, if (incognito) s.incognitoOn else s.incognitoOff, incognito) { ai.setIncognito(it) }
                if (load !is AiLoad.Idle) {
                    ActionRow("ic_stop", s.unload, s.unloadDesc, SinusColors.warning) { ai.unload() }
                }
                if (history.isNotEmpty()) {
                    ActionRow("ic_delete", s.clearHistory, "", SinusColors.danger) { clearing = true }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(s.credits, color = SinusColors.textMuted, fontSize = 11.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            onBack?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    s.close, color = SinusColors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(10.dp)).clickable(onClick = it)
                        .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
    deleting?.let { m ->
        ConfirmDialog("ic_delete", SinusColors.danger, s.deleteTitle, s.deleteConfirm(m.title, size(m.file.size, locale)), s.delete,
            onDismiss = { deleting = null }) {
            ai.delete(m)
            deleting = null
        }
    }
    if (clearing) {
        ConfirmDialog("ic_delete", SinusColors.danger, s.clearHistory, s.clearConfirm, s.delete, onDismiss = { clearing = false }) {
            ai.clearHistory()
            clearing = false
        }
    }
}

@Composable
private fun EngineLine(state: AiFileState, s: SiniaStrings, locale: Locale) {
    if (state !is AiFileState.Downloading && state !is AiFileState.Verifying) return
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(s.engineDownloading, color = SinusColors.textSecondary, fontSize = 12.5.sp)
        Spacer(Modifier.height(6.dp))
        if (state is AiFileState.Downloading && state.total > 0) {
            LinearProgressIndicator(
                progress = { (state.done.toFloat() / state.total).coerceIn(0f, 1f) },
                color = SinusColors.primary, trackColor = SinusColors.surfaceVariant, modifier = Modifier.fillMaxWidth()
            )
        } else LinearProgressIndicator(color = SinusColors.primary, trackColor = SinusColors.surfaceVariant, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ActionRow(icon: String, title: String, desc: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(SinusColors.radius(12.dp))).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            SinusIcon(icon, color, Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = SinusColors.textPrimary, fontSize = 15.5.sp)
            if (desc.isNotEmpty()) Text(desc, color = SinusColors.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
    }
}

private fun size(bytes: Long, locale: Locale): String = String.format(locale, "%.1f GB", bytes / 1_000_000_000.0)

@Composable
private fun ModelCard(
    model: AiModel,
    s: SiniaStrings,
    locale: Locale,
    state: AiFileState,
    active: Boolean,
    fit: AiSystem.Fit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onUse: () -> Unit
) {
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    val desc = when (model.id) {
        "sinia" -> s.descSinia
        "sinia_pro" -> s.descSiniaPro
        "bielik" -> s.descBielik
        else -> s.descBielik11
    }
    val (fitText, fitColor) = when (fit) {
        AiSystem.Fit.GREEN -> s.fitGreen to SinusColors.success
        AiSystem.Fit.YELLOW -> s.fitYellow to SinusColors.warning
        AiSystem.Fit.RED -> s.fitRed to SinusColors.danger
    }
    Column(
        Modifier.fillMaxWidth().clip(shape).background(SinusColors.card)
            .border(if (active) 2.dp else 1.dp, if (active) SinusColors.primary else SinusColors.border, shape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .background((if (model.family == AiFamily.SINIA) SinusColors.primary else SinusColors.warning).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                SinusIcon(
                    if (model.family == AiFamily.SINIA) "ic_sinia" else "ic_language",
                    if (model.family == AiFamily.SINIA) SinusColors.primary else SinusColors.warning, Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(model.title, color = SinusColors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (active) {
                        Spacer(Modifier.width(8.dp))
                        Pill(s.active, SinusColors.primary)
                    }
                }
                Text(
                    size(model.file.size, locale) + "  ·  " + s.needsRam(model.ramGreenGb),
                    color = SinusColors.textSecondary, fontSize = 12.5.sp
                )
            }
            Pill(fitText, fitColor)
        }
        Text(desc, color = SinusColors.textSecondary, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(12.dp))
        when (state) {
            is AiFileState.Missing -> Row {
                CardButton(s.download, "ic_download", SinusColors.primary, filled = true, onClick = onDownload)
            }
            is AiFileState.Queued -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.queued, color = SinusColors.textSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                CardButton(s.cancel, "ic_close", SinusColors.textSecondary, filled = false, onClick = onCancel)
            }
            is AiFileState.Downloading -> Column {
                LinearProgressIndicator(
                    progress = { if (state.total > 0) (state.done.toFloat() / state.total).coerceIn(0f, 1f) else 0f },
                    color = SinusColors.primary, trackColor = SinusColors.surfaceVariant, modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val pct = if (state.total > 0) (state.done * 100 / state.total) else 0
                    Text(
                        "$pct%  ·  " + size(state.done, locale) + " / " + size(state.total, locale),
                        color = SinusColors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.weight(1f)
                    )
                    CardButton(s.cancel, "ic_close", SinusColors.textSecondary, filled = false, onClick = onCancel)
                }
            }
            is AiFileState.Verifying -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = SinusColors.primary, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(10.dp))
                Text(s.verifying, color = SinusColors.textSecondary, fontSize = 13.sp)
            }
            is AiFileState.Ready -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!active) CardButton(s.use, "ic_check", SinusColors.primary, filled = true, onClick = onUse)
                CardButton(s.delete, "ic_delete", SinusColors.danger, filled = false, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun CardButton(text: String, icon: String, color: Color, filled: Boolean, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.clip(RoundedCornerShape(18.dp))
            .background(if (filled) color else if (hovered) color.copy(alpha = 0.12f) else Color.Transparent)
            .border(if (filled) 0.dp else 1.dp, if (filled) Color.Transparent else color.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .hoverable(hover)
            .clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SinusIcon(icon, if (filled) Color.White else color, Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = if (filled) Color.White else color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HistoryPage(ai: AiStore, s: SiniaStrings, locale: Locale, onOpen: (String) -> Unit) {
    val history by ai.history.collectAsState()
    val current by ai.chat.collectAsState()
    if (history.isEmpty()) {
        Center(s.noHistory, "ic_history")
        return
    }
    val format = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(history, key = { it.id }) { c -> HistoryRow(c, c.id == current.id, format, s, onOpen) { ai.deleteChat(c.id) } }
    }
}

@Composable
private fun HistoryRow(c: AiChat, selected: Boolean, format: DateFormat, s: SiniaStrings, onOpen: (String) -> Unit, onDelete: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(SinusColors.radius(12.dp)))
            .background(if (selected) SinusColors.bubbleMine.copy(alpha = 0.35f) else if (hovered) SinusColors.surfaceHigh else Color.Transparent)
            .hoverable(hover)
            .clickable { onOpen(c.id) }.pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SinusIcon("ic_chat", SinusColors.textSecondary, Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.title.ifBlank { "Sinia" }, color = SinusColors.textPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(format.format(Date(c.updatedAt)), color = SinusColors.textMuted, fontSize = 12.sp)
        }
        IconAction("ic_delete", s.deleteChat, SinusColors.textMuted, Modifier.size(36.dp), onClick = onDelete)
    }
}
