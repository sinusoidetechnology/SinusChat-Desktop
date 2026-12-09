package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.roundToInt

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 8f
private const val DOUBLE_SCALE = 2.5f

class ZoomState {
    var scale by mutableStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)

    val zoomed: Boolean get() = scale > 1.01f

    private fun clamp(o: Offset, s: Float): Offset {
        val mx = size.width * (s - 1f) / 2f
        val my = size.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    fun zoomAt(target: Float, pointer: Offset) {
        val next = target.coerceIn(MIN_SCALE, MAX_SCALE)
        val center = Offset(size.width / 2f, size.height / 2f)
        val p = pointer - center
        val o = (offset - p) * (next / scale) + p
        scale = next
        offset = if (next <= 1.001f) Offset.Zero else clamp(o, next)
    }

    fun pan(delta: Offset) {
        if (!zoomed) return
        offset = clamp(offset + delta, scale)
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ZoomableImage(image: ImageBitmap, modifier: Modifier = Modifier, state: ZoomState = remember(image) { ZoomState() }, onTap: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val anim = remember { Animatable(0f) }
    fun animateTo(target: Float, at: Offset) {
        val from = state.scale
        scope.launch {
            anim.snapTo(0f)
            anim.animateTo(1f, tween(220)) {
                state.zoomAt(from + (target - from) * value, at)
            }
        }
    }
    Box(
        modifier
            .onSizeChanged { state.size = it }
            .onPointerEvent(PointerEventType.Scroll) { e ->
                val change = e.changes.firstOrNull() ?: return@onPointerEvent
                val dy = change.scrollDelta.y
                if (dy == 0f) return@onPointerEvent
                state.zoomAt(state.scale * exp(-dy * 0.18f), change.position)
                change.consume()
            }
            .pointerInput(image) {
                detectTapGestures(
                    onDoubleTap = { at -> animateTo(if (state.zoomed) 1f else DOUBLE_SCALE, at) },
                    onTap = { if (!state.zoomed) onTap() }
                )
            }
            .pointerInput(image) {
                detectDragGestures { change, drag ->
                    if (state.zoomed) {
                        change.consume()
                        state.pan(drag)
                    }
                }
            }
            .pointerHoverIcon(if (state.zoomed) PointerIcon.Hand else PointerIcon.Default)
    ) {
        Image(
            image, null,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = state.scale
                scaleY = state.scale
                translationX = state.offset.x
                translationY = state.offset.y
            },
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
fun ZoomBadge(state: ZoomState, modifier: Modifier = Modifier) {
    if (!state.zoomed) return
    Text(
        "${(state.scale * 100).roundToInt()}%", color = Color.White, fontSize = 13.sp,
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.6f))
            .clickable { state.reset() }.pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
