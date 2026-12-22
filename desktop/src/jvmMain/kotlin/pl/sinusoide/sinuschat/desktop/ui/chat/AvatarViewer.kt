package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch
import pl.sinusoide.sinuschat.desktop.ui.IconAction
import pl.sinusoide.sinuschat.desktop.ui.anim.Motion
import pl.sinusoide.sinuschat.desktop.ui.paper

private object AvatarViewerWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

@Composable
internal fun AvatarViewer(name: String, colorHex: String?, image: ImageBitmap?, downloadLabel: String, onDownload: () -> Unit, onClose: () -> Unit) {
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val focus = remember { FocusRequester() }
    val shown = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        focus.requestFocus()
        shown.animateTo(1f, tween(260, easing = Motion.enter))
    }
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                shown.animateTo(0f, tween(190, easing = Motion.fade))
                onClose()
            }
        }
    }
    Popup(popupPositionProvider = AvatarViewerWindow, onDismissRequest = close, properties = PopupProperties(focusable = true)) {
        val w = with(density) { window.width.toDp() }
        val h = with(density) { window.height.toDp() }
        Box(
            Modifier.requiredSize(w, h)
                .paper()
                .graphicsLayer { alpha = shown.value }
                .background(Color.Black)
                .focusRequester(focus).focusable()
                .onKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                        close()
                        true
                    } else false
                }
                .clickable(remember { MutableInteractionSource() }, null, onClick = close),
            contentAlignment = Alignment.Center
        ) {
            val scale = Modifier.graphicsLayer {
                val s = 0.9f + 0.1f * shown.value
                scaleX = s
                scaleY = s
            }
            if (image != null) {
                Image(image, name, scale.fillMaxSize(), contentScale = ContentScale.Fit)
            } else {
                Box(scale) { LetterAvatar(name, colorHex, minOf(w, h) * 0.8f) }
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 16.dp).size(48.dp)
                    .clip(CircleShape).background(Color(0x66000000)),
                contentAlignment = Alignment.Center
            ) {
                IconAction("ic_download", downloadLabel, Color.White, onClick = onDownload)
            }
        }
    }
}
