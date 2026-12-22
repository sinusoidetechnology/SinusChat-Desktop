package pl.sinusoide.sinuschat.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.chat.ChatEvent
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.chat.MediaVault
import pl.sinusoide.sinuschat.desktop.i18n.AppLanguage
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalMediaStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalSettingsStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalStrings
import pl.sinusoide.sinuschat.desktop.ui.MainScreen
import pl.sinusoide.sinuschat.desktop.ui.SinusTheme
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.LinkFrame
import java.awt.EventQueue
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class DetailGesturesTest {

    private val out = File("build/preview").apply { mkdirs() }
    private var clock = 0L

    private fun <T> onUi(block: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun ImageComposeScene.run(ms: Long) {
        val end = clock + ms
        while (clock < end) {
            clock += 16
            Thread.sleep(16)
            onUi { render(clock * 1_000_000L) }
        }
    }

    private fun ImageComposeScene.shot(name: String) =
        File(out, "$name.png").writeBytes(onUi { render(clock * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes })

    private fun ImageComposeScene.press(at: Offset, to: Offset = at, button: PointerButton = PointerButton.Primary) {
        val held = PointerButtons(isPrimaryPressed = button == PointerButton.Primary, isSecondaryPressed = button == PointerButton.Secondary)
        onUi { sendPointerEvent(PointerEventType.Move, at) }
        run(32)
        onUi { sendPointerEvent(PointerEventType.Press, at, buttons = held, button = button) }
        run(32)
        if (to != at) for (i in 1..8) {
            onUi { sendPointerEvent(PointerEventType.Move, at + (to - at) * (i / 8f), buttons = held) }
            run(16)
        }
        onUi { sendPointerEvent(PointerEventType.Release, to, buttons = PointerButtons(), button = button) }
        run(48)
    }

    private fun silence(seconds: Int): ByteArray {
        val format = AudioFormat(16_000f, 16, 1, true, false)
        val data = ByteArray(16_000 * 2 * seconds)
        val target = ByteArrayOutputStream()
        AudioSystem.write(AudioInputStream(ByteArrayInputStream(data), format, 16_000L * seconds), AudioFileFormat.Type.WAVE, target)
        return target.toByteArray()
    }

    @Test
    fun detailsAnswerClicks() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-gestures").toString())
        val link = PhoneLink(object : Discovery {
            override fun start() {}
            override fun refresh() {}
            override fun candidates() = emptyList<Discovery.Candidate>()
            override fun stop() {}
        })
        val store = ChatStore(link)
        val events = CopyOnWriteArrayList<ChatEvent>()
        CoroutineScope(Dispatchers.Default).launch { store.events.collect { events += it } }
        val deliver = link.frameListener!!
        val now = System.currentTimeMillis()
        val ania = "a".repeat(64)
        val me = "e".repeat(64)
        val conv = "${ania}_$me"
        val source = (1..30).joinToString("\n") { "val wiersz$it = \"tekst $it\" // uwaga" }
        deliver(LinkFrame.Chats(listOf(ChatSummary(conv, "Ania", peer = ania, color = "#E0578B", lastAt = now))))
        store.open(conv)
        store.media.vault.put(MediaVault.fileKey("file"), source.toByteArray(), MediaVault.Meta(conv, ChatMessage.KIND_FILE))
        deliver(LinkFrame.Messages(conv, listOf(
            ChatMessage("file", conv, ania, kind = ChatMessage.KIND_FILE, fileName = "Generator.kt", size = source.length.toLong(), at = now - 30_000),
            ChatMessage("voice", conv, ania, kind = ChatMessage.KIND_VOICE, durationMs = 60_000, at = now - 20_000),
            ChatMessage("text", conv, ania, text = "Reakcja", at = now - 10_000, reactions = mapOf(ania to "\uD83D\uDC4D"))
        ), LinkFrame.MODE_LATEST, more = false))
        assertTrue(store.voice.play("voice", silence(60)))

        val scene = onUi {
            ImageComposeScene(1180, 760, Density(1f), coroutineContext = Dispatchers.Main) {
                SinusTheme {
                    CompositionLocalProvider(
                        LocalStrings provides AppLanguage.PL.strings, LocalChatStrings provides AppLanguage.PL.chat,
                        LocalMediaStrings provides AppLanguage.PL.media, LocalSettingsStrings provides AppLanguage.PL.settings
                    ) { MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {}) }
                }
            }
        }
        try {
            scene.run(600)
            scene.shot("gestures-start")
            val points = System.getenv("SINUSCHAT_POINTS")?.split(';')?.map { p -> p.split(',').let { Offset(it[0].toFloat(), it[1].toFloat()) } } ?: return
            val (from, to, reaction, chevron) = points
            scene.press(from, to)
            val position = store.voice.state.value
            println("VOICE after drag: ${position?.positionMs} playing=${position?.playing}")
            assertTrue(position != null && position.playing && position.positionMs in 50_000..58_000)
            store.voice.toggle("voice")
            Thread.sleep(150)
            val paused = store.voice.positionNow("voice")!!
            scene.press(from, button = PointerButton.Secondary)
            assertEquals(paused, store.voice.positionNow("voice"))
            scene.shot("gestures-menu")
            scene.press(Offset(357f, 30f))
            scene.run(400)
            scene.shot("gestures-closed")
            scene.press(reaction)
            scene.run(200)
            scene.shot("gestures-reaction")
            assertTrue(events.any { it is ChatEvent.SendFailed })
            scene.press(chevron)
            scene.run(900)
            scene.shot("gestures-code")
        } finally {
            store.voice.stop()
            onUi { scene.close() }
        }
    }
}
