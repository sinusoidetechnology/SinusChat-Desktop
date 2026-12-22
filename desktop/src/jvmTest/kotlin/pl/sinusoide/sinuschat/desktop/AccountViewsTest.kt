package pl.sinusoide.sinuschat.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.chat.ChatCache
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.i18n.AppLanguage
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalMediaStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalSettingsStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalStrings
import pl.sinusoide.sinuschat.desktop.security.SecretClipboard
import pl.sinusoide.sinuschat.desktop.ui.MainScreen
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.SinusTheme
import pl.sinusoide.sinuschat.desktop.ui.ThemeBackdrop
import pl.sinusoide.sinuschat.desktop.ui.Themes
import pl.sinusoide.sinuschat.desktop.ui.paper
import pl.sinusoide.sinuschat.link.AccountCard
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.LinkFrame
import java.awt.EventQueue
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class AccountViewsTest {

    private val out = File("build/preview").apply { mkdirs() }
    private val own = Clipboard("test")

    private fun <T> onUi(block: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private inner class Screen(val store: ChatStore, lang: AppLanguage = AppLanguage.PL, width: Int = 1180, height: Int = 760) {
        private var clock = 0L
        val scene = onUi {
            ImageComposeScene(width, height, Density(1f), coroutineContext = Dispatchers.Main) {
                SinusTheme {
                    CompositionLocalProvider(
                        LocalStrings provides lang.strings, LocalChatStrings provides lang.chat,
                        LocalMediaStrings provides lang.media, LocalSettingsStrings provides lang.settings
                    ) {
                        Box(Modifier.fillMaxSize().paper().background(SinusColors.background)) {
                            if (SinusColors.palette.backdrop) ThemeBackdrop(Modifier.fillMaxSize())
                            MainScreen(LinkState.Connected("Pixel 8"), store, lang, false, {}, {})
                        }
                    }
                }
            }
        }

        fun run(ms: Long) {
            val end = clock + ms
            while (clock < end) {
                clock += 16
                Thread.sleep(8)
                onUi { scene.render(clock * 1_000_000L) }
            }
        }

        fun shot(name: String) {
            if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
            File(out, "$name.png").writeBytes(onUi { scene.render(clock * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes })
        }

        private fun walk(n: SemanticsNode, all: MutableList<SemanticsNode>) {
            all += n
            n.children.forEach { walk(it, all) }
        }

        fun nodes(): List<SemanticsNode> = onUi { ArrayList<SemanticsNode>().also { all -> scene.semanticsOwners.forEach { walk(it.unmergedRootSemanticsNode, all) } } }

        fun labels(n: SemanticsNode): List<String> =
            n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

        fun find(label: String): List<SemanticsNode> = nodes().filter { label in labels(it) }.let { hits -> onUi { hits.sortedBy { it.boundsInRoot.top } } }

        fun has(label: String) = find(label).isNotEmpty()

        fun shows(part: String) = nodes().any { n ->
            labels(n).any { part in it } || n.config.getOrNull(SemanticsProperties.EditableText)?.text?.contains(part) == true
        }

        fun click(label: String, index: Int = 0) {
            val hits = find(label)
            val at = onUi { (if (index < 0) hits[hits.size + index] else hits[index]).boundsInRoot.center }
            press(at)
        }

        fun press(at: Offset) {
            onUi { scene.sendPointerEvent(PointerEventType.Move, at) }
            run(32)
            onUi { scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary) }
            run(32)
            onUi { scene.sendPointerEvent(PointerEventType.Release, at, buttons = PointerButtons(), button = PointerButton.Primary) }
            run(400)
        }

        fun put(label: String, text: String) {
            val field = nodes().first { label in labels(it) && it.config.getOrNull(SemanticsActions.SetText) != null }
            onUi { field.config[SemanticsActions.SetText].action!!.invoke(androidx.compose.ui.text.AnnotatedString(text)) }
            run(64)
        }

        fun key(key: Key) {
            for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) {
                onUi { scene.sendKeyEvent(KeyEvent(key, type)) }
                run(32)
            }
            run(400)
        }

        fun close() = onUi { scene.close() }
    }

    private val clip = AppLanguage.PL.media.attach
    private val me = "e".repeat(64)
    private val ania = "a".repeat(64)
    private val conv = "${ania}_$me"

    private fun store(): ChatStore {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-views").toString())
        val link = PhoneLink(object : Discovery {
            override fun start() {}
            override fun refresh() {}
            override fun candidates() = emptyList<Discovery.Candidate>()
            override fun stop() {}
        })
        val store = ChatStore(link, ChatCache(Files.createTempDirectory("sinuschat-cache").toFile()))
        val now = System.currentTimeMillis()
        val deliver = link.frameListener!!
        deliver(LinkFrame.Chats(listOf(
            ChatSummary(conv, "Ania", peer = ania, color = "#E0578B", lastKind = ChatMessage.KIND_ACCOUNT, lastText = "Konto", lastAt = now, online = true),
            ChatSummary("b_me", "Bartek", color = "#E67E22", lastKind = ChatMessage.KIND_VANISHED, lastAt = now - 100_000),
            ChatSummary("c_me", "Mama", color = "#9B6BE0", lastKind = ChatMessage.KIND_ACCOUNT, lastFromMe = true, lastStatus = "read", lastAt = now - 200_000)
        )))
        store.open(conv)
        deliver(LinkFrame.Messages(conv, listOf(
            ChatMessage("theirs", conv, ania, at = now - 90_000, kind = ChatMessage.KIND_ACCOUNT, text = "Zaktualizuj SinusChat",
                account = AccountCard(AccountCard.EMAIL, "ania.kowalska@example.com", "Tajne-Haslo.1")),
            ChatMessage("text", conv, me, mine = true, at = now - 80_000, text = "Dzięki, a serwer?", status = "read"),
            ChatMessage("server", conv, ania, at = now - 70_000, kind = ChatMessage.KIND_ACCOUNT,
                account = AccountCard(AccountCard.NAME, "root", fileName = "serwer produkcyjny klucz prywatny do logowania.pem", fileSize = 411)),
            ChatMessage("mine", conv, me, mine = true, at = now - 60_000, kind = ChatMessage.KIND_ACCOUNT, status = "delivered",
                account = AccountCard(AccountCard.PHONE, "+48 600 700 800", "0000"))
        ), LinkFrame.MODE_LATEST, more = false))
        return store
    }

    @AfterTest
    fun reset() {
        SecretClipboard.override = null
        onUi { SinusColors.palette = Themes.dark }
    }

    @Test
    fun boxOpensOnClickAndPasswordNeedsTheEye() {
        SecretClipboard.override = own
        val store = store()
        val s = Screen(store, height = 1200)
        try {
            s.run(600)
            assertEquals(3, s.find("Kliknij, aby zobaczyć").size)
            for (secret in listOf("Tajne-Haslo.1", "ania.kowalska@example.com", "root", "+48 600 700 800", "0000", "logowania.pem", "Zaktualizuj")) assertTrue(!s.shows(secret), secret)
            s.shot("account-closed")

            s.click("Kliknij, aby zobaczyć")
            assertTrue(s.has("ania.kowalska@example.com"))
            assertTrue(!s.shows("Tajne-Haslo.1"))
            assertTrue(s.has("Hasło ukryte"))

            s.click("Kopiuj: Hasło")
            assertEquals("Tajne-Haslo.1", own.getData(DataFlavor.stringFlavor))
            assertTrue(!s.shows("Tajne-Haslo.1"))
            s.click("Kopiuj: E-mail")
            assertEquals("ania.kowalska@example.com", own.getData(DataFlavor.stringFlavor))

            s.click("Pokaż hasło")
            assertTrue(s.has("Tajne-Haslo.1"))
            s.click("Kliknij, aby zobaczyć")
            assertTrue(s.shows("logowania.pem"))
            assertEquals(1, s.find("Kopiuj: Hasło").size)
            s.shot("account-open")

            s.click("Kliknij, aby ukryć")
            assertTrue(!s.shows("Tajne-Haslo.1") && !s.shows("ania.kowalska"))
            s.click("Kliknij, aby zobaczyć")
            assertTrue(!s.shows("Tajne-Haslo.1") && s.has("Hasło ukryte"))
            s.click("Pokaż hasło")
            assertTrue(s.has("Tajne-Haslo.1"))
            store.coverSecrets()
            s.run(400)
            assertTrue(!s.shows("Tajne-Haslo.1") && !s.shows("ania.kowalska") && !s.shows("logowania.pem"))
        } finally {
            s.close()
        }
    }

    @Test
    fun formSendsAnAccountFromTheMenu() {
        val store = store()
        val s = Screen(store)
        try {
            s.run(600)
            s.click(clip)
            assertTrue(s.has("Plik"))
            s.shot("account-menu")
            s.key(Key.Escape)
            assertTrue(!s.has("Plik"))
            s.click(clip)
            s.click("Konto", -1)
            assertTrue(s.has("Numer telefonu"))
            s.shot("account-form-empty")
            s.click("E-mail", -1)
            s.put("E-mail", "jan@example.com")
            s.put("Hasło", "Sekret 7")
            s.click("Pokaż hasło", -1)
            s.shot("account-form")
            s.key(Key.Enter)
            assertTrue(!s.has("Numer telefonu"))
            val sent = store.messages.value.last()
            assertEquals(ChatMessage.KIND_ACCOUNT, sent.kind)
            assertEquals(AccountCard(AccountCard.EMAIL, "jan@example.com", "Sekret 7"), sent.account)
            assertTrue(!s.shows("Sekret 7") && !s.shows("jan@example.com"))
            assertEquals(4, s.find("Kliknij, aby zobaczyć").size)

            s.click(clip)
            s.click("Konto", -1)
            s.put("Nazwa", "ktoś")
            s.press(Offset(700f, 20f))
            assertTrue(s.has("Numer telefonu"))
            s.key(Key.Escape)
            assertTrue(!s.has("Numer telefonu"))
            s.click(clip)
            s.click("Konto", -1)
            assertTrue(!s.shows("ktoś"))
            s.press(Offset(700f, 20f))
            assertTrue(!s.has("Numer telefonu"))
            assertEquals(5, store.messages.value.size)
        } finally {
            s.close()
        }
    }

    @Test
    fun looksInEveryTheme() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        for (key in listOf("flow", "light", "retro", "paper")) {
            onUi { SinusColors.palette = Themes.of(key) }
            val s = Screen(store())
            try {
                s.run(600)
                s.click("Kliknij, aby zobaczyć")
                s.click("Pokaż hasło")
                s.click("Kliknij, aby zobaczyć")
                s.click("Kliknij, aby zobaczyć")
                s.shot("account-$key-open")
                s.click(clip)
                s.shot("account-$key-menu")
                s.click("Konto", -1)
                s.put("Nazwa", "root")
                s.shot("account-$key-form")
                s.click("Identyfikator", -1)
                s.shot("account-$key-key")
            } finally {
                s.close()
            }
        }
        onUi { SinusColors.palette = Themes.dark }
        for (lang in listOf(AppLanguage.EN, AppLanguage.CS, AppLanguage.UK, AppLanguage.DE, AppLanguage.ZH)) {
            val a = pl.sinusoide.sinuschat.desktop.i18n.AccountStrings.of(lang.chat)
            val s = Screen(store(), lang)
            try {
                s.run(600)
                s.click(a.tap)
                s.click(lang.media.attach)
                s.click(a.title, -1)
                s.click(a.key, -1)
                s.shot("account-lang-${lang.name.lowercase()}")
            } finally {
                s.close()
            }
        }
    }
}
