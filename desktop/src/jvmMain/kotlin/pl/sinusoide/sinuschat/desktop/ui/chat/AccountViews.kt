package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalUriHandler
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
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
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
import pl.sinusoide.sinuschat.desktop.ui.anim.SineLoader
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.AccountCard
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.PictureCheck
import pl.sinusoide.sinuschat.link.SiteLink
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

    enum class IconState { OFFER, LOADING, DONE, FAILED, OWN }

    var title by mutableStateOf("")
    var site by mutableStateOf("")
        private set
    var icon by mutableStateOf<ByteArray?>(null)
        private set
    var iconState by mutableStateOf(IconState.OFFER)
        private set

    var imageBad by mutableStateOf(false)
        private set

    val link: String? get() = SiteLink.normalize(site)

    fun changeSite(text: String) {
        val before = link?.let { SiteLink.host(it) }
        site = text.take(SiteLink.MAX)
        if (link?.let { SiteLink.host(it) } != before && iconState != IconState.OWN) dropIcon()
    }

    fun takeImage(data: ByteArray?) {
        imageBad = data == null
        if (data == null) return
        icon = data
        iconState = IconState.OWN
    }

    fun dropIcon() {
        icon = null
        imageBad = false
        iconState = IconState.OFFER
    }

    suspend fun fetchIcon(get: suspend (String) -> ByteArray?) {
        val url = link ?: return
        if (iconState != IconState.OFFER && iconState != IconState.FAILED) return
        imageBad = false
        iconState = IconState.LOADING
        val data = get(url)
        if (iconState != IconState.LOADING || link?.let { SiteLink.host(it) } != SiteLink.host(url)) return
        icon = data
        iconState = if (data != null) IconState.DONE else IconState.FAILED
    }

    val empty: Boolean get() = title.isEmpty() && site.isEmpty() && login.isEmpty() && password.isEmpty() && keyData == null && icon == null
    val ready: Boolean get() = login.isNotBlank() && (site.isBlank() || link != null) && if (byKey) keyData != null else password.isNotEmpty()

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
        return made?.takeIf { it.login.isNotEmpty() }?.withSite(title, site, icon)
    }

    fun wipe() {
        dropKey()
        dropIcon()
        title = ""
        site = ""
        login = ""
        password = ""
    }

    companion object {
        private const val IMAGE_BYTES = 40L * 1024 * 1024
        private const val IMAGE_PIXELS = 120_000_000L

        fun readImage(file: File): ByteArray? =
            runCatching { file.takeIf { it.length() in 1..IMAGE_BYTES }?.readBytes()?.let { ownImage(it) } }.getOrNull()

        fun ownImage(source: ByteArray): ByteArray? = runCatching {
            val codec = Codec.makeFromData(Data.makeFromBytes(source))
            val pixels = codec.width.toLong() * codec.height
            codec.close()
            if (pixels > IMAGE_PIXELS) return null
            val side = AccountCard.MAX_ICON_SIDE
            val image = org.jetbrains.skia.Image.makeFromEncoded(source)
            val surface = Surface.makeRasterN32Premul(side, side)
            try {
                val cut = minOf(image.width, image.height).toFloat()
                surface.canvas.clear(-1)
                surface.canvas.drawImageRect(
                    image, Rect.makeXYWH((image.width - cut) / 2, (image.height - cut) / 2, cut, cut),
                    Rect.makeWH(side.toFloat(), side.toFloat()), FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), null, true
                )
                val small = surface.makeImageSnapshot()
                listOf(90, 75, 60, 40, 20).firstNotNullOfOrNull { q ->
                    small.encodeToData(EncodedImageFormat.JPEG, q)?.bytes?.takeIf { it.size <= AccountCard.MAX_ICON }
                }
            } finally {
                surface.close()
                image.close()
            }
        }.getOrNull()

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
    val copied = remember(c) { pl.sinusoide.sinuschat.desktop.i18n.GuardStrings.of(c).secretCopied }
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
    val icon = remember(card.icon) { card.iconBytes()?.let { store.media.decode(it) } }
    val photo = remember(card.icon) { PictureCheck.isPhoto(card.iconBytes()) }
    val uri = LocalUriHandler.current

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
                Modifier.size(40.dp).clip(CircleShape).background(if (icon != null) Color.White else if (onDark) Color(0x50FFFFFF) else SinusColors.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                if (icon != null) Image(icon, null, Modifier.size(if (photo) 40.dp else 24.dp))
                else SinusIcon("ic_key", iconInk, Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    card.title.ifEmpty { a.title }, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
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
                if (card.site.isNotEmpty()) {
                    AccountRow(a.site, card.site, ink, soft) {
                        RowButton("ic_language", a.open, ink) { uri.openUri(card.site) }
                        RowButton("ic_copy", a.copyOf(a.site), ink) { copy(card.site) }
                    }
                }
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

internal val plate: Color get() = if (SinusColors.palette.backdrop) Color(0x17FFFFFF) else SinusColors.surfaceVariant
internal val mark: Color get() = if (SinusColors.palette.backdrop) Color.White.copy(alpha = 0.9f) else SinusColors.primary

@Composable
internal fun AccountDialog(draft: AccountDraft, store: ChatStore, onDismiss: () -> Unit, onSend: (AccountCard) -> Unit) {
    val s = LocalChatStrings.current
    val a = remember(s) { AccountStrings.of(s) }
    val login = remember { FocusRequester() }
    val password = remember { FocusRequester() }
    val title = remember { FocusRequester() }
    val site = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    val sites = remember(draft) { store.canAddSite() }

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

    fun pickImage() {
        val file = MediaActions.chooseOpen(a.imagePick, many = false).firstOrNull() ?: return
        scope.launch { draft.takeImage(withContext(Dispatchers.IO) { AccountDraft.readImage(file) }) }
    }

    LaunchedEffect(draft) { runCatching { (if (sites) title else login).requestFocus() } }
    DialogCard(460, if (sites) 820 else 660) {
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
            if (sites) {
                Field(
                    a.optionalOf(a.label), draft.title, { draft.title = it.take(AccountCard.MAX_TITLE) }, title, hide = false,
                    onEnter = { runCatching { site.requestFocus() } }
                )
                Spacer(Modifier.height(10.dp))
                Field(
                    a.optionalOf(a.site), draft.site, draft::changeSite, site, hide = false,
                    onEnter = { runCatching { login.requestFocus() } }
                )
                if (draft.site.isNotBlank() && draft.link == null) Text(
                    a.siteBad, color = SinusColors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                )
                AnimatedVisibility(
                    visible = draft.link != null || draft.iconState == AccountDraft.IconState.OWN,
                    enter = expandVertically(tween(200, easing = Motion.enter)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160, easing = Motion.ease)) + fadeOut(tween(120))
                ) {
                    IconPicker(draft, a, store) { scope.launch { draft.fetchIcon(store::siteIcon) } }
                }
                AnimatedVisibility(
                    visible = draft.iconState != AccountDraft.IconState.OWN && draft.iconState != AccountDraft.IconState.DONE,
                    enter = expandVertically(tween(200, easing = Motion.enter)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160, easing = Motion.ease)) + fadeOut(tween(120))
                ) {
                    ImagePicker(draft.imageBad, a, ::pickImage)
                }
                Spacer(Modifier.height(14.dp))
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
internal fun Field(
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
private fun IconPicker(draft: AccountDraft, a: AccountStrings, store: ChatStore, onFetch: () -> Unit) {
    val state = draft.iconState
    val picture = draft.icon?.let { data -> remember(data) { store.media.decode(data) } }
    val active = state == AccountDraft.IconState.OFFER || state == AccountDraft.IconState.FAILED
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 62.dp).clip(shape).background(plate).border(1.dp, SinusColors.border, shape)
            .clickable(enabled = active, role = Role.Button, onClick = onFetch)
            .pointerHoverIcon(if (active) PointerIcon.Hand else PointerIcon.Default)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            when {
                state == AccountDraft.IconState.LOADING -> SineLoader(mark, Modifier.size(34.dp))
                picture != null && state == AccountDraft.IconState.OWN -> Image(picture, null, Modifier.size(34.dp).clip(CircleShape))
                picture != null -> Image(picture, null, Modifier.size(26.dp))
                else -> SinusIcon("ic_language", mark, Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when (state) {
                    AccountDraft.IconState.OFFER -> a.iconGet
                    AccountDraft.IconState.LOADING -> a.iconLoading
                    AccountDraft.IconState.DONE -> a.iconDone
                    AccountDraft.IconState.FAILED -> a.iconFailed
                    AccountDraft.IconState.OWN -> a.imageDone
                },
                color = if (state == AccountDraft.IconState.OFFER) mark else SinusColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
            if (state != AccountDraft.IconState.OWN) Text(
                when (state) {
                    AccountDraft.IconState.OFFER -> a.iconNote
                    AccountDraft.IconState.FAILED -> a.iconRetry
                    else -> draft.link?.let { SiteLink.host(it) }.orEmpty()
                },
                color = SinusColors.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp
            )
        }
        if (state == AccountDraft.IconState.DONE || state == AccountDraft.IconState.OWN)
            IconAction("ic_close", if (state == AccountDraft.IconState.OWN) a.imageRemove else a.iconRemove, SinusColors.textSecondary) { draft.dropIcon() }
    }
}

@Composable
private fun ImagePicker(bad: Boolean, a: AccountStrings, onPick: () -> Unit) {
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 62.dp).clip(shape).background(plate).border(1.dp, SinusColors.border, shape)
            .clickable(role = Role.Button, onClick = onPick).pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { SinusIcon("ic_image", mark, Modifier.size(24.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.imagePick, color = mark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                if (bad) a.imageBad else a.imageNote, color = if (bad) SinusColors.danger else SinusColors.textSecondary,
                fontSize = 12.5.sp, lineHeight = 17.sp
            )
        }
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
