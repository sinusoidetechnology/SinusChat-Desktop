package pl.sinusoide.sinuschat.desktop.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sinusoide.sinuschat.desktop.i18n.GuardStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.ThemeBackdrop
import pl.sinusoide.sinuschat.desktop.ui.settings.ConfirmDialog

@Composable
fun BrokenLockScreen(onRetry: () -> Unit, onReset: () -> Unit) {
    val g = GuardStrings.of(LocalChatStrings.current)
    var asking by remember { mutableStateOf(false) }
    val still = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(SinusColors.backgroundSolid).clickable(still, null) {}) {
        if (SinusColors.palette.backdrop) ThemeBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LockRing(danger = true, success = false, shake = 0)
            Text(
                g.title, color = SinusColors.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp)
            )
            Text(
                g.desc, color = SinusColors.textSecondary, fontSize = 14.5.sp, lineHeight = 21.sp,
                textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 460.dp).padding(top = 8.dp, bottom = 22.dp)
            )
            val shape = RoundedCornerShape(SinusColors.radius(28.dp))
            Box(
                Modifier.widthIn(max = 380.dp).fillMaxWidth().clip(shape).background(SinusColors.primary)
                    .clickable(onClick = onRetry).pointerHoverIcon(PointerIcon.Hand).padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(g.retry, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { asking = true }, modifier = Modifier.padding(top = 10.dp).pointerHoverIcon(PointerIcon.Hand)) {
                Text(g.reset, color = SinusColors.danger, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (asking) {
        ConfirmDialog("ic_danger", SinusColors.danger, g.resetTitle, g.resetDesc, g.resetAction, onDismiss = { asking = false }) {
            asking = false
            onReset()
        }
    }
}
