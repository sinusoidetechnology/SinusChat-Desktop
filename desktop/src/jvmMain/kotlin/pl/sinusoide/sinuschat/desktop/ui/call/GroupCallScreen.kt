package pl.sinusoide.sinuschat.desktop.ui.call

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.sinusoide.sinuschat.desktop.call.CallManager
import pl.sinusoide.sinuschat.desktop.call.GroupCallManager
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.i18n.CallStrings
import pl.sinusoide.sinuschat.desktop.i18n.GroupStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.ui.chat.Avatar
import pl.sinusoide.sinuschat.desktop.ui.chat.avatarKey
import pl.sinusoide.sinuschat.desktop.ui.chat.rememberAvatar
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.LinkFrame
import kotlin.math.ceil
import kotlin.math.sqrt

private val Red = Color(0xFFE5484D)
private val Green = Color(0xFF2FBF71)
private val Dark = Color(0xFF0E1218)
private val TileBg = Color(0xFF1A2230)

private fun groupEndText(reason: String?, s: CallStrings, gs: GroupStrings): String = when (reason) {
    LinkFrame.CALL_ALONE -> gs.endAlone
    LinkFrame.CALL_FORBIDDEN -> gs.endForbidden
    LinkFrame.CALL_ON_PHONE -> gs.endOnPhone
    LinkFrame.CALL_HANGUP -> s.finished
    else -> endText(reason, s)
}

