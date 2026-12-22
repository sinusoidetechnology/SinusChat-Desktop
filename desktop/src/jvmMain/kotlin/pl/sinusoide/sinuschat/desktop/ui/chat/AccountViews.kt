package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.sinusoide.sinuschat.desktop.chat.ChatEvent
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.i18n.AccountStrings
import pl.sinusoide.sinuschat.desktop.i18n.DetailStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalMediaStrings
import pl.sinusoide.sinuschat.desktop.security.SecretClipboard
import pl.sinusoide.sinuschat.desktop.ui.IconAction
import pl.sinusoide.sinuschat.desktop.ui.Paper
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.anim.Motion
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.AccountCard
import pl.sinusoide.sinuschat.link.ChatMessage
import java.io.File

internal class AccountViews {
    val open = mutableStateMapOf<String, Boolean>()
    val shown = mutableStateMapOf<String, Boolean>()

    fun hideAll() {
        open.clear()
        shown.clear()
    }
}

internal val LocalAccountViews = staticCompositionLocalOf { AccountViews() }

internal class AttachState {
    var open by mutableStateOf(false)
    var refocus by mutableStateOf(0)
    var pickFiles: () -> Unit = {}
}

internal class AccountDraft {
    enum class Problem { UNREADABLE, EMPTY, TOO_BIG }

    var kind by mutableStateOf(AccountCard.NAME)
    var login by mutableStateOf("")
    var password by mutableStateOf("")
    var shown by mutableStateOf(false)
    var byKey by mutableStateOf(false)
    var keyName by mutableStateOf("")
        private set
    var keyData by mutableStateOf<ByteArray?>(null)
        private set
    var problem by mutableStateOf<Problem?>(null)
        private set

    val empty: Boolean get() = login.isEmpty() && password.isEmpty() && keyData == null
    val ready: Boolean get() = login.isNotBlank() && if (byKey) keyData != null else password.isNotEmpty()

    fun take(name: String, data: ByteArray?) {
        problem = when {
            data == null -> Problem.UNREADABLE
            data.isEmpty() -> Problem.EMPTY
            data.size > AccountCard.MAX_FILE -> Problem.TOO_BIG
            else -> null
        }
        if (problem != null) return
        dropKey()
        keyData = data
        keyName = AccountCard.safeName(name)
    }

    fun dropKey() {
        keyData?.fill(0)
        keyData = null
        keyName = ""
        problem = null
    }

    fun card(): AccountCard? {
        val made = if (byKey) keyData?.let { AccountCard.withFile(kind, login, keyName, it) }
            else AccountCard(kind, login, password).clean()?.takeIf { it.password.isNotEmpty() }
        return made?.takeIf { it.login.isNotEmpty() }
    }

    fun wipe() {
        dropKey()
        login = ""
        password = ""
    }

    companion object {
        fun read(file: File): ByteArray? =
            runCatching { file.inputStream().use { it.readNBytes(AccountCard.MAX_FILE + 1) } }.getOrNull()
    }
}

private const val DOTS = 10

private fun AccountStrings.kindOf(kind: String) = when (kind) {
    AccountCard.EMAIL -> email
    AccountCard.PHONE -> phone
    AccountCard.ID -> id
    else -> name
}

