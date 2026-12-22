package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.chat.ThemeStore
import pl.sinusoide.sinuschat.desktop.i18n.ChatThemeStrings
import pl.sinusoide.sinuschat.desktop.i18n.ContactStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.File
import pl.sinusoide.sinuschat.desktop.ui.lift

@Composable
internal fun ChatThemeDialog(store: ChatStore, convId: String, otherName: String, cs: ContactStrings, onDismiss: () -> Unit) {
    val chat = LocalChatStrings.current
    val ts = remember(chat) { ChatThemeStrings.of(chat) }
    val all by store.themes.info.collectAsState()
    val custom by store.themes.custom.collectAsState()
    LaunchedEffect(convId) { store.themes.request(convId) }
    val info = all[convId]
    val current = info?.id ?: ThemeStore.NONE
    var scopeFor by remember(convId) { mutableStateOf<Pair<String, File?>?>(null) }

    fun apply(id: String, file: File?, scope: String) {
        onDismiss()
        when (scope) {
            LinkFrame.THEME_BOTH -> store.themes.set(convId, id, scope, file, ts.reqSent, ts.reqFailed)
            LinkFrame.THEME_GROUP -> store.themes.set(convId, id, scope, file, ts.groupDone, ts.failed)
            else -> store.themes.set(convId, id, scope, file, ts.setDone, ts.failed)
        }
    }

    fun choose(id: String, file: File?) {
        if (info?.canGroup == true || info?.direct == true) scopeFor = id to file
        else apply(id, file, LinkFrame.THEME_LOCAL)
    }

    val pick = scopeFor
    if (pick != null) {
        val group = info?.canGroup == true
        PanelDialog(ts.scopeTitle, cs, 440, { scopeFor = null }) {
            Text(
                if (group) ts.scopeGroupDesc else ts.scopeDesc(otherName),
                color = SinusColors.textSecondary, fontSize = 13.5.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 14.dp)
            )
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScopeButton(if (group) ts.scopeGroup else ts.scopeBoth, true) {
                    apply(pick.first, pick.second, if (group) LinkFrame.THEME_GROUP else LinkFrame.THEME_BOTH)
                }
                ScopeButton(ts.scopeLocal, false) { apply(pick.first, pick.second, LinkFrame.THEME_LOCAL) }
            }
        }
        return
    }

    PanelDialog(ts.title, cs, 600, onDismiss) {
        val desc = when {
            info?.canGroup == true -> ts.descGroupAdmin
            info?.direct == true -> ts.descDirect
            else -> ts.descLocal
        }
        Text(desc, color = SinusColors.textSecondary, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 10.dp))
        val incoming = info?.incoming.orEmpty()
        if (incoming.isNotEmpty()) {
            ThemeRequestCard(store, convId, otherName, incoming, ts, Modifier.padding(start = 22.dp, end = 22.dp, bottom = 10.dp))
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ThemeTile(ts.none, null, current == ThemeStore.NONE) { choose(ThemeStore.NONE, null) }
            for (id in ThemeStore.BUILT_IN) {
                val label = ts.label(id) + if (info?.outgoing == id) "\n" + ts.waiting else ""
                ThemeTile(label, ThemeStore.builtInImage(id), current == id, print = themePrint(id)) { choose(id, null) }
            }
            val mine = if (current == ThemeStore.CUSTOM) custom[convId]?.second else null
            ThemeTile(ts.custom, mine, current == ThemeStore.CUSTOM, plus = mine == null, print = themePrint(ThemeStore.CUSTOM)) {
                val file = MediaActions.chooseOpen(ts.chooseImage).firstOrNull() ?: return@ThemeTile
                choose(ThemeStore.CUSTOM, file)
            }
        }
    }
}

@Composable
private fun ScopeButton(label: String, primary: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(SinusColors.radius(22.dp))
    Box(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (primary) SinusColors.primary else Color.Transparent)
            .border(1.dp, if (primary) Color.Transparent else SinusColors.textMuted, shape)
            .clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Hand).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) Color.White else SinusColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ThemeTile(label: String, image: ImageBitmap?, selected: Boolean, plus: Boolean = false, print: androidx.compose.ui.graphics.ColorFilter? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(SinusColors.radius(14.dp))
    Column(
        Modifier.width(96.dp).clip(RoundedCornerShape(SinusColors.radius(16.dp))).clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(88.dp, 176.dp).clip(shape).background(SinusColors.background)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) SinusColors.primary else SinusColors.textMuted.copy(alpha = 0.5f), shape),
            contentAlignment = Alignment.Center
        ) {
            if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = print, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
            else if (plus) SinusIcon("ic_image", SinusColors.textSecondary, Modifier.size(28.dp))
        }
        Text(
            label, color = if (selected) SinusColors.primary else SinusColors.textPrimary, fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center,
            lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
internal fun ThemeRequestCard(store: ChatStore, convId: String, otherName: String, theme: String, ts: ChatThemeStrings, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    Column(
        modifier.widthIn(max = 460.dp).fillMaxWidth().lift(6.dp, shape).clip(shape).background(SinusColors.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SinusIcon("ic_palette", SinusColors.primary, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(ts.reqDesc(otherName, ts.label(theme)), color = SinusColors.textPrimary, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(
                ts.decline, color = SinusColors.textSecondary, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(SinusColors.radius(12.dp)))
                    .clickable { store.themes.respond(convId, false, null, ts.reqFailed) }
                    .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 12.dp, vertical = 8.dp)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.clip(RoundedCornerShape(SinusColors.radius(20.dp))).background(SinusColors.primary)
                    .clickable { store.themes.respond(convId, true, ts.setDone, ts.reqFailed) }
                    .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(ts.accept, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