@Composable
fun GroupCallOverlay(store: ChatStore) {
    val calls = store.groupCalls
    val call by calls.state.collectAsState()
    val ring by calls.ring.collectAsState()
    val oneToOne by store.calls.state.collectAsState()
    val s = CallStrings.of(LocalChatStrings.current)
    val gs = GroupStrings.of(LocalChatStrings.current)
    val notice by calls.notice.collectAsState()
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2_500)
            calls.clearNotice()
        }
    }
    val incoming = ring?.takeIf { call == null && oneToOne == null }
    AnimatedVisibility(visible = call != null || incoming != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(250))) {
        val c = call
        Box(
            Modifier.fillMaxSize()
                .background(if (c == null) Color(0x99000000) else Dark)
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
        ) {
            if (c != null) ActiveGroupCall(store, c, s, gs)
            else incoming?.let { IncomingGroupCard(store, it, s, gs) }
            val noticeText = when (notice) {
                GroupCallManager.ERROR_NO_CAMERA -> s.noCamera
                GroupCallManager.ERROR_SHARE -> s.screenFailed
                else -> null
            }
            if (noticeText != null) {
                Text(
                    noticeText, color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
                        .clip(RoundedCornerShape(16.dp)).background(Color(0xCC000000))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun groupImage(store: ChatStore, conv: String): Pair<ImageBitmap?, String?> {
    val chats by store.chats.collectAsState()
    val chat = chats.firstOrNull { it.id == conv }
    return rememberAvatar(store, conv, chat?.avatarKey ?: conv) to chat?.color
}

@Composable
internal fun IncomingGroupCard(store: ChatStore, r: GroupCallManager.Ring, s: CallStrings, gs: GroupStrings) {
    val (image, color) = groupImage(store, r.conv)
    val title = r.title.ifBlank { gs.groupCall }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(360.dp).clip(RoundedCornerShape(28.dp)).background(Dark).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Avatar(title, color, 112.dp, image)
            Spacer(Modifier.height(18.dp))
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            val who = r.starter.ifBlank { gs.groupCall }
            Text(
                if (r.video) gs.incomingVideo(who) else gs.incomingAudio(who), color = Color(0xCCFFFFFF), fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) {
                RoundAction("ic_call_end", s.decline, Red, 64.dp) { store.groupCalls.decline() }
                RoundAction(if (r.video) "ic_call_video_on" else "ic_call_answer", gs.join, Green, 64.dp) {
                    store.groupCalls.join(r.conv, title, r.video)
                }
            }
        }
    }
}

private class TileInfo(val key: String, val name: String, val color: String?, val avatarKey: String, val connected: Boolean, val me: Boolean, val frame: CallManager.RemoteFrame?, val local: ImageBitmap?)

@Composable
internal fun ActiveGroupCall(store: ChatStore, c: GroupCallManager.GroupCallUi, s: CallStrings, gs: GroupStrings) {
    val calls = store.groupCalls
    var picking by remember { mutableStateOf(false) }
    val frames by calls.frames.collectAsState()
    val local by calls.local.collectAsState()
    val groups by store.groups.info.collectAsState()
    val profile by store.profile.collectAsState()
    val info = groups[c.conv]
    val now by produceState(System.currentTimeMillis(), c.connectedAt) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val status = when {
        c.phase == GroupCallManager.Phase.ENDED -> groupEndText(c.endReason, s, gs)
        c.phase == GroupCallManager.Phase.JOINING -> gs.joining
        c.waiting || c.connectedAt == 0L -> gs.waiting
        else -> {
            val secs = ((now - c.connectedAt) / 1000L).coerceAtLeast(0L)
            String.format("%02d:%02d", secs / 60, secs % 60) + " · " + gs.inCall(c.tiles.size + 1)
        }
    }
    val members = info?.members.orEmpty().associateBy { it.hash }
    val myName = profile?.name?.ifBlank { null } ?: gs.you
    val tiles = buildList {
        add(TileInfo("me", gs.you, profile?.color, if (profile?.avatar?.isNotEmpty() == true) LinkFrame.AVATAR_ME else "", true, true, null,
            local?.takeIf { c.cameraOn && !c.sharing }))
        for (t in c.tiles) {
            val m = members[t.hash]
            val name = t.name.ifBlank { m?.name.orEmpty() }.ifBlank { "?" }
            add(TileInfo(t.hash, name, m?.color, if (m?.avatar?.isNotEmpty() == true) t.hash else "", t.connected, false,
                frames[t.hash]?.takeIf { t.videoOn || t.screenOn }, null))
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 142.dp)) {
            Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(c.title.ifBlank { gs.groupCall }, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(status, color = Color(0xE6FFFFFF), fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val n = tiles.size
                val wide = maxWidth > maxHeight
                val cols = if (n <= 1) 1 else if (n == 2) (if (wide) 2 else 1) else ceil(sqrt(n.toDouble())).toInt()
                val rows = ceil(n / cols.toDouble()).toInt().coerceAtLeast(1)
                val gap = 10.dp
                val tileW = (maxWidth - gap * (cols - 1)) / cols
                val tileH = (maxHeight - gap * (rows - 1)) / rows
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)) {
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)) {
                            for (col in 0 until cols) {
                                val i = r * cols + col
                                if (i >= n) break
                                Tile(store, c.conv, tiles[i], if (tiles[i].me) myName else tiles[i].name, tileW, tileH, gs, s)
                            }
                        }
                    }
                }
            }
        }
        if (c.sharing && c.phase != GroupCallManager.Phase.ENDED) {
            Row(
                Modifier.align(Alignment.TopStart).padding(20.dp).clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC2FBF71)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SinusIcon("ic_screen_share", Color.White, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.sharingOn, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (c.phase != GroupCallManager.Phase.ENDED) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
                    .clip(RoundedCornerShape(40.dp)).background(Color(0x33FFFFFF))
                    .padding(horizontal = 26.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToggleAction(if (c.micOn) "ic_mic" else "ic_mic_off", s.mic, !c.micOn) { calls.toggleMic() }
                ToggleAction(if (c.cameraOn) "ic_call_video_on" else "ic_call_video_off", s.camera, false) { calls.toggleCamera() }
                ToggleAction("ic_screen_share", s.screen, c.sharing) {
                    if (c.sharing) calls.stopShare() else if (c.phase == GroupCallManager.Phase.ACTIVE) picking = true
                }
                RoundAction("ic_call_end", s.end, Red, 58.dp) { calls.leave() }
            }
        }
        if (picking && c.phase == GroupCallManager.Phase.ACTIVE) SharePicker(s, { calls.shareTargets() }, { calls.startShare(it) }) { picking = false }
    }
}

@Composable
private fun Tile(store: ChatStore, conv: String, t: TileInfo, label: String, w: Dp, h: Dp, gs: GroupStrings, s: CallStrings) {
    val shape = RoundedCornerShape(18.dp)
    val photo = rememberAvatar(store, conv, t.avatarKey)
    Box(
        Modifier.size(w, h).clip(shape).background(TileBg)
            .border(1.dp, Color(0x22FFFFFF), shape),
        contentAlignment = Alignment.Center
    ) {
        val frame = t.frame
        when {
            t.local != null -> VideoView(t.local, 0, mirror = true, Modifier.fillMaxSize())
            frame != null -> VideoView(frame.image, frame.rotation, mirror = false, Modifier.fillMaxSize())
            else -> {
                val size = min(min(w, h) * 0.42f, 120.dp)
                Avatar(label, t.color, size, photo, ring = TileBg)
            }
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(10.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!t.connected) {
                Text(" · " + s.connecting, color = Color(0xB3FFFFFF), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}