@Composable
internal fun AccountBox(store: ChatStore, m: ChatMessage) {
    val card = m.account ?: return
    val c = LocalChatStrings.current
    val a = remember(c) { AccountStrings.of(c) }
    val copied = remember(c) { DetailStrings.of(c).copied }
    val save = LocalMediaStrings.current.save
    val views = LocalAccountViews.current
    val open = views.open[m.id] == true
    val shown = views.shown[m.id] == true
    val onDark = m.mine || SinusColors.palette.dark
    val ink = if (m.mine) onMineColor else SinusColors.textPrimary
    val soft = if (onDark) ink.copy(alpha = 0.75f) else SinusColors.textSecondary
    val iconInk = if (onDark && onMineColor == Color.White) Color.White else SinusColors.primary
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(220))
    val tip = if (open) a.tapHide else a.tap

    fun copy(text: String) {
        if (SecretClipboard.copy(text)) store.emit(ChatEvent.Info(copied))
    }

    Column(
        Modifier.width(260.dp).clip(RoundedCornerShape(SinusColors.radius(12.dp)))
            .background(if (onDark) Color(0x30FFFFFF) else Color(0x12000000))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = tip) {
                    if (open) {
                        views.open.remove(m.id)
                        views.shown.remove(m.id)
                    } else views.open[m.id] = true
                }
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (onDark) Color(0x50FFFFFF) else SinusColors.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                SinusIcon("ic_key", iconInk, Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(tip, color = soft, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
            SinusIcon("ic_chevron_down", ink, Modifier.size(30.dp).padding(4.dp).graphicsLayer { rotationZ = turn })
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(240, easing = Motion.enter)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200, easing = Motion.ease)) + fadeOut(tween(140))
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (card.login.isNotEmpty()) {
                    val name = a.kindOf(card.kind)
                    AccountRow(name, card.login, ink, soft) {
                        RowButton("ic_copy", a.copyOf(name), ink) { copy(card.login) }
                    }
                }
                if (card.password.isNotEmpty()) {
                    AccountRow(
                        a.password, if (shown) card.password else "\u2022".repeat(DOTS), ink, soft,
                        mono = shown, spoken = if (shown) null else a.hidden
                    ) {
                        RowButton(if (shown) "ic_visibility_off" else "ic_visibility", if (shown) a.hide else a.show, ink) {
                            if (shown) views.shown.remove(m.id) else views.shown[m.id] = true
                        }
                        RowButton("ic_copy", a.copyOf(a.password), ink) { copy(card.password) }
                    }
                }
                if (card.hasFile) {
                    AccountRow(a.key, card.fileName, ink, soft, below = MediaActions.formatSize(card.fileSize.toLong())) {
                        RowButton("ic_download", save, ink) { MediaActions.requestSaveKey(store, m) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(
    label: String,
    value: String,
    ink: Color,
    soft: Color,
    mono: Boolean = false,
    below: String? = null,
    spoken: String? = null,
    buttons: @Composable RowScope.() -> Unit
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(ink.copy(alpha = 0.16f)))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = soft, fontSize = 11.5.sp)
            Text(
                value, color = ink, fontSize = 14.sp, lineHeight = 19.sp,
                fontFamily = if (mono) FontFamily.Monospace else null,
                modifier = if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken }
            )
            if (!below.isNullOrEmpty()) Text(below, color = soft, fontSize = 11.5.sp)
        }
        buttons()
    }
}

@Composable
private fun RowButton(icon: String, label: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        SinusIcon(icon, tint, Modifier.size(20.dp), label)
    }
}

private val plate: Color get() = if (SinusColors.palette.backdrop) Color(0x17FFFFFF) else SinusColors.surfaceVariant
private val mark: Color get() = if (SinusColors.palette.backdrop) Color.White.copy(alpha = 0.9f) else SinusColors.primary

