package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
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
import pl.sinusoide.sinuschat.desktop.chat.ChatEvent
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.chat.ProfilePhoto
import pl.sinusoide.sinuschat.desktop.i18n.ContactStrings
import pl.sinusoide.sinuschat.desktop.i18n.GroupStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.ProfileStrings
import pl.sinusoide.sinuschat.desktop.ui.IconAction
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.GroupMemberInfo
import pl.sinusoide.sinuschat.link.GroupRights
import pl.sinusoide.sinuschat.link.LinkFrame
import pl.sinusoide.sinuschat.desktop.ui.lift
import pl.sinusoide.sinuschat.desktop.ui.edge
import pl.sinusoide.sinuschat.desktop.ui.Paper
import pl.sinusoide.sinuschat.desktop.ui.paperSwitch

private val orange = Color(0xFFF39C12)

private enum class GroupSheet { EDIT, TTL, MUTE, RIGHTS, MEDIA, THEME, ADD, CLEAR, LEAVE }

@Composable
internal fun GroupPanel(
    store: ChatStore,
    chat: ChatSummary,
    convId: String,
    onClose: () -> Unit,
    onSearch: () -> Unit,
    onJump: (String) -> Unit,
    onOpenMedia: (ChatMessage) -> Unit
) {
    val s = LocalChatStrings.current
    val cs = remember(s) { ContactStrings.of(s) }
    val gs = remember(s) { GroupStrings.of(s) }
    val callStrings = remember(s) { pl.sinusoide.sinuschat.desktop.i18n.CallStrings.of(s) }
    val all by store.groups.info.collectAsState()
    val info = all[convId]
    LaunchedEffect(convId) { store.groups.request(convId) }
    val name = info?.name?.ifBlank { null } ?: chat.title.ifBlank { s.group }
    val color = info?.color ?: chat.color
    val image = rememberAvatar(store, convId, chat.avatarKey)
    val admin = info?.admin == true
    val rights = info?.rights ?: GroupRights()
    val canEdit = admin || rights.editSettings
    val canAdd = admin || rights.addMembers
    val canCall = admin || rights.callGroup
    var sheet by remember(convId) { mutableStateOf<GroupSheet?>(null) }
    var photoOpen by remember(convId) { mutableStateOf(false) }
    if (photoOpen) {
        AvatarViewer(name, color, image, ProfileStrings.of(s).downloadPhoto, { AvatarExport.save(store, name, color, image) }) { photoOpen = false }
    }
    var memberMenu by remember(convId) { mutableStateOf<GroupMemberInfo?>(null) }
    var kickAsk by remember(convId) { mutableStateOf<GroupMemberInfo?>(null) }

    fun deny() = store.emit(ChatEvent.Info(gs.onlyAdmin))

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color(0x55000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
        )
        Column(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().widthIn(max = 420.dp).fillMaxWidth()
                .lift(18.dp).background(SinusColors.surface).edge(androidx.compose.ui.graphics.RectangleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction("ic_close", s.cancel, SinusColors.textPrimary, onClick = onClose)
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                Column(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable { photoOpen = true }) { Avatar(name, color, 110.dp, image) }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        name, color = SinusColors.textPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    val sub = when {
                        info == null -> s.group
                        info.active > 0 -> "${s.group} · ${gs.members(info.members.size)} · ${gs.online(info.active)}"
                        else -> "${s.group} · ${gs.members(info.members.size)}"
                    }
                    Text(sub, color = SinusColors.textSecondary, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, start = 20.dp, end = 20.dp))
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (canCall) {
                            RoundAction("ic_normal_call", cs.callAudio) { onClose(); startGroupCall(store, convId, name, false) }
                            RoundAction("ic_call_video_on", cs.video) { onClose(); startGroupCall(store, convId, name, true) }
                        }
                        if (canAdd) RoundAction("ic_person_add", gs.addShort) { sheet = GroupSheet.ADD }
                        RoundAction("ic_search", cs.search, onSearch)
                    }
                }
                Separator()
                if (canEdit) PanelRow("ic_edit", SinusColors.primary, gs.editRow) { sheet = GroupSheet.EDIT }
                PanelRow("ic_clock", SinusColors.primary, cs.disappearing, info?.let { ttlLabel(it.ttlMs, cs) }.orEmpty()) {
                    when {
                        info == null -> Unit
                        canEdit -> sheet = GroupSheet.TTL
                        else -> deny()
                    }
                }
                if (admin) {
                    val on = listOf(rights.editSettings, rights.sendMessages, rights.addMembers, rights.callGroup).count { it }
                    val summary = when (on) {
                        4 -> gs.permsAll
                        0 -> gs.permsNone
                        else -> gs.permsSome(on, 4)
                    }
                    PanelRow("ic_settings", SinusColors.primary, gs.permissions, summary) { sheet = GroupSheet.RIGHTS }
                }
                PanelRow("ic_notifications_off", SinusColors.primary, cs.mute, info?.let { muteLabel(it.muteUntil, cs) }.orEmpty()) {
                    if (info != null) sheet = GroupSheet.MUTE
                }
                PanelRow("ic_image", SinusColors.primary, cs.media) { sheet = GroupSheet.MEDIA }
                PanelRow("ic_palette", SinusColors.primary, pl.sinusoide.sinuschat.desktop.i18n.ChatThemeStrings.of(s).title) { sheet = GroupSheet.THEME }
                Separator()
                Text(
                    gs.membersTitle, color = SinusColors.textSecondary, fontSize = 13.sp,
                    modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 6.dp)
                )
                if (canAdd) PanelRow("ic_person_add", SinusColors.active, gs.addMembers) { sheet = GroupSheet.ADD }
                val members = info?.members.orEmpty().sortedWith(compareByDescending<GroupMemberInfo> { it.hash == info?.me }.thenByDescending { it.admin }.thenBy { it.name.lowercase() })
                for (m in members) {
                    val me = m.hash == info?.me
                    MemberRow(store, convId, m, me, if (me) gs.you else m.name, gs.admin) {
                        when {
                            me -> Unit
                            !admin -> deny()
                            m.hash == info?.createdBy -> store.emit(ChatEvent.Info(gs.cantManageCreator))
                            else -> memberMenu = m
                        }
                    }
                }
                Separator()
                PanelRow("ic_delete", orange, cs.clearChat) { sheet = GroupSheet.CLEAR }
                PanelRow("ic_leave", SinusColors.danger, gs.leave, danger = true) { sheet = GroupSheet.LEAVE }
                Spacer(Modifier.height(20.dp))
            }
        }

        when (sheet) {
            GroupSheet.EDIT -> EditGroupDialog(store, convId, name, color, image, chat.avatar.isNotEmpty(), gs, cs) { sheet = null }
            GroupSheet.TTL -> info?.let { g ->
                ChoiceDialog(
                    cs.disappearingTitle, cs.disappearingDesc,
                    TTL_PRESETS.map { it to if (it == 0L) cs.disabled else ttlLabel(it, cs) },
                    current = g.ttlMs, cs = cs, onDismiss = { sheet = null }
                ) { picked ->
                    sheet = null
                    store.updateGroup(LinkFrame.GroupUpdate(convId, ttlMs = picked, trigger = g.trigger.ifBlank { LinkFrame.TRIGGER_READ }), gs.saved, gs.failed)
                }
            }
            GroupSheet.MUTE -> info?.let { g ->
                ChoiceDialog(
                    cs.mute, cs.muteDesc,
                    listOf(0L to cs.disabled, HOUR to cs.mute1h, 8 * HOUR to cs.mute8h, DAY to cs.oneDay, 7 * DAY to cs.oneWeek, LinkFrame.MUTE_FOREVER to cs.muteForever),
                    current = when {
                        g.muteUntil == LinkFrame.MUTE_FOREVER -> LinkFrame.MUTE_FOREVER
                        g.muteUntil <= System.currentTimeMillis() -> 0L
                        else -> -2L
                    },
                    cs = cs, onDismiss = { sheet = null }
                ) { picked ->
                    sheet = null
                    val until = when (picked) {
                        0L -> 0L
                        LinkFrame.MUTE_FOREVER -> LinkFrame.MUTE_FOREVER
                        else -> System.currentTimeMillis() + picked
                    }
                    store.updateGroup(LinkFrame.GroupUpdate(convId, muteUntil = until))
                }
            }
            GroupSheet.RIGHTS -> RightsDialog(rights, gs, cs, { sheet = null }) { next ->
                sheet = null
                store.updateGroup(LinkFrame.GroupUpdate(convId, rights = next), gs.saved, gs.failed)
            }
            GroupSheet.MEDIA -> MediaDialog(store, convId, name, cs, { sheet = null }, { id -> sheet = null; onClose(); onJump(id) }) { m ->
                sheet = null
                onClose()
                onOpenMedia(m)
            }
            GroupSheet.THEME -> ChatThemeDialog(store, convId, name, cs) { sheet = null }
            GroupSheet.ADD -> AddMembersDialog(store, info?.members.orEmpty().map { it.hash }.toSet(), gs, cs, { sheet = null }) { picked ->
                sheet = null
                for (hash in picked) store.groups.member(convId, hash, LinkFrame.GROUP_ADD, null, gs.failed)
                store.emit(ChatEvent.Info(gs.added(picked.size)))
            }
            GroupSheet.CLEAR -> ConfirmBox(cs.clearChat, gs.clearDesc, emptyList(), cs.clearWord, orange, cs, { sheet = null }) {
                sheet = null
                store.updateGroup(LinkFrame.GroupUpdate(convId, clearChat = true), cs.chatCleared, gs.failed)
            }
            GroupSheet.LEAVE -> LeaveDialog(name, gs, cs, { sheet = null }) { silent ->
                sheet = null
                store.groups.leave(convId, silent, gs.left, gs.failed) { ok ->
                    if (ok) {
                        onClose()
                        store.forgetGroup(convId)
                    }
                }
            }
            null -> Unit
        }

        memberMenu?.let { m ->
            PanelDialog(m.name, cs, 380, { memberMenu = null }) {
                Column(Modifier.padding(bottom = 14.dp)) {
                    PanelRow("ic_shield", SinusColors.primary, if (m.admin) gs.removeAdmin else gs.makeAdmin) {
                        memberMenu = null
                        store.groups.member(convId, m.hash, if (m.admin) LinkFrame.GROUP_UNADMIN else LinkFrame.GROUP_ADMIN, gs.updated, gs.failed)
                    }
                    PanelRow("ic_leave", SinusColors.danger, gs.kick, danger = true) {
                        memberMenu = null
                        kickAsk = m
                    }
                }
            }
        }
        kickAsk?.let { m ->
            ConfirmBox(gs.kick, gs.kickQ(m.name), emptyList(), gs.kickWord, SinusColors.danger, cs, { kickAsk = null }) {
                kickAsk = null
                store.groups.member(convId, m.hash, LinkFrame.GROUP_KICK, gs.kicked, gs.failed)
            }
        }
    }
}

