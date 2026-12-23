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
    fun titleAndSiteAreShownInTheBox() {
        val store = store()
        val icon = java.io.ByteArrayOutputStream().also {
            val img = java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            img.createGraphics().apply { color = java.awt.Color(0xFF5A00); fillOval(4, 4, 56, 56); dispose() }
            javax.imageio.ImageIO.write(img, "png", it)
        }.toByteArray()
        val s = Screen(store, height = 1000)
        try {
            s.run(600)
            s.click(clip)
            s.click("Konto", -1)
            s.put("Tytuł (opcjonalnie)", "Sklep")
            s.put("Link do strony (opcjonalnie)", "allegro")
            assertTrue(s.has("To nie wygląda na link do strony"))
            assertTrue(!s.has("Pobierz ikonę strony"))
            s.put("Link do strony (opcjonalnie)", "allegro.pl")
            s.run(400)
            assertTrue(s.has("Pobierz ikonę strony"))
            s.shot("account-site-form")
            s.click("Pobierz ikonę strony")
            assertTrue(s.has("Nie udało się pobrać ikony"))
            s.put("Nazwa", "jan")
            s.put("Hasło", "Sekret 7")
            s.click("Wyślij", -1)
            val sent = store.messages.value.last().account!!
            assertEquals("Sklep", sent.title)
            assertEquals("https://allegro.pl", sent.site)

            store.sendAccount(conv, sent.withSite("Sklep z ikoną", sent.site, icon)!!, null)
            s.run(600)
            assertTrue(s.has("Sklep") && s.has("Sklep z ikoną"))
            assertTrue(!s.shows("allegro.pl"))
            s.shot("account-site-closed")
            s.click("Kliknij, aby zobaczyć", -1)
            assertTrue(s.has("https://allegro.pl") && s.has("Otwórz stronę") && s.has("Kopiuj: Link do strony"))
            assertTrue(!s.shows("Sekret 7"))
            s.shot("account-site-open")
        } finally {
            s.close()
        }
    }

    private fun picture(w: Int, h: Int, format: String): ByteArray = java.io.ByteArrayOutputStream().also {
        val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply {
            color = java.awt.Color(0x1E88E5); fillRect(0, 0, w, h)
            color = java.awt.Color(0xE53935); fillRect(0, 0, w, h / 2); dispose()
        }
        javax.imageio.ImageIO.write(img, format, it)
    }.toByteArray()

    private fun rotated(jpeg: ByteArray): ByteArray {
        val tiff = byteArrayOf(0x4D, 0x4D, 0, 42, 0, 0, 0, 8, 0, 1, 1, 0x12, 0, 3, 0, 0, 0, 1, 0, 3, 0, 0, 0, 0, 0, 0)
        val body = "Exif".toByteArray() + byteArrayOf(0, 0) + tiff
        return jpeg.copyOfRange(0, 2) + byteArrayOf(-1, 0xE1.toByte(), 0, (body.size + 2).toByte()) + body + jpeg.copyOfRange(2, jpeg.size)
    }

    @Test
    fun ownImageIsCutTurnedAndSmall() {
        for (source in listOf(picture(4000, 3000, "png"), picture(300, 900, "jpg"), picture(20, 20, "png"))) {
            val made = pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft.ownImage(source)!!
            assertTrue(made.size <= AccountCard.MAX_ICON && pl.sinusoide.sinuschat.link.PictureCheck.isPhoto(made))
            val back = javax.imageio.ImageIO.read(made.inputStream())
            assertEquals(128 to 128, back.width to back.height)
            assertNotNull(AccountCard(login = "jan", password = "x").withSite("", "", made)!!.iconBytes())
        }
        val turned = javax.imageio.ImageIO.read(pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft.ownImage(rotated(picture(400, 400, "jpg")))!!.inputStream())
        val top = java.awt.Color(turned.getRGB(64, 10))
        assertTrue(top.blue > top.red)
        assertNull(pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft.ownImage("to nie obraz".toByteArray()))
        assertNull(pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft.ownImage(ByteArray(0)))
    }

    @Test
    fun ownImageStaysWhenTheLinkChanges() {
        val draft = pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft()
        val made = pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft.ownImage(picture(200, 200, "png"))!!
        draft.takeImage(null)
        assertTrue(draft.imageBad)
        draft.takeImage(made)
        assertTrue(!draft.imageBad && !draft.empty)
        draft.changeSite("allegro.pl")
        draft.changeSite("")
        draft.login = "jan"
        draft.password = "Sekret 7"
        assertTrue(made.contentEquals(draft.card()!!.iconBytes()))
        draft.dropIcon()
        assertNull(draft.card()!!.iconBytes())
    }

    @Test
    fun ownImageLooks() {
        val store = store()
        val made = pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft.ownImage(picture(600, 400, "png"))!!
        val s = Screen(store, height = 1000)
        try {
            s.run(600)
            store.sendAccount(conv, AccountCard(login = "jan", password = "Sekret 7").withSite("Z obrazkiem", "", made)!!, null)
            s.run(600)
            s.click(clip)
            s.click("Konto", -1)
            assertTrue(s.has("Wybierz własny obrazek"))
            s.put("Link do strony (opcjonalnie)", "allegro.pl")
            s.run(400)
            assertTrue(s.has("Wybierz własny obrazek") && s.has("Pobierz ikonę strony"))
            s.shot("account-own-image")
        } finally {
            s.close()
        }
    }

    private class FakeCamera(val works: Boolean) : pl.sinusoide.sinuschat.desktop.call.CameraFeed {
        @Volatile var closed = false
        override fun start(onFrame: (androidx.compose.ui.graphics.ImageBitmap, Int) -> Unit): Boolean {
            if (!works) return false
            val image = androidx.compose.ui.graphics.ImageBitmap(1280, 720)
            val canvas = androidx.compose.ui.graphics.Canvas(image)
            canvas.drawRect(0f, 0f, 1280f, 720f, androidx.compose.ui.graphics.Paint().apply { color = androidx.compose.ui.graphics.Color(0xFF37474F) })
            canvas.drawCircle(Offset(300f, 360f), 200f, androidx.compose.ui.graphics.Paint().apply { color = androidx.compose.ui.graphics.Color(0xFFFFB300) })
            onFrame(image, 0)
            return true
        }
        override fun close() { closed = true }
    }

    @Test
    fun cameraTakesOnePhotoAndTurnsOff() {
        val store = store()
        val cam = FakeCamera(true)
        pl.sinusoide.sinuschat.desktop.call.Cameras.override = { cam }
        val s = Screen(store)
        try {
            s.run(600)
            s.click(clip)
            assertTrue(s.has("Aparat") && s.has("Plik") && s.has("Lokalizacja") && s.has("Konto"))
            s.shot("share-menu")
            s.click("Aparat")
            s.run(500)
            s.shot("share-camera")
            assertTrue(!cam.closed)
            s.click("Zrób zdjęcie")
            s.run(1200)
            assertTrue(cam.closed)
            val staged = store.uploads.staged.value[conv].orEmpty().single()
            assertEquals("image/png", staged.mime)
            assertEquals(1280, javax.imageio.ImageIO.read(staged.file).width)
            store.uploads.unstage(conv, staged.id)
        } finally {
            pl.sinusoide.sinuschat.desktop.call.Cameras.override = null
            s.close()
        }
    }

    @Test
    fun brokenCameraSaysSoAndCloses() {
        val cam = FakeCamera(false)
        pl.sinusoide.sinuschat.desktop.call.Cameras.override = { cam }
        val s = Screen(store())
        try {
            s.run(600)
            s.click(clip)
            s.click("Aparat")
            s.run(500)
            assertTrue(s.shows("Nie można włączyć kamery") && !s.has("Zrób zdjęcie"))
            s.shot("share-camera-broken")
            s.key(Key.Escape)
            s.run(300)
            assertTrue(cam.closed)
        } finally {
            pl.sinusoide.sinuschat.desktop.call.Cameras.override = null
            s.close()
        }
    }

    @Test
    fun placeIsTypedOrFound() {
        val store = store()
        var answer: pl.sinusoide.sinuschat.desktop.system.PcLocation.Result = pl.sinusoide.sinuschat.desktop.system.PcLocation.Result.Denied
        pl.sinusoide.sinuschat.desktop.system.PcLocation.override = { answer }
        val s = Screen(store)
        try {
            s.run(600)
            s.click(clip)
            s.click("Lokalizacja")
            assertTrue(s.has("Pobierz z urządzenia"))
            s.shot("share-place")
            s.put("Współrzędne", "Warszawa")
            assertTrue(s.has("To nie wygląda na współrzędne"))
            s.click("Pobierz z urządzenia")
            s.run(300)
            assertTrue(s.has("Windows nie pozwala aplikacjom na dostęp do lokalizacji") && s.has("Otwórz ustawienia Windows"))
            answer = pl.sinusoide.sinuschat.desktop.system.PcLocation.read("FOUND 52.2297000 21.0122000 35")
            s.click("Pobierz z urządzenia")
            s.run(300)
            assertTrue(s.shows("52.229700, 21.012200") && s.shows("35 m"))
            s.shot("share-place-found")
            s.click("Wyślij", -1)
            s.run(400)
            val sent = store.messages.value.last()
            assertEquals(ChatMessage.KIND_LOCATION, sent.kind)
            assertEquals("52.229700, 21.012200", sent.text)
            assertTrue(!s.has("Pobierz z urządzenia") && s.has("Kliknij, aby otworzyć mapę"))
            s.shot("share-place-sent")
        } finally {
            pl.sinusoide.sinuschat.desktop.system.PcLocation.override = null
            s.close()
        }
    }

    @Test
    fun windowsAnswerIsReadStrictly() {
        val location = pl.sinusoide.sinuschat.desktop.system.PcLocation
        assertTrue(location.read("DENIED\r\n") is pl.sinusoide.sinuschat.desktop.system.PcLocation.Result.Denied)
        for (bad in listOf("", "FAILED", "FOUND", "FOUND a b c", "FOUND 95.0 21.0 5", "FOUND 52.0 21.0", "FOUND 52,0 21,0 5"))
            assertTrue(location.read(bad) is pl.sinusoide.sinuschat.desktop.system.PcLocation.Result.Failed, bad)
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
