@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package pl.sinusoide.sinuschat.desktop.ui.chat

import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.sinusoide.sinuschat.desktop.i18n.DetailStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.icons.SinusIcon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import pl.sinusoide.sinuschat.desktop.ui.lift
import pl.sinusoide.sinuschat.desktop.ui.paper

internal data class ChatExtras(val ttlMs: Long = 0L, val refused: Boolean = false)

internal val LocalChatExtras = compositionLocalOf { ChatExtras() }

@Composable
internal fun HoverTip(modifier: Modifier = Modifier, tip: @Composable () -> Unit, content: @Composable () -> Unit) {
    TooltipArea(
        tooltip = {
            val shape = RoundedCornerShape(SinusColors.radius(10.dp))
            Column(
                Modifier.paper().padding(8.dp).lift(if (SinusColors.palette.backdrop) 0.dp else 8.dp, shape).clip(shape)
                    .background(sheetFill).border(1.dp, sheetStroke, shape)
                    .widthIn(max = 280.dp).padding(horizontal = 10.dp, vertical = 6.dp)
            ) { tip() }
        },
        modifier = modifier,
        delayMillis = 450,
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.TopCenter, alignment = Alignment.TopCenter, offset = DpOffset(0.dp, (-2).dp)
        ),
        content = content
    )
}

@Composable
internal fun TipText(text: String) {
    Text(text, color = SinusColors.textPrimary, fontSize = 12.sp, lineHeight = 17.sp)
}

internal object Countdown {

    private const val MINUTE = 60L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    fun seconds(leftMs: Long): Long = (leftMs.coerceAtLeast(0L) + 999L) / 1000L

    fun text(leftMs: Long, s: DetailStrings): String {
        val total = seconds(leftMs)
        val days = total / DAY
        val hours = total % DAY / HOUR
        val minutes = total % HOUR / MINUTE
        val secs = total % MINUTE
        fun two(n: Long) = n.toString().padStart(2, '0')
        return when {
            days > 0 -> "$days ${s.dayUnit} ${two(hours)} ${s.hourUnit} ${two(minutes)} ${s.minuteUnit}"
            hours > 0 -> "$hours ${s.hourUnit} ${two(minutes)} ${s.minuteUnit} ${two(secs)} ${s.secondUnit}"
            minutes > 0 -> "$minutes ${s.minuteUnit} ${two(secs)} ${s.secondUnit}"
            else -> "$secs ${s.secondUnit}"
        }
    }

    fun nextChange(leftMs: Long): Long {
        val secs = seconds(leftMs)
        val toNextSecond = (leftMs - 1).coerceAtLeast(0L) % 1000L + 1
        return if (secs >= DAY) toNextSecond + secs % MINUTE * 1000L else toNextSecond
    }

    fun icon(leftMs: Long, totalMs: Long): String {
        val part = leftMs.toFloat() / totalMs.coerceAtLeast(1L)
        return when {
            part > 0.9f -> "ic_dm90"
            part > 0.8f -> "ic_dm80"
            part > 0.6f -> "ic_dm60"
            part > 0.5f -> "ic_dm50"
            part > 0.4f -> "ic_dm40"
            part > 0.2f -> "ic_dm20"
            else -> "ic_dm10"
        }
    }

    fun moment(at: Long, s: DetailStrings): String {
        val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        return if (ChatFormat.date(at) == ChatFormat.date(System.currentTimeMillis())) time
        else "${ChatFormat.dayLabel(ChatFormat.date(at), s.locale)}, $time"
    }
}

@Composable
internal fun ExpiryTimer(expiresAt: Long, sentAt: Long, color: Color) {
    val chat = LocalChatStrings.current
    val s = remember(chat) { DetailStrings.of(chat) }
    val ttl = LocalChatExtras.current.ttlMs
    val total = if (ttl > 0L) ttl else expiresAt - sentAt
    val left by produceState((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L), expiresAt) {
        while (true) {
            val now = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
            value = now
            if (now <= 0L) break
            delay(Countdown.nextChange(now))
        }
    }
    HoverTip(tip = { TipText(s.disappears(Countdown.moment(expiresAt, s))) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SinusIcon(Countdown.icon(left, total), color, Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                Countdown.text(left, s), color = color, maxLines = 1, softWrap = false,
                style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
internal fun ReactorsTip(rows: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((emoji, name) in rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                Text(name, color = SinusColors.textPrimary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
