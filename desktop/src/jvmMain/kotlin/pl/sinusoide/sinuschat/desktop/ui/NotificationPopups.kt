package pl.sinusoide.sinuschat.desktop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import kotlinx.coroutines.delay
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon

private const val CARD_W = 360
private const val CARD_H = 84
private const val GAP = 10
private const val MARGIN = 14
private const val SHOW_MS = 6000L
private const val REPLY_H = 52

class PopupLabels(val close: String, val reply: String, val hint: String, val send: String)

@Composable
fun NotificationPopups(tray: AppTray, icon: Painter, labels: PopupLabels, onReply: (String, String) -> Unit, onOpen: (String?) -> Unit) {
    val popups by tray.popups.collectAsState()
    var replying by remember { mutableStateOf<Long?>(null) }
    if (popups.isEmpty()) {
        replying = null
        return
    }
    val count = popups.size
    val active = replying?.takeIf { id -> popups.any { it.id == id } }
    Window(
        create = {
            ComposeWindow().apply {
                type = java.awt.Window.Type.UTILITY
                isUndecorated = true
                isTransparent = true
                isAlwaysOnTop = true
                focusableWindowState = false
                isResizable = false
                title = "SinusChat"
            }
        },
        dispose = { w: ComposeWindow ->
            pl.sinusoide.sinuschat.desktop.security.CaptureShield.unregister(w)
            w.dispose()
        },
        update = { w: ComposeWindow ->
            val area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
            val width = CARD_W + MARGIN * 2
            val height = (count * CARD_H + (count - 1) * GAP + MARGIN * 2) + if (active != null) REPLY_H else 0
            val wantFocus = active != null
            if (w.focusableWindowState != wantFocus) {
                w.focusableWindowState = wantFocus
                if (wantFocus) {
                    w.toFront()
                    w.requestFocus()
                }
            }
            w.setSize(width, height)
            w.setLocation(area.x + area.width - width, area.y + area.height - height)
            if (!w.isVisible) {
                w.isVisible = true
                pl.sinusoide.sinuschat.desktop.security.CaptureShield.register(w)
            }
        }
    ) {
        SinusTheme {
            Column(
                Modifier.fillMaxSize().paper().padding(MARGIN.dp),
                verticalArrangement = Arrangement.spacedBy(GAP.dp, Alignment.Bottom)
            ) {
                for (p in popups) {
                    key(p.id) {
                        PopupCard(
                            p, icon, labels, p.id == active,
                            onReplyStart = { replying = p.id },
                            onSend = { text ->
                                p.conv?.let { onReply(it, text) }
                                replying = null
                                tray.dismiss(p.id)
                            },
                            onClose = {
                                if (replying == p.id) replying = null
                                tray.dismiss(p.id)
                            }
                        ) {
                            replying = null
                            tray.dismiss(p.id)
                            onOpen(p.conv)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PopupCard(
    p: AppTray.Popup,
    icon: Painter,
    labels: PopupLabels,
    replying: Boolean,
    onReplyStart: () -> Unit,
    onSend: (String) -> Unit,
    onClose: () -> Unit,
    onOpen: () -> Unit
) {
    var shown by remember { mutableStateOf(false) }
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    LaunchedEffect(Unit) { shown = true }
    LaunchedEffect(hovered, replying) {
        if (!hovered && !replying) {
            delay(SHOW_MS)
            onClose()
        }
    }
    val t by animateFloatAsState(if (shown) 1f else 0f, tween(220))
    val shape = RoundedCornerShape(SinusColors.radius(16.dp))
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = t; translationX = (1f - t) * 40.dp.toPx() }
            .lift(10.dp, shape).clip(shape).background(SinusColors.card).border(1.dp, SinusColors.border, shape)
            .hoverable(hover)
    ) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(icon, null, Modifier.size(40.dp).clip(CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.title, color = SinusColors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(p.text, color = SinusColors.textSecondary, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (p.reply && !replying) Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onReplyStart).pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            SinusIcon("ic_reply", SinusColors.textSecondary, Modifier.size(18.dp), labels.reply)
        }
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClose).pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            SinusIcon("ic_close", SinusColors.textSecondary, Modifier.size(18.dp), labels.close)
        }
    }
    if (replying) ReplyBox(labels, onSend)
    }
}

@Composable
private fun ReplyBox(labels: PopupLabels, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focus.requestFocus() }
    }
    val send = {
        val clean = text.trim()
        if (clean.isNotEmpty()) onSend(clean)
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.weight(1f).clip(RoundedCornerShape(SinusColors.radius(12.dp))).background(SinusColors.background)
                .edge(RoundedCornerShape(SinusColors.radius(12.dp))).padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            if (text.isEmpty()) Text(labels.hint, color = SinusColors.textSecondary, fontSize = 13.5.sp)
            BasicTextField(
                text, { text = it.take(4000) },
                singleLine = true,
                textStyle = TextStyle(color = SinusColors.textPrimary, fontSize = 13.5.sp),
                cursorBrush = SolidColor(SinusColors.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent {
                    if (it.type == KeyEventType.KeyDown && it.key == Key.Enter && !it.isShiftPressed) {
                        send()
                        true
                    } else false
                }
            )
        }
        Box(
            Modifier.padding(start = 6.dp).size(34.dp).clip(CircleShape).background(SinusColors.primary)
                .clickable { send() }.pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            SinusIcon("ic_send", Color.White, Modifier.size(18.dp), labels.send)
        }
    }
}
