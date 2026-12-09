package pl.sinusoide.sinuschat.desktop.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.sinusoide.sinuschat.desktop.PhoneLink
import pl.sinusoide.sinuschat.desktop.call.RingTone
import pl.sinusoide.sinuschat.desktop.i18n.SoundStrings
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import kotlin.math.roundToInt

private val RINGS = listOf("bit", "bit_melodia", "puls")
private val NOTIFS = listOf("fala", "kropla")

@Composable
internal fun SoundPage(link: PhoneLink, ss: SoundStrings) {
    val prefs by link.notifyPrefs.collectAsState()
    val player = remember { RingTone() }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    fun previewRing(key: String, volume: Int) = player.sound(RingTone.soundFor(RingTone.Kind.INCOMING, key), volume, loop = true, maxMs = 7000L)
    fun previewNotif(key: String, volume: Int) = player.sound(RingTone.notifSound(key), volume, loop = false, maxMs = 4000L)

    SectionTitle(ss.sectionRing)
    Card {
        RINGS.forEachIndexed { i, key ->
            if (i > 0) RowDivider()
            val label = when (key) {
                "bit_melodia" -> ss.ringBitMelody
                "puls" -> ss.ringPulse
                else -> ss.ringBit
            }
            SoundOption(label, if (key == "bit") ss.default else null, prefs.ring == key) {
                link.updateNotify { it.copy(ring = key) }
                previewRing(key, prefs.ringVolume)
            }
        }
    }
    VolumeCard(
        ss.volumeRing, "ic_call_speaker_on", "ic_call_speaker_off", prefs.ringVolume, prefs.ringVolumeLast, ss,
        onChange = { v -> link.updateNotify { it.copy(ringVolume = v) } },
        onRemember = { v -> link.updateNotify { it.copy(ringVolumeLast = v) } },
        onPreview = { v -> if (v > 0) previewRing(prefs.ring, v) else player.stop() }
    )
    Note(ss.ringNote)

    SectionTitle(ss.sectionNotif)
    Card {
        NOTIFS.forEachIndexed { i, key ->
            if (i > 0) RowDivider()
            SoundOption(if (key == "kropla") ss.notifDrop else ss.notifWave, if (key == "fala") ss.default else null, prefs.notif == key) {
                link.updateNotify { it.copy(notif = key) }
                previewNotif(key, prefs.notifVolume)
            }
        }
    }
    VolumeCard(
        ss.volumeNotif, "ic_notifications", "ic_notifications_off", prefs.notifVolume, prefs.notifVolumeLast, ss,
        onChange = { v -> link.updateNotify { it.copy(notifVolume = v) } },
        onRemember = { v -> link.updateNotify { it.copy(notifVolumeLast = v) } },
        onPreview = { v -> if (v > 0) previewNotif(prefs.notif, v) else player.stop() }
    )
    Note(ss.volumeNote)
}

@Composable
private fun Note(text: String) {
    Text(
        text, color = SinusColors.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp)
    )
}

@Composable
private fun SoundOption(title: String, badge: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile("ic_play_voice", SinusColors.primary)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = SinusColors.textPrimary, fontSize = 15.5.sp)
            if (badge != null) {
                Text(
                    badge, color = SinusColors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp))
                        .background(SinusColors.primary.copy(alpha = 0x24 / 255f)).padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Box(Modifier.padding(start = 10.dp).size(24.dp).alpha(if (selected) 1f else 0f)) {
            SinusIcon("ic_check", SinusColors.primary, Modifier.size(24.dp))
        }
    }
}

@Composable
private fun VolumeCard(
    title: String,
    iconOn: String,
    iconOff: String,
    value: Int,
    last: Int,
    ss: SoundStrings,
    onChange: (Int) -> Unit,
    onRemember: (Int) -> Unit,
    onPreview: (Int) -> Unit
) {
    var drag by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val shown = drag.roundToInt()
    Box(Modifier.padding(top = 10.dp)) {
        Card {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 16.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(SinusColors.radius(12.dp))).clickable {
                        if (shown > 0) {
                            onRemember(shown)
                            drag = 0f
                            onChange(0)
                            onPreview(0)
                        } else {
                            val back = last.coerceIn(1, 100)
                            drag = back.toFloat()
                            onChange(back)
                            onPreview(back)
                        }
                    }.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    IconTile(if (shown > 0) iconOn else iconOff, SinusColors.primary)
                }
                Text(title, color = SinusColors.textPrimary, fontSize = 15.5.sp, modifier = Modifier.weight(1f))
                Text(ss.percent(shown), color = SinusColors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = drag,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    val v = drag.roundToInt()
                    onChange(v)
                    if (v > 0) onRemember(v)
                    onPreview(v)
                },
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = SinusColors.primary,
                    activeTrackColor = SinusColors.primary,
                    inactiveTrackColor = SinusColors.primary.copy(alpha = 0x40 / 255f),
                    activeTickColor = SinusColors.primary,
                    inactiveTickColor = SinusColors.primary.copy(alpha = 0x40 / 255f)
                ),
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 4.dp).pointerHoverIcon(PointerIcon.Hand)
            )
        }
    }
}
