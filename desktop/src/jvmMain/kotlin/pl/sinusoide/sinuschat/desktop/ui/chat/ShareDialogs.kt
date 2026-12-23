package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.sinusoide.sinuschat.desktop.call.Cameras
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.ShareStrings
import pl.sinusoide.sinuschat.desktop.system.PcLocation
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.anim.SineLoader
import pl.sinusoide.sinuschat.desktop.ui.call.VideoView
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import pl.sinusoide.sinuschat.link.GeoPoint
import java.awt.image.BufferedImage
import java.util.concurrent.Executors

internal enum class Sharing { CAMERA, PLACE }

private val cameraThread = Executors.newSingleThreadExecutor { r -> Thread(r, "aparat").apply { isDaemon = true } }

private class CameraFrame(val image: ImageBitmap, val rotation: Int)

private fun upright(shot: CameraFrame): BufferedImage {
    val source = shot.image.toAwtImage()
    val turned = shot.rotation % 180 != 0
    val out = BufferedImage(if (turned) source.height else source.width, if (turned) source.width else source.height, BufferedImage.TYPE_INT_RGB)
    val g = out.createGraphics()
    g.translate(out.width / 2.0, out.height / 2.0)
    g.rotate(Math.toRadians(shot.rotation.toDouble()))
    g.drawImage(source, -source.width / 2, -source.height / 2, null)
    g.dispose()
    return out
}

@Composable
internal fun CameraDialog(open: Boolean, onDismiss: () -> Unit, onPhoto: (BufferedImage) -> Unit) {
    val s = LocalChatStrings.current
    val t = remember(s) { ShareStrings.of(s) }
    var shot by remember { mutableStateOf<CameraFrame?>(null) }
    var failed by remember { mutableStateOf(false) }
    var taken by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    DisposableEffect(open) {
        val feed = if (open) Cameras.open() else null
        if (feed != null) cameraThread.execute {
            if (!feed.start { image, rotation -> shot = CameraFrame(image, rotation) }) failed = true
        }
        onDispose { if (feed != null) cameraThread.execute(feed::close) }
    }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    DialogCard(640, 620) {
        Text(
            t.camera, color = SinusColors.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp)
        )
        Box(
            Modifier.focusRequester(focus).focusable().padding(horizontal = 20.dp).weight(1f, fill = false).fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(SinusColors.radius(16.dp))).background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val now = shot
            when {
                now != null -> VideoView(now.image, now.rotation, mirror = true, Modifier.fillMaxSize())
                failed -> Text(
                    t.cameraFailed, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(28.dp)
                )
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SineLoader(Color.White, Modifier.size(34.dp))
                    Text(t.starting, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically
        ) {
            Quiet(s.cancel, onDismiss)
            if (!failed) {
                Spacer(Modifier.width(8.dp))
                Strong(t.shoot, shot != null && !taken) {
                    shot?.let {
                        taken = true
                        onPhoto(upright(it))
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocationDialog(onDismiss: () -> Unit, onSend: (GeoPoint) -> Unit) {
    val s = LocalChatStrings.current
    val t = remember(s) { ShareStrings.of(s) }
    var text by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }
    var meters by remember { mutableStateOf<Int?>(null) }
    val point = remember(text) { GeoPoint.parse(text) }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    fun find() {
        if (searching) return
        searching = true
        denied = false
        missing = false
        scope.launch {
            try {
                when (val r = PcLocation.find()) {
                    is PcLocation.Result.Found -> {
                        text = r.point.toString()
                        meters = r.meters
                    }
                    PcLocation.Result.Denied -> denied = true
                    PcLocation.Result.Failed -> missing = true
                }
            } finally {
                searching = false
            }
        }
    }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    DialogCard(440, 520) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Text(s.location, color = SinusColors.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            if (PcLocation.available) {
                val shape = RoundedCornerShape(SinusColors.radius(16.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 66.dp).clip(shape).background(plate).border(1.dp, SinusColors.border, shape)
                        .clickable(enabled = !searching, role = Role.Button, onClick = ::find)
                        .pointerHoverIcon(if (searching) PointerIcon.Default else PointerIcon.Hand)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(mark.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        if (searching) SineLoader(mark, Modifier.size(26.dp)) else SinusIcon("ic_location", mark, Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (searching) t.searching else t.device, color = SinusColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (denied) t.denied else if (missing) t.notFound else t.deviceNote,
                            color = if (denied || missing) SinusColors.danger else SinusColors.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp
                        )
                    }
                }
                if (denied) Text(
                    t.openSettings, color = mark, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(SinusColors.radius(10.dp)))
                        .clickable(role = Role.Button) { scope.launch { withContext(Dispatchers.IO) { PcLocation.openSettings() } } }
                        .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 6.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(10.dp))
            }
            Field(t.field, text, { text = it.take(300); meters = null }, focus, hide = false, onEnter = { point?.let(onSend) })
            Text(
                when {
                    point != null -> meters?.let { point.toString() + ". " + t.accuracy.format(distance(it)) } ?: point.toString()
                    text.isBlank() -> t.example
                    else -> t.bad
                },
                color = if (point == null && text.isNotBlank()) SinusColors.danger else SinusColors.textSecondary,
                fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically
        ) {
            Quiet(s.cancel, onDismiss)
            Spacer(Modifier.width(8.dp))
            Strong(s.send, point != null) { point?.let(onSend) }
        }
    }
}

private fun distance(meters: Int) = if (meters < 1000) "$meters m" else "${(meters + 500) / 1000} km"

@Composable
private fun Quiet(label: String, onClick: () -> Unit) {
    Text(
        label, color = SinusColors.textSecondary, fontSize = 15.sp,
        modifier = Modifier.clip(RoundedCornerShape(SinusColors.radius(12.dp))).clickable(role = Role.Button, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand).padding(horizontal = 14.dp, vertical = 10.dp)
    )
}

@Composable
private fun Strong(label: String, ready: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(SinusColors.radius(22.dp)))
            .background(if (ready) SinusColors.primary else SinusColors.primary.copy(alpha = 0.4f))
            .clickable(enabled = ready, role = Role.Button, onClick = onClick)
            .pointerHoverIcon(if (ready) PointerIcon.Hand else PointerIcon.Default)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