@Composable
internal fun AccountDialog(draft: AccountDraft, onDismiss: () -> Unit, onSend: (AccountCard) -> Unit) {
    val s = LocalChatStrings.current
    val a = remember(s) { AccountStrings.of(s) }
    val login = remember { FocusRequester() }
    val password = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    fun send() {
        draft.card()?.let(onSend)
    }

    fun pick() {
        val file = MediaActions.chooseOpen(a.keyChoose, many = false).firstOrNull() ?: return
        scope.launch {
            val data = withContext(Dispatchers.IO) { AccountDraft.read(file) }
            draft.take(file.name, data)
        }
    }

    LaunchedEffect(draft) { runCatching { login.requestFocus() } }
    DialogCard(460, 660) {
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(mark.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    SinusIcon("ic_key", mark, Modifier.size(24.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.title, color = SinusColors.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(a.desc, color = SinusColors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
            for (pair in AccountCard.KINDS.chunked(2)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in pair) Pill(a.kindOf(k), draft.kind == k, true, Modifier.weight(1f)) {
                        draft.kind = k
                        runCatching { login.requestFocus() }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Field(
                a.kindOf(draft.kind), draft.login, { draft.login = it.take(AccountCard.MAX_LOGIN) }, login, hide = false,
                onEnter = { if (draft.byKey) send() else runCatching { password.requestFocus() } }
            )
            Spacer(Modifier.height(14.dp))
            val rail = RoundedCornerShape(SinusColors.radius(16.dp))
            Row(Modifier.fillMaxWidth().clip(rail).background(plate).border(1.dp, SinusColors.border, rail).padding(4.dp)) {
                Pill(a.password, !draft.byKey, false, Modifier.weight(1f)) { draft.byKey = false }
                Pill(a.key, draft.byKey, false, Modifier.weight(1f)) { draft.byKey = true }
            }
            Spacer(Modifier.height(12.dp))
            if (draft.byKey) KeyPicker(draft, a, ::pick)
            else Field(
                a.password, draft.password, { draft.password = it.take(AccountCard.MAX_PASSWORD) }, password, hide = !draft.shown,
                mono = true, onEnter = ::send
            ) {
                IconAction(
                    if (draft.shown) "ic_visibility_off" else "ic_visibility", if (draft.shown) a.hide else a.show, SinusColors.textSecondary
                ) {
                    draft.shown = !draft.shown
                    runCatching { password.requestFocus() }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                s.cancel, color = SinusColors.textSecondary, fontSize = 15.sp,
                modifier = Modifier.clip(RoundedCornerShape(SinusColors.radius(12.dp))).clickable(role = Role.Button, onClick = onDismiss)
                    .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 14.dp, vertical = 10.dp)
            )
            Spacer(Modifier.width(8.dp))
            val ready = draft.ready
            Box(
                Modifier.clip(RoundedCornerShape(SinusColors.radius(22.dp)))
                    .background(if (ready) SinusColors.primary else SinusColors.primary.copy(alpha = 0.4f))
                    .clickable(enabled = ready, role = Role.Button, onClick = ::send)
                    .pointerHoverIcon(if (ready) PointerIcon.Hand else PointerIcon.Default)
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(s.send, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Pill(label: String, on: Boolean, framed: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(SinusColors.radius(13.dp))
    val fill by animateColorAsState(if (on) SinusColors.primary else if (framed) plate else plate.copy(alpha = 0f), tween(140))
    Box(
        modifier.clip(shape).background(fill)
            .then(if (framed) Modifier.border(1.dp, if (on) Color.Transparent else SinusColors.border, shape) else Modifier)
            .selectable(selected = on, role = Role.RadioButton, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, color = if (on) Color.White else SinusColors.textPrimary, fontSize = 13.5.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    focus: FocusRequester,
    hide: Boolean,
    mono: Boolean = false,
    onEnter: () -> Unit,
    end: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(shape).background(plate)
            .border(if (focused && Paper.on) 2.dp else 1.dp, if (focused) mark.copy(alpha = 0.75f) else SinusColors.border, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { runCatching { focus.requestFocus() } }
            .padding(start = 16.dp, end = if (end == null) 16.dp else 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = mark, fontSize = 12.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = SinusColors.textPrimary, fontSize = 15.5.sp, lineHeight = 21.sp,
                    fontFamily = if (mono && !hide) FontFamily.Monospace else null
                ),
                cursorBrush = SolidColor(mark),
                visualTransformation = if (hide) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp).focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics {
                        contentDescription = label
                        if (hide) password()
                    }
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown || (e.key != Key.Enter && e.key != Key.NumPadEnter)) return@onPreviewKeyEvent false
                        onEnter()
                        true
                    }
            )
        }
        end?.invoke()
    }
}

@Composable
private fun ColumnScope.KeyPicker(draft: AccountDraft, a: AccountStrings, onPick: () -> Unit) {
    val data = draft.keyData
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(shape).background(plate).border(1.dp, SinusColors.border, shape)
            .clickable(role = Role.Button, onClick = onPick).pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SinusIcon("ic_document", mark, Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (data == null) a.keyChoose else draft.keyName, color = if (data == null) mark else SinusColors.textPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
            if (data != null) Text(MediaActions.formatSize(data.size.toLong()), color = SinusColors.textSecondary, fontSize = 12.5.sp)
        }
        if (data != null) IconAction("ic_close", a.keyRemove, SinusColors.textSecondary) { draft.dropKey() }
    }
    val problem = draft.problem
    Text(
        when (problem) {
            AccountDraft.Problem.UNREADABLE -> a.cantRead
            AccountDraft.Problem.EMPTY -> a.keyEmpty
            AccountDraft.Problem.TOO_BIG -> a.keyTooBig
            null -> a.keyHint
        },
        color = if (problem != null) SinusColors.danger else SinusColors.textSecondary, fontSize = 12.5.sp,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
    )
}