@Composable
private fun MemberRow(store: ChatStore, convId: String, m: GroupMemberInfo, me: Boolean, label: String, adminLabel: String, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val key = when {
        me -> LinkFrame.AVATAR_ME
        m.avatar.isNotEmpty() -> m.hash
        else -> ""
    }
    val photo = rememberAvatar(store, convId, key)
    Row(
        Modifier.fillMaxWidth().background(if (hovered && !me) SinusColors.palette.overlay else Color.Transparent)
            .clickable(interactionSource = hover, indication = null, onClick = onClick)
            .then(if (me) Modifier else Modifier.pointerHoverIcon(PointerIcon.Hand))
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(m.name, m.color, 42.dp, photo)
        Spacer(Modifier.width(14.dp))
        Text(label, color = SinusColors.textPrimary, fontSize = 15.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (m.admin) {
            Text(
                adminLabel, color = SinusColors.active, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(SinusColors.radius(12.dp))).background(SinusColors.active.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun EditGroupDialog(
    store: ChatStore,
    convId: String,
    current: String,
    color: String,
    image: ImageBitmap?,
    hadPhoto: Boolean,
    gs: GroupStrings,
    cs: ContactStrings,
    onDismiss: () -> Unit
) {
    val ps = ProfileStrings.of(LocalChatStrings.current)
    var value by remember { mutableStateOf(TextFieldValue(current, TextRange(current.length))) }
    var picked by remember { mutableStateOf(color) }
    var pending by remember { mutableStateOf<java.io.File?>(null) }
    var pendingImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var remove by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val name = value.text.trim()
    val nameChanged = name.isNotEmpty() && name != current
    val colorChanged = !picked.equals(color, ignoreCase = true)
    val changed = nameChanged || colorChanged || pending != null || (remove && hadPhoto)
    val hasPhoto = pending != null || (hadPhoto && !remove)
    fun choose() {
        val file = MediaActions.chooseOpen(ps.chooseImage).firstOrNull() ?: return
        val ok = file.extension.lowercase() in ProfilePhoto.extensions && ProfilePhoto.prepare(file) != null
        val img = if (ok) previewOf(file, 512) else null
        if (img == null) {
            store.emit(ChatEvent.Info(ps.photoInvalid))
            return
        }
        pending = file
        pendingImage = img
        remove = false
    }
    PanelDialog(gs.editTitle, cs, 460, onDismiss) {
        Column(Modifier.padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val shown = pendingImage ?: image.takeIf { hadPhoto && !remove }
            Avatar(name.ifBlank { current }, picked, 104.dp, shown)
            Row(Modifier.padding(top = 12.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("ic_image", if (hasPhoto) gs.photoChange else ps.chooseChip, SinusColors.primary, ::choose)
                if (hasPhoto) Chip("ic_delete", gs.photoRemove, SinusColors.danger) {
                    pending = null
                    pendingImage = null
                    remove = true
                }
            }
            val fieldShape = RoundedCornerShape(SinusColors.radius(16.dp))
            Column(
                Modifier.fillMaxWidth().clip(fieldShape).background(SinusColors.surfaceVariant)
                    .border(1.5.dp, SinusColors.primary.copy(alpha = 0.7f), fieldShape).padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(gs.nameLabel, color = SinusColors.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                BasicTextField(
                    value = value,
                    onValueChange = { if (it.text.length <= LinkFrame.GROUP_NAME_MAX) value = it.copy(text = it.text.replace("\n", " ")) },
                    singleLine = true,
                    textStyle = TextStyle(color = SinusColors.textPrimary, fontSize = 16.sp),
                    cursorBrush = SolidColor(SinusColors.primary),
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp).focusRequester(focus)
                )
            }
            Text(gs.colorLabel, color = SinusColors.textSecondary, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Paper.KeepColour()
                for (hex in AvatarColors.PALETTE) {
                    val selected = hex.equals(picked, ignoreCase = true)
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(ChatFormat.color(hex))
                            .border(2.5.dp, if (selected) SinusColors.textPrimary else Color.Transparent, CircleShape)
                            .clickable { picked = hex }.pointerHoverIcon(PointerIcon.Hand),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) SinusIcon("ic_check", Color.White, Modifier.size(18.dp))
                    }
                }
            }
        }
        DialogButtons(cs, cs.save, SinusColors.primary, changed, onDismiss) {
            onDismiss()
            if (nameChanged || colorChanged || (remove && hadPhoto && pending == null)) {
                store.updateGroup(
                    LinkFrame.GroupUpdate(
                        convId,
                        name = if (nameChanged) name else null,
                        color = if (colorChanged) picked else null,
                        removeAvatar = remove && hadPhoto && pending == null
                    ),
                    if (pending == null) gs.saved else null, gs.failed
                )
            }
            pending?.let { file -> if (!store.groups.changePhoto(convId, file, gs.saved, gs.failed)) store.emit(ChatEvent.Info(ps.photoInvalid)) }
        }
    }
}

@Composable
private fun Chip(icon: String, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(SinusColors.radius(20.dp))).background(SinusColors.surfaceVariant).edge(RoundedCornerShape(SinusColors.radius(20.dp))).clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand).padding(start = 14.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SinusIcon(icon, tint, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = tint, fontSize = 13.5.sp)
    }
}

@Composable
private fun RightsDialog(current: GroupRights, gs: GroupStrings, cs: ContactStrings, onDismiss: () -> Unit, onSave: (GroupRights) -> Unit) {
    var edit by remember { mutableStateOf(current.editSettings) }
    var send by remember { mutableStateOf(current.sendMessages) }
    var add by remember { mutableStateOf(current.addMembers) }
    var call by remember { mutableStateOf(current.callGroup) }
    val next = GroupRights(edit, send, add, call)
    PanelDialog(gs.permissions, cs, 440, onDismiss) {
        Text(gs.permissionsDesc, color = SinusColors.textSecondary, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 6.dp))
        RightRow(gs.permEdit, gs.permEditDesc, edit) { edit = it }
        RightRow(gs.permSend, null, send) { send = it }
        RightRow(gs.permAdd, null, add) { add = it }
        RightRow(gs.permCall, null, call) { call = it }
        DialogButtons(cs, cs.save, SinusColors.primary, next != current, onDismiss) { onSave(next) }
    }
}

@Composable
private fun RightRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 22.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = SinusColors.textPrimary, fontSize = 15.sp)
            if (desc != null) Text(desc, color = SinusColors.textSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(top = 1.dp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = if (Paper.on) paperSwitch() else SwitchDefaults.colors(checkedTrackColor = SinusColors.primary, checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun AddMembersDialog(
    store: ChatStore,
    existing: Set<String>,
    gs: GroupStrings,
    cs: ContactStrings,
    onDismiss: () -> Unit,
    onAdd: (List<String>) -> Unit
) {
    val chats by store.chats.collectAsState()
    val candidates = remember(chats, existing) {
        chats.filter { !it.isGroup && !it.blocked && it.peer.isNotEmpty() && it.peer !in existing }
            .distinctBy { it.peer }.sortedBy { it.title.lowercase() }
    }
    val picked = remember { mutableStateListOf<String>() }
    PanelDialog(gs.addTitle, cs, 460, onDismiss) {
        Text(
            if (candidates.isEmpty()) gs.addNone else gs.addDesc, color = SinusColors.textSecondary, fontSize = 13.5.sp,
            modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 8.dp)
        )
        Column(Modifier.weight(1f, fill = false).heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            for (c in candidates) {
                val on = c.peer in picked
                val photo = rememberAvatar(store, c.id, c.avatarKey.takeIf { c.avatar.isNotEmpty() }.orEmpty())
                Row(
                    Modifier.fillMaxWidth().clickable { if (on) picked.remove(c.peer) else picked.add(c.peer) }
                        .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 22.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(c.title, c.color, 38.dp, photo)
                    Spacer(Modifier.width(12.dp))
                    Text(c.title, color = SinusColors.textPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (on) SinusColors.primary else Color.Transparent)
                            .border(2.dp, if (on) SinusColors.primary else SinusColors.textMuted, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) SinusIcon("ic_check", Color.White, Modifier.size(14.dp))
                    }
                }
            }
        }
        DialogButtons(cs, gs.addButton(picked.size), SinusColors.primary, picked.isNotEmpty(), onDismiss) { onAdd(picked.toList()) }
    }
}

@Composable
private fun LeaveDialog(name: String, gs: GroupStrings, cs: ContactStrings, onDismiss: () -> Unit, onLeave: (Boolean) -> Unit) {
    var silent by remember { mutableStateOf(false) }
    PanelDialog(gs.leaveQ(name), cs, 440, onDismiss) {
        Text(gs.leaveDesc, color = SinusColors.textSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 22.dp))
        Row(
            Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(SinusColors.radius(16.dp)))
                .background(SinusColors.surfaceVariant).edge(RoundedCornerShape(SinusColors.radius(16.dp))).clickable { silent = !silent }.pointerHoverIcon(PointerIcon.Hand)
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SinusIcon("ic_notifications_off", SinusColors.primary, Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(gs.leaveSilent, color = SinusColors.textPrimary, fontSize = 15.sp)
                Text(gs.leaveSilentDesc, color = SinusColors.textSecondary, fontSize = 12.5.sp)
            }
            Switch(
                checked = silent,
                onCheckedChange = { silent = it },
                colors = if (Paper.on) paperSwitch() else SwitchDefaults.colors(checkedTrackColor = SinusColors.primary, checkedThumbColor = Color.White)
            )
        }
        DialogButtons(cs, gs.leave, SinusColors.danger, true, onDismiss) { onLeave(silent) }
    }
}
