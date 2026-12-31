package pl.sinusoide.sinuschat.desktop.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sinusoide.sinuschat.desktop.PhoneLink
import pl.sinusoide.sinuschat.desktop.ai.AiCatalog
import pl.sinusoide.sinuschat.desktop.ai.AiFileState
import pl.sinusoide.sinuschat.desktop.ai.AiStore
import pl.sinusoide.sinuschat.desktop.i18n.ExperimentalStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.chat.MediaActions
import pl.sinusoide.sinuschat.desktop.ui.paperSwitch
import pl.sinusoide.sinuschat.desktop.ui.Paper

private val expOrange: Color get() = SinusColors.ink(Color(0xFFE67E22))
private val expPurple: Color get() = SinusColors.ink(Color(0xFF9B6BE0))
private val expRed: Color get() = SinusColors.ink(Color(0xFFE5484D))

@Composable
internal fun ExperimentalPage(link: PhoneLink, ai: AiStore?, onToast: (String) -> Unit) {
    val chat = LocalChatStrings.current
    val xs = remember(chat) { ExperimentalStrings.of(chat) }
    val aiOn by link.aiEnabled.collectAsState()
    var ask by remember { mutableStateOf<Boolean?>(null) }
    var askDelete by remember { mutableStateOf(false) }

    val phone by link.privacy.collectAsState()
    val notesOn = phone?.notes
    val ns = remember(chat) { pl.sinusoide.sinuschat.desktop.i18n.NotesStrings.of(chat) }
    val active = (if (aiOn) 1 else 0) + (if (notesOn == true) 1 else 0)
    Hero("ic_experimental", expOrange, xs.heroTitle, xs.desc) {
        Pill(xs.activeCount(active, if (notesOn == null) 1 else 2), if (active > 0) SinusColors.primary else SinusColors.textSecondary)
    }

    if (notesOn != null) {
        SectionTitle(ns.section)
        Card {
            SwitchRow("ic_note", SinusColors.ink(Color(0xFFE5A50A)), ns.title, ns.desc, notesOn) { link.setNotes(it) }
        }
    }

    SectionTitle(xs.sectionAi)
    Card {
        val sizes = AiCatalog.MODELS.map { it.file.size / 1_000_000_000.0 }
        fun gb(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)
        Row(
            Modifier.fillMaxWidth().clickable { ask = !aiOn }.pointerHoverIcon(PointerIcon.Hand)
                .padding(start = 14.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile("ic_sinia", expPurple)
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(xs.aiTitle, color = SinusColors.textPrimary, fontSize = 15.5.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        xs.beta, color = expOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(expOrange.copy(alpha = 0x26 / 255f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(
                    xs.aiDesc(gb(sizes.minOrNull() ?: 0.0), gb(sizes.maxOrNull() ?: 0.0)),
                    color = SinusColors.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp)
                )
            }
            Switch(
                checked = aiOn,
                onCheckedChange = { ask = it },
                colors = if (Paper.on) paperSwitch() else SwitchDefaults.colors(
                    checkedTrackColor = SinusColors.primary,
                    checkedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFF2A3A4A),
                    uncheckedThumbColor = Color(0xFF8AA0B8),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
        RowDivider()
        val files = ai?.files?.collectAsState()?.value.orEmpty()
        val ready = AiCatalog.MODELS.filter { files[it.id] is AiFileState.Ready }
        val busy = files.values.any { it is AiFileState.Downloading || it is AiFileState.Queued || it is AiFileState.Verifying }
        val bytes = ready.sumOf { it.file.size }
        val deletable = !aiOn && bytes > 0L
        Row(
            Modifier.fillMaxWidth()
                .then(if (deletable) Modifier.clickable { askDelete = true }.pointerHoverIcon(PointerIcon.Hand) else Modifier)
                .padding(start = 14.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTile("ic_storage", SinusColors.primary)
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(xs.modelsTitle, color = SinusColors.textPrimary, fontSize = 15.5.sp)
                Text(
                    when {
                        bytes <= 0L -> xs.modelsNone
                        aiOn -> xs.modelsTurnOffFirst
                        else -> xs.modelsTapDelete
                    },
                    color = if (deletable) expRed else SinusColors.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (bytes > 0L) Text(MediaActions.formatSize(bytes), color = SinusColors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }

        if (askDelete) {
            ConfirmDialog("ic_delete", expRed, xs.modelsDeleteQ, xs.modelsDeleteDesc(MediaActions.formatSize(bytes)), xs.delete, { askDelete = false }) {
                askDelete = false
                if (busy || ai == null) {
                    onToast(xs.modelsBusy)
                } else {
                    ready.forEach { ai.delete(it) }
                    onToast(xs.modelsDeleted(MediaActions.formatSize(bytes)))
                }
            }
        }
    }

    Text(
        xs.footer, color = SinusColors.textSecondary, fontSize = 13.sp, lineHeight = 18.sp,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 18.dp)
    )

    ask?.let { enable ->
        ConfirmDialog(
            "ic_sinia",
            if (enable) expPurple else SinusColors.textSecondary,
            if (enable) xs.enableQ else xs.disableQ,
            if (enable) xs.enableDesc else xs.disableDesc,
            if (enable) xs.enable else xs.disable,
            { ask = null }
        ) {
            ask = null
            link.setAiEnabled(enable)
        }
    }
}
