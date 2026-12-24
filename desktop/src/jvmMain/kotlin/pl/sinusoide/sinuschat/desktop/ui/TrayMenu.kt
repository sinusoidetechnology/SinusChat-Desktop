package pl.sinusoide.sinuschat.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import pl.sinusoide.sinuschat.desktop.ui.chat.Avatar
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import java.awt.Point
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent

class AppTray {
    @Volatile private var icon: TrayIcon? = null

    class Popup(val id: Long, val title: String, val text: String, val conv: String?, val reply: Boolean = false)

    private var seq = 0L
    private val _popups = kotlinx.coroutines.flow.MutableStateFlow<List<Popup>>(emptyList())
    val popups: kotlinx.coroutines.flow.StateFlow<List<Popup>> = _popups

    @Volatile var sound: (() -> Unit)? = null

    fun notify(title: String, text: String, conv: String? = null, silent: Boolean = false, reply: Boolean = false) {
        synchronized(this) {
            _popups.value = (_popups.value.filter { conv == null || it.conv != conv } + Popup(++seq, title, text, conv, reply && conv != null)).takeLast(3)
        }
        if (!silent) runCatching { sound?.invoke() }
    }

    fun dismiss(id: Long) {
        synchronized(this) { _popups.value = _popups.value.filter { it.id != id } }
    }

    fun clear() {
        synchronized(this) { _popups.value = emptyList() }
    }

    internal fun attach(i: TrayIcon?) {
        icon = i
    }
}

@Composable
fun AppTrayIcon(tray: AppTray, painter: Painter, tooltip: String, onOpen: () -> Unit, onMenu: (Point) -> Unit) {
    val open by rememberUpdatedState(onOpen)
    val menu by rememberUpdatedState(onMenu)
    DisposableEffect(Unit) {
        if (!runCatching { SystemTray.isSupported() }.getOrDefault(false)) return@DisposableEffect onDispose { }
        val system = SystemTray.getSystemTray()
        val d = system.trayIconSize
        val image = painter.toAwtImage(Density(1f), LayoutDirection.Ltr, Size(d.width * 2f, d.height * 2f))
        val trayIcon = TrayIcon(image, tooltip).apply { isImageAutoSize = true }
        var lastMenu = 0L
        trayIcon.addActionListener { javax.swing.SwingUtilities.invokeLater { open() } }
        trayIcon.addMouseListener(object : MouseAdapter() {
            private fun popup(e: MouseEvent) {
                val now = System.currentTimeMillis()
                if (now - lastMenu < 300) return
                lastMenu = now
                val at = e.locationOnScreen
                javax.swing.SwingUtilities.invokeLater { menu(at) }
            }
            override fun mousePressed(e: MouseEvent) {
                if (e.isPopupTrigger) popup(e)
            }
            override fun mouseReleased(e: MouseEvent) {
                if (e.isPopupTrigger || e.button == MouseEvent.BUTTON3) popup(e)
                else if (e.button == MouseEvent.BUTTON1 && e.clickCount == 1) javax.swing.SwingUtilities.invokeLater { open() }
            }
        })
        runCatching { system.add(trayIcon) }
        tray.attach(trayIcon)
        onDispose {
            tray.attach(null)
            runCatching { system.remove(trayIcon) }
        }
    }
}

class TrayMenuItem(val icon: String, val label: String, val danger: Boolean = false, val onClick: () -> Unit)

private val MENU_WIDTH = 284.dp
private const val ITEM_HEIGHT = 42
private const val HEADER_HEIGHT = 68

@Composable
fun TrayMenu(
    at: Point,
    name: String,
    color: String?,
    photo: ImageBitmap?,
    status: String,
    online: Boolean,
    items: List<TrayMenuItem>,
    onDismiss: () -> Unit
) {
    val height = (HEADER_HEIGHT + 13 + items.size * ITEM_HEIGHT + 12 + 16).dp
    val position = remember(at, items.size) { place(at, MENU_WIDTH, height) }
    val state = rememberDialogState(position = position, size = DpSize(MENU_WIDTH, height))
    DialogWindow(
        onCloseRequest = onDismiss,
        state = state,
        title = "SinusChat",
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = true,
        onPreviewKeyEvent = { if (it.key == Key.Escape) { onDismiss(); true } else false }
    ) {
        DisposableEffect(window) {
            val listener = object : java.awt.event.WindowAdapter() {
                override fun windowLostFocus(e: java.awt.event.WindowEvent?) = onDismiss()
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }
        LaunchedEffect(Unit) {
            val p = placePoint(at, window.width, window.height)
            window.setLocation(p.x, p.y)
            window.toFront()
            window.requestFocus()
        }
        TrayMenuContent(name, color, photo, status, online, items, onDismiss)
    }
}

@Composable
fun TrayMenuContent(
    name: String,
    color: String?,
    photo: ImageBitmap?,
    status: String,
    online: Boolean,
    items: List<TrayMenuItem>,
    onDismiss: () -> Unit
) {
    val shape = RoundedCornerShape(SinusColors.radius(14.dp))
    Box(Modifier.fillMaxSize().paper().padding(8.dp)) {
        Column(
            Modifier.fillMaxSize().lift(10.dp, shape).clip(shape).background(SinusColors.card)
                .border(1.dp, SinusColors.border, shape).padding(vertical = 6.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().height(HEADER_HEIGHT.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(name, color, 40.dp, photo)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = SinusColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (online) SinusColors.online else SinusColors.textSecondary))
                        Spacer(Modifier.width(6.dp))
                        Text(status, color = SinusColors.textSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(SinusColors.divider))
            for (item in items) TrayRow(item, onDismiss)
        }
    }
}

@Composable
private fun TrayRow(item: TrayMenuItem, onDismiss: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val tint = if (item.danger) SinusColors.danger else SinusColors.textPrimary
    Row(
        Modifier.fillMaxWidth().height(ITEM_HEIGHT.dp).padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(SinusColors.radius(10.dp)))
            .background(if (hovered) (if (item.danger) SinusColors.danger.copy(alpha = 0.12f) else SinusColors.surfaceVariant) else Color.Transparent)
            .hoverable(hover)
            .clickable(interactionSource = hover, indication = null) {
                onDismiss()
                item.onClick()
            }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SinusIcon(item.icon, if (item.danger) SinusColors.danger else SinusColors.textSecondary, Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(item.label, color = tint, fontSize = 14.sp)
    }
}

private fun place(at: Point, width: Dp, height: Dp): WindowPosition {
    val p = placePoint(at, width.value.toInt(), height.value.toInt())
    return WindowPosition(p.x.dp, p.y.dp)
}

private fun placePoint(at: Point, w: Int, h: Int): Point {
    val configs = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration }
    val pointer = runCatching { java.awt.MouseInfo.getPointerInfo()?.location }.getOrNull()
    val p = listOfNotNull(pointer, at).firstOrNull { pt -> configs.any { it.bounds.contains(pt) } } ?: pointer ?: at
    val gc = configs.firstOrNull { it.bounds.contains(p) }
        ?: java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
    val b = gc.bounds
    val ins = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
    val left = b.x + ins.left
    val top = b.y + ins.top
    val right = b.x + b.width - ins.right
    val bottom = b.y + b.height - ins.bottom
    val gap = 4
    val x: Int
    val y: Int
    when {
        ins.left > maxOf(ins.right, ins.top, ins.bottom) -> {
            x = left + gap
            y = (p.y - h / 2).coerceIn(top, bottom - h)
        }
        ins.right > maxOf(ins.left, ins.top, ins.bottom) -> {
            x = right - w - gap
            y = (p.y - h / 2).coerceIn(top, bottom - h)
        }
        ins.top > ins.bottom -> {
            x = (p.x - w / 2).coerceIn(left, right - w)
            y = top + gap
        }
        else -> {
            x = (p.x - w / 2).coerceIn(left, right - w)
            y = bottom - h - gap
        }
    }
    return Point(x, y)
}
