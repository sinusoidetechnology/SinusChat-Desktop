package pl.sinusoide.sinuschat.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.i18n.AppLanguage
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalStrings
import pl.sinusoide.sinuschat.desktop.ui.MainScreen
import pl.sinusoide.sinuschat.desktop.ui.SearchingScreen
import pl.sinusoide.sinuschat.desktop.ui.SetupActions
import pl.sinusoide.sinuschat.desktop.ui.SetupFlow
import pl.sinusoide.sinuschat.desktop.ui.SetupStep
import pl.sinusoide.sinuschat.desktop.ui.SinusTheme
import pl.sinusoide.sinuschat.desktop.ui.anim.RevealOrigin
import pl.sinusoide.sinuschat.desktop.ui.anim.circleReveal
import pl.sinusoide.sinuschat.desktop.ui.paper
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.LinkFrame
import pl.sinusoide.sinuschat.link.LinkIdentity
import pl.sinusoide.sinuschat.link.PairingCode
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenPreviewTest {

    private val out = File("build/preview").apply { mkdirs() }

    private fun frames(width: Int, height: Int, atMs: List<Long>, pace: Boolean = false, content: @Composable () -> Unit): List<ByteArray> {
        fun <T> onUi(block: () -> T): T {
            var result: Result<T>? = null
            java.awt.EventQueue.invokeAndWait { result = runCatching(block) }
            return result!!.getOrThrow()
        }
        val scene = onUi { ImageComposeScene(width, height, Density(1f), coroutineContext = kotlinx.coroutines.Dispatchers.Main) { content() } }
        val shots = ArrayList<ByteArray>()
        try {
            onUi { scene.render(0L) }
            var t = 0L
            for (ms in atMs) {
                while (t < ms) {
                    t = minOf(ms, t + 16)
                    if (pace) Thread.sleep(16)
                    onUi { scene.render(t * 1_000_000L + 1_000_000L) }
                }
                onUi { scene.render(t * 1_000_000L + 1_000_000L).encodeToData(EncodedImageFormat.PNG)?.bytes }?.let { shots += it }
            }
        } finally {
            onUi { scene.close() }
        }
        return shots
    }

    private fun render(name: String, atMs: List<Long>, lang: AppLanguage = AppLanguage.PL, pace: Boolean = false, content: @Composable () -> Unit) {
        val shots = frames(1180, 760, atMs, pace) {
            SinusTheme {
                CompositionLocalProvider(
                    LocalStrings provides lang.strings,
                    LocalChatStrings provides lang.chat,
                    pl.sinusoide.sinuschat.desktop.i18n.LocalMediaStrings provides lang.media,
                    pl.sinusoide.sinuschat.desktop.i18n.LocalSettingsStrings provides lang.settings
                ) { content() }
            }
        }
        shots.forEachIndexed { i, bytes -> File(out, "$name-${atMs[i]}.png").writeBytes(bytes) }
    }

    @Test
    fun appIconLoads() {
        assertEquals(512f, appIcon().intrinsicSize.width)
    }

    @Test
    fun renderBrokenLock() {
        for (lang in listOf(AppLanguage.PL, AppLanguage.DE)) {
            render("lock-broken-${lang.name.lowercase()}", listOf(900L), lang) {
                pl.sinusoide.sinuschat.desktop.ui.lock.BrokenLockScreen(onRetry = {}, onReset = {})
            }
        }
    }

    @Test
    fun renderSetup() {
        val code = PairingCode.create(LinkIdentity.generate().publicBytes).encode()
        val pairing = LinkState.Pairing(code, 1)
        render("welcome-en", listOf(4500), AppLanguage.EN) {
            SetupFlow(SetupStep.WELCOME, pairing, AppLanguage.EN, SetupActions())
        }
        render("language", listOf(2600)) {
            SetupFlow(SetupStep.LANGUAGE, pairing, AppLanguage.PL, SetupActions())
        }
        render("pair", listOf(1500)) {
            SetupFlow(SetupStep.PAIR, pairing, AppLanguage.PL, SetupActions())
        }
        render("done", listOf(2500)) {
            SetupFlow(SetupStep.DONE, LinkState.Connected("Pixel 8"), AppLanguage.PL, SetupActions())
        }
        render("searching-rejected", listOf(300)) { SearchingScreen(LinkState.Searching("Pixel 8", true)) {} }
    }

    private fun sampleStore(): ChatStore {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-preview").toString())
        val link = PhoneLink(object : Discovery {
            override fun start() {}
            override fun refresh() {}
            override fun candidates() = emptyList<Discovery.Candidate>()
            override fun stop() {}
        })
        val store = ChatStore(link)
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val me = "me"
        val ania = "a".repeat(64)
        val conv = "${ania}_$me"
        val group = "g_team"
        val chats = listOf(
            ChatSummary(conv, "Ania", peer = ania, color = "#E0578B", lastText = "To widzimy się jutro o 10?", lastAt = now - 60_000, unread = 2, online = true),
            ChatSummary(group, "Projekt SinusChat", isGroup = true, color = "#3FB97A", lastText = "Wrzuciłem nową wersję", lastAt = now - 3_600_000, lastFromMe = true, lastStatus = "read"),
            ChatSummary("b_me", "Bartek", color = "#E67E22", lastKind = ChatMessage.KIND_PHOTO, lastAt = now - day, muted = true, unread = 5),
            ChatSummary("c_me", "Mama", color = "#9B6BE0", lastText = "Zadzwoń jak będziesz mógł", lastAt = now - 3 * day, lastFromMe = false)
        )
        val msgs = listOf(
            ChatMessage("m0", conv, "system", kind = ChatMessage.KIND_SYSTEM, text = "Wiadomości są szyfrowane end-to-end", at = now - day - 7_200_000),
            ChatMessage("m1", conv, ania, text = "Hej! Masz chwilę?", at = now - day - 3_600_000),
            ChatMessage("m2", conv, me, mine = true, text = "Jasne, co tam?", at = now - day - 3_500_000, status = "read"),
            ChatMessage("m3", conv, ania, kind = ChatMessage.KIND_PHOTO, fileName = "IMG_2041.jpg", at = now - 600_000, reactions = mapOf(me to "❤️")),
            ChatMessage("m4", conv, ania, text = "Zobacz to zdjęcie z wczoraj", at = now - 590_000),
            ChatMessage("m5", conv, me, mine = true, text = "Piękne! Wysyłam Ci zaraz plan na jutro, dopisz jeśli czegoś brakuje.", at = now - 300_000, status = "delivered", replyTo = "m4", replyText = "Zobacz to zdjęcie z wczoraj", edited = true),
            ChatMessage("m6", conv, ania, text = "To widzimy się jutro o 10?", at = now - 60_000),
            ChatMessage("m7", conv, me, mine = true, text = "Tak, będę", at = now - 30_000, status = "pending")
        )
        link.frameListener?.invoke(LinkFrame.Chats(chats))
        link.frameListener?.invoke(LinkFrame.PhoneState(false))
        store.open(conv)
        link.frameListener?.invoke(LinkFrame.Messages(conv, msgs, LinkFrame.MODE_LATEST, more = false))
        link.frameListener?.invoke(LinkFrame.TypingIn(group, "Kuba", true))
        return store
    }

    @Test
    fun renderNotes() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val link = link(store)
        val now = System.currentTimeMillis()
        val rows = store.chats.value
        val notes = ChatSummary("notes", "Własne notatki", color = "#E5A50A", lastText = "Kupić filtr do kawy", lastAt = now, lastFromMe = true, notes = true)
        fun chat(name: String, content: @Composable () -> Unit = {}) = render(name, listOf(900L)) {
            Box(Modifier.fillMaxSize()) {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                content()
            }
        }
        link.frameListener?.invoke(LinkFrame.Chats(rows + notes.copy(lastText = "")))
        chat("notes-list")
        link.frameListener?.invoke(LinkFrame.Chats(rows + notes))
        store.open("notes")
        link.frameListener?.invoke(LinkFrame.Messages("notes", listOf(
            ChatMessage("n1", "notes", "me", mine = true, text = "Hasło do sieci w biurze jest na kartce przy drukarce", at = now - 7_200_000),
            ChatMessage("n2", "notes", "me", mine = true, kind = ChatMessage.KIND_FILE, fileName = "umowa.pdf", at = now - 3_600_000, size = 240_000),
            ChatMessage("n3", "notes", "me", mine = true, text = "Kupić filtr do kawy", at = now)
        ), LinkFrame.MODE_LATEST, more = false))
        chat("notes-chat")
        chat("notes-panel") { pl.sinusoide.sinuschat.desktop.ui.chat.ContactPanel(store, notes, "notes", null, {}, {}, {}, {}, {}) }
        render("notes-delete", listOf(700L)) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                pl.sinusoide.sinuschat.desktop.ui.chat.DeleteSheet(store.messages.value.takeLast(1), false, { "Ty" }, {}, {}, notes = true)
            }
        }
    }

    @Test
    fun renderChat() {
        val store = sampleStore()
        render("chat", listOf(400)) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
        }
        render("chat-offline-en", listOf(400), AppLanguage.EN) {
            MainScreen(LinkState.Searching("Pixel 8", false), store, AppLanguage.EN, false, {}, {})
        }
        render("reveal", listOf(2500)) {
            Box(Modifier.fillMaxSize()) {
                SetupFlow(SetupStep.DONE, LinkState.Connected("Pixel 8"), AppLanguage.PL, SetupActions())
                Box(Modifier.fillMaxSize().circleReveal(RevealOrigin(Offset(590f, 270f), 53f)) { 0.3f }) {
                    MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                }
            }
        }
        store.close()
        render("chat-empty", listOf(300)) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
        }
        link(store).frameListener?.invoke(LinkFrame.PhoneState(true))
        render("chat-locked", listOf(300)) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
        }
    }

    @Test
    fun renderKeyGate() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val conv = store.chats.value.first().id
        link(store).frameListener?.invoke(LinkFrame.Chats(store.chats.value.map { if (it.id == conv) it.copy(verify = true, unread = 0) else it.copy(unread = 0) }))
        Thread.sleep(300)
        render("keygate", listOf(400)) { MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {}) }
    }

    @Test
    fun renderDetails() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val link = link(store)
        val conv = store.chats.value.first().id
        val ania = "a".repeat(64)
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val code = "```kotlin\nfun main() {\n    val name = \"Ania\"\n    // powitanie\n    println(\"Hej, $" + "name\")\n    repeat(3) { println(it + 1) }\n}\n```"
        link.frameListener?.invoke(LinkFrame.Chats(store.chats.value.map { if (it.id == conv) it.copy(refused = true, unread = 0) else it.copy(unread = 0) }))
        store.saveDraft("b_me", "Dokończę później, bo muszę")
        link.frameListener?.invoke(LinkFrame.Messages(conv, listOf(
            ChatMessage("t1", conv, ania, text = "To zniknie za tydzień", at = now - 6 * hour, expiresAt = now + 7 * 24 * hour - 20_000),
            ChatMessage("t2", conv, "me", mine = true, text = "A to za kilka godzin", at = now - 5 * hour, status = "read", expiresAt = now + 8 * hour - 48_000),
            ChatMessage("t3", conv, ania, text = "To za parę minut", at = now - 500_000, expiresAt = now + 245_000, reactions = mapOf("me" to "\uD83D\uDC4D", ania to "\uD83D\uDC4D")),
            ChatMessage("t4", conv, "me", mine = true, text = "Już prawie", at = now - 600_000, status = "delivered", expiresAt = now + 42_000),
            ChatMessage("t5", conv, ania, text = "Zobacz:\n$code", at = now - 60_000),
            ChatMessage("t6", conv, "me", mine = true, text = code, at = now - 50_000, status = "sent"),
            ChatMessage("t7", conv, ania, kind = ChatMessage.KIND_FILE, fileName = "build.gradle.kts", size = 5_421, at = now - 40_000),
            ChatMessage("t8", conv, "me", mine = true, text = "Dojdzie?", at = now - 5_000, status = "pending")
        ), LinkFrame.MODE_LATEST, more = false))
        Thread.sleep(300)
        render("details", listOf(400)) { MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {}) }
        link.frameListener?.invoke(LinkFrame.Messages(conv, store.messages.value.filter { it.id in setOf("t1", "t2", "t3", "t4", "t8") }, LinkFrame.MODE_LATEST, more = false))
        for (lang in listOf(AppLanguage.PL, AppLanguage.UK, AppLanguage.ZH)) render("details-timers-${lang.name.lowercase()}", listOf(400), lang) {
            MainScreen(LinkState.Connected("Pixel 8"), store, lang, false, {}, {})
        }
        val long = (1..60).joinToString("\n") { "val line$it = compute($it, \"tekst\") // komentarz $it" }
        val lang = pl.sinusoide.sinuschat.util.CodeHighlighter.language("a.kt")
        render("details-code", listOf(1200), pace = true) {
            pl.sinusoide.sinuschat.desktop.ui.chat.CodeViewer(
                store, pl.sinusoide.sinuschat.desktop.ui.chat.CodePage("Generator.kt", "Kotlin  ·  60 linii", long, lang?.syntax)
            ) {}
        }
        for (key in listOf("light", "retro")) {
            pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.of(key)
            link.frameListener?.invoke(LinkFrame.Messages(conv, listOf(
                ChatMessage("u1", conv, ania, text = "Zobacz:\n$code", at = now - 60_000, expiresAt = now + 25 * hour),
                ChatMessage("u2", conv, "me", mine = true, text = code, at = now - 50_000, status = "sent", expiresAt = now + hour)
            ), LinkFrame.MODE_LATEST, more = false))
            render("details-$key", listOf(400)) {
                Box(Modifier.fillMaxSize()) {
                    if (pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette.backdrop) {
                        pl.sinusoide.sinuschat.desktop.ui.ThemeBackdrop(Modifier.fillMaxSize())
                    }
                    MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.DE, false, {}, {})
                }
            }
        }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.dark
        render("details-loaders", listOf(900)) {
            androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0E1621))) {
                for (d in listOf(14, 16, 22, 28, 30, 40, 44)) {
                    pl.sinusoide.sinuschat.desktop.ui.anim.SineLoader(
                        androidx.compose.ui.graphics.Color(0xFF5EB5F7),
                        Modifier.padding(20.dp).size(d.dp)
                    )
                }
            }
        }
    }

    @Test
    fun renderGroups() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val link = link(store)
        val group = "g_team"
        val me = "e".repeat(64)
        val ania = "a".repeat(64)
        val bartek = "b".repeat(64)
        val kuba = "c".repeat(64)
        val now = System.currentTimeMillis()
        link.frameListener?.invoke(LinkFrame.GroupInfo(
            group, "Projekt SinusChat", "#3FB97A", me,
            listOf(
                pl.sinusoide.sinuschat.link.GroupMemberInfo(me, "Błażej", "#5288C1", admin = true),
                pl.sinusoide.sinuschat.link.GroupMemberInfo(ania, "Ania", "#E0578B"),
                pl.sinusoide.sinuschat.link.GroupMemberInfo(bartek, "Bartek", "#E67E22", admin = true),
                pl.sinusoide.sinuschat.link.GroupMemberInfo(kuba, "Kuba", "#9B59B6")
            ),
            active = 2, admin = true, createdBy = me
        ))
        link.frameListener?.invoke(LinkFrame.GroupCallState(
            group, true, false, ania, now - 60_000, listOf(ania, bartek), mapOf(ania to "Ania", bartek to "Bartek"), "Projekt SinusChat"
        ))
        store.open(group)
        link.frameListener?.invoke(LinkFrame.Messages(group, listOf(
            ChatMessage("g1", group, ania, senderName = "Ania", text = "Dzwonię na chwilę, kto może?", at = now - 70_000),
            ChatMessage("g2", group, bartek, senderName = "Bartek", text = "Ja już jestem", at = now - 50_000),
            ChatMessage("g3", group, me, mine = true, text = "Zaraz dołączę z komputera", at = now - 20_000, status = "read")
        ), LinkFrame.MODE_LATEST, more = false))
        Thread.sleep(400)
        val chat = store.chats.value.first { it.id == group }
        val cs = pl.sinusoide.sinuschat.desktop.i18n.CallStrings.of(AppLanguage.PL.chat)
        val gs = pl.sinusoide.sinuschat.desktop.i18n.GroupStrings.of(AppLanguage.PL.chat)
        render("groups-chat", listOf(400)) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
        }
        render("groups-panel", listOf(500)) {
            Box(Modifier.fillMaxSize()) {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                pl.sinusoide.sinuschat.desktop.ui.chat.GroupPanel(store, chat, group, {}, {}, {}, {})
            }
        }
        render("groups-incoming", listOf(300)) {
            Box(Modifier.fillMaxSize().then(Modifier)) {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x99000000))) {
                    pl.sinusoide.sinuschat.desktop.ui.call.IncomingGroupCard(
                        store, pl.sinusoide.sinuschat.desktop.call.GroupCallManager.Ring(group, "Projekt SinusChat", "Ania", false, 0L), cs, gs
                    )
                }
            }
        }
        render("groups-call", listOf(300)) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0E1218))) {
                pl.sinusoide.sinuschat.desktop.ui.call.ActiveGroupCall(
                    store,
                    pl.sinusoide.sinuschat.desktop.call.GroupCallManager.GroupCallUi(
                        "x", group, "Projekt SinusChat", false, pl.sinusoide.sinuschat.desktop.call.GroupCallManager.Phase.ACTIVE, me,
                        tiles = listOf(
                            pl.sinusoide.sinuschat.desktop.call.GroupCallManager.Tile(ania, "Ania", true, false, false),
                            pl.sinusoide.sinuschat.desktop.call.GroupCallManager.Tile(bartek, "Bartek", true, false, false),
                            pl.sinusoide.sinuschat.desktop.call.GroupCallManager.Tile(kuba, "Kuba", false, false, false)
                        ),
                        waiting = false, connectedAt = now - 95_000
                    ),
                    cs, gs
                )
            }
        }
        store.close()
    }

    @Test
    fun renderConnectionHelp() {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-help").toString())
        val link = PhoneLink(object : Discovery {
            override fun start() {}
            override fun refresh() {}
            override fun candidates() = emptyList<Discovery.Candidate>()
            override fun stop() {}
        })
        val firewall = pl.sinusoide.sinuschat.desktop.net.FirewallMonitor(
            checker = { pl.sinusoide.sinuschat.desktop.net.FirewallCheck.Result(2, publicNetwork = true, firewallOn = true) },
            fixer = { false }
        )
        firewall.check()
        val end = System.currentTimeMillis() + 5_000
        while (firewall.state.value !is pl.sinusoide.sinuschat.desktop.net.FirewallMonitor.Ui.Done && System.currentTimeMillis() < end) Thread.sleep(20)
        val code = PairingCode.create(LinkIdentity.generate().publicBytes).encode()
        for (lang in listOf(AppLanguage.PL, AppLanguage.DE)) {
            render("pair-trouble-${lang.code}", listOf(1600), lang) {
                CompositionLocalProvider(pl.sinusoide.sinuschat.desktop.i18n.LocalConnStrings provides lang.conn) {
                    SetupFlow(SetupStep.PAIR, LinkState.Pairing(code, 0), lang, SetupActions(),
                        issue = pl.sinusoide.sinuschat.desktop.ui.issueText(firewall))
                }
            }
            render("help-${lang.code}", listOf(300), lang) {
                CompositionLocalProvider(pl.sinusoide.sinuschat.desktop.i18n.LocalConnStrings provides lang.conn) {
                    pl.sinusoide.sinuschat.desktop.ui.ConnectionHelpDialog(link, firewall) {}
                }
            }
        }
        SecureStore.delete("device.bin")
    }

    private fun picture(w: Int, h: Int, from: java.awt.Color, to: java.awt.Color, sun: Boolean = false): ByteArray {
        val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
        g.paint = java.awt.GradientPaint(0f, 0f, from, 0f, h.toFloat(), to)
        g.fillRect(0, 0, w, h)
        if (sun) {
            g.color = java.awt.Color(255, 214, 120)
            g.fillOval(w / 2 - h / 8, h / 2 - h / 8, h / 4, h / 4)
        }
        g.color = java.awt.Color(20, 30, 40, 200)
        g.fillPolygon(intArrayOf(0, w / 3, w / 2, 3 * w / 4, w, w, 0), intArrayOf(h * 3 / 4, h / 2, h * 2 / 3, h / 2, h * 3 / 4, h, h), 7)
        g.dispose()
        val out = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(img, "png", out)
        return out.toByteArray()
    }

    @Test
    fun renderMedia() {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-media-preview").toString())
        val link = PhoneLink(object : Discovery {
            override fun start() {}
            override fun refresh() {}
            override fun candidates() = emptyList<Discovery.Candidate>()
            override fun stop() {}
        })
        val blobs = pl.sinusoide.sinuschat.desktop.chat.BlobCache()
        val store = ChatStore(link, pl.sinusoide.sinuschat.desktop.chat.ChatCache(), blobs)
        val now = System.currentTimeMillis()
        val me = "me"
        val ania = "a".repeat(64)
        val conv = "${ania}_$me"
        val sunset = picture(640, 420, java.awt.Color(255, 120, 80), java.awt.Color(70, 40, 120), sun = true)
        blobs.put("t:p1", sunset)
        blobs.put("f:p1", sunset)
        blobs.put("t:a1", picture(400, 400, java.awt.Color(80, 170, 230), java.awt.Color(20, 80, 60)))
        blobs.put("t:a2", picture(400, 400, java.awt.Color(240, 200, 90), java.awt.Color(200, 80, 60), sun = true))
        blobs.put("t:a3", picture(400, 300, java.awt.Color(60, 60, 110), java.awt.Color(10, 10, 30)))
        blobs.put("t:v1", picture(640, 360, java.awt.Color(40, 140, 120), java.awt.Color(10, 40, 60)))
        blobs.put("t:u1", picture(640, 420, java.awt.Color(120, 200, 160), java.awt.Color(30, 90, 120)))
        val chats = listOf(
            ChatSummary(conv, "Ania", peer = ania, color = "#E0578B", lastKind = ChatMessage.KIND_VOICE, lastAt = now - 60_000, online = true),
            ChatSummary("g_team", "Projekt SinusChat", isGroup = true, color = "#3FB97A", lastText = "Wrzuciłem nową wersję", lastAt = now - 3_600_000)
        )
        val msgs = listOf(
            ChatMessage("p1", conv, ania, kind = ChatMessage.KIND_PHOTO, fileName = "IMG_2041.jpg", text = "Zachód słońca nad jeziorem", at = now - 900_000, hasThumb = true, size = 2_400_000),
            ChatMessage("a1", conv, me, mine = true, kind = ChatMessage.KIND_PHOTO, at = now - 800_000, albumId = "alb", hasThumb = true, status = "read"),
            ChatMessage("a2", conv, me, mine = true, kind = ChatMessage.KIND_PHOTO, at = now - 800_000, albumId = "alb", hasThumb = true, text = "Z wakacji", status = "read"),
            ChatMessage("a3", conv, me, mine = true, kind = ChatMessage.KIND_PHOTO, at = now - 800_000, albumId = "alb", hasThumb = true, status = "read"),
            ChatMessage("v1", conv, ania, kind = ChatMessage.KIND_VIDEO, fileName = "VID_0003.mp4", at = now - 600_000, hasThumb = true, durationMs = 42_000, size = 18_300_000),
            ChatMessage("f1", conv, me, mine = true, kind = ChatMessage.KIND_FILE, fileName = "Umowa najmu 2026.pdf", at = now - 300_000, size = 245_000, status = "delivered"),
            ChatMessage("o1", conv, ania, kind = ChatMessage.KIND_PHOTO, viewOnce = true, at = now - 200_000),
            ChatMessage("vo1", conv, ania, kind = ChatMessage.KIND_VOICE, at = now - 60_000, durationMs = 14_000),
            ChatMessage("u1", conv, me, mine = true, kind = ChatMessage.KIND_PHOTO, fileName = "las.jpg", at = now - 5_000, hasThumb = true, status = ChatMessage.STATUS_UPLOADING)
        )
        link.frameListener?.invoke(LinkFrame.Chats(chats))
        store.open(conv)
        link.frameListener?.invoke(LinkFrame.Messages(conv, msgs, LinkFrame.MODE_LATEST, more = false))
        listOf("p1", "a1", "a2", "a3", "v1", "u1").forEach { store.media.requestThumb(conv, it) }
        val end = System.currentTimeMillis() + 5_000
        while (store.media.thumbs.value.size < 6 && System.currentTimeMillis() < end) Thread.sleep(20)
        assertEquals(6, store.media.thumbs.value.size)
        link.frameListener?.invoke(LinkFrame.SendProgress(conv, mapOf("u1" to 0.45f)))

        val dir = Files.createTempDirectory("sinuschat-staged").toFile()
        val staged = File(dir, "widok.png").apply { writeBytes(picture(300, 200, java.awt.Color(90, 160, 220), java.awt.Color(30, 60, 90))) }
        val doc = File(dir, "Faktura 10-2026.pdf").apply { writeBytes(ByteArray(48_000)) }
        kotlin.test.assertNotNull(pl.sinusoide.sinuschat.desktop.ui.chat.previewOf(staged, 160))
        val once = File(dir, "tylko-raz.png").apply { writeBytes(picture(300, 300, java.awt.Color(230, 120, 160), java.awt.Color(60, 30, 90), sun = true)) }
        store.uploads.stage(conv, listOf(staged, once, doc))
        store.uploads.staged.value[conv].orEmpty().let { list ->
            store.uploads.toggleOriginal(conv, list[0].id)
            store.uploads.toggleViewOnce(conv, list[1].id)
        }

        render("chat-media", listOf(600), pace = true) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
        }
        render("chat-media-en", listOf(600), AppLanguage.EN, pace = true) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.EN, false, {}, {})
        }
        val top = msgs.take(4).map { it.copy(conv = "g_team") }
        store.open("g_team")
        link.frameListener?.invoke(LinkFrame.Messages("g_team", top, LinkFrame.MODE_LATEST, more = false))
        render("chat-media-photos", listOf(600)) {
            MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
        }
        store.open(conv)
        render("media-viewer", listOf(600)) {
            pl.sinusoide.sinuschat.desktop.ui.chat.ImageViewer(store, msgs[0]) {}
        }
        render("drop-hint", listOf(200)) {
            Box(Modifier.fillMaxSize()) {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                pl.sinusoide.sinuschat.desktop.ui.chat.DropHint()
            }
        }
        store.uploads.staged.value[conv].orEmpty().forEach { store.uploads.unstage(conv, it.id) }
        store.shutdown()
    }

    @Test
    fun renderSettingsLockAndThemes() {
        val store = sampleStore()
        val link = link(store)
        val lock = pl.sinusoide.sinuschat.desktop.security.LockManager("lock-preview.bin")
        render("settings", listOf(300)) {
            pl.sinusoide.sinuschat.desktop.ui.settings.SettingsScreen(link, lock, AppLanguage.PL, {}, {}, {})
        }
        lock.setPin("482916")
        lock.setBiometric(true)
        render("pin-unlock", listOf(700)) {
            pl.sinusoide.sinuschat.desktop.ui.lock.PinScreen(lock, pl.sinusoide.sinuschat.desktop.ui.lock.PinMode.UNLOCK, {})
        }
        render("pin-set-zh", listOf(700), AppLanguage.ZH) {
            pl.sinusoide.sinuschat.desktop.ui.lock.PinScreen(lock, pl.sinusoide.sinuschat.desktop.ui.lock.PinMode.SET, {}, onCancel = {})
        }
        for (key in pl.sinusoide.sinuschat.desktop.ui.Themes.ORDER) {
            pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.of(key)
            render("theme-$key", listOf(400)) {
                Box(Modifier.fillMaxSize()) {
                    if (pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette.backdrop) {
                        pl.sinusoide.sinuschat.desktop.ui.ThemeBackdrop(Modifier.fillMaxSize())
                    }
                    MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                }
            }
        }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.dark
        lock.wipe()
        store.shutdown()
    }

    @Test
    fun renderPaper() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val link = link(store)
        val lock = pl.sinusoide.sinuschat.desktop.security.LockManager("lock-paper.bin")
        link.setTheme(pl.sinusoide.sinuschat.desktop.ui.Themes.PAPER)
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.paper
        fun sheet(name: String, ms: Long, content: @Composable () -> Unit) = render("paper-$name", listOf(ms)) {
            Box(Modifier.fillMaxSize().paper(grain = true).background(pl.sinusoide.sinuschat.desktop.ui.SinusColors.backgroundSolid)) { content() }
        }
        sheet("chat", 500) { MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {}) }
        sheet("settings", 400) {
            pl.sinusoide.sinuschat.desktop.ui.settings.SettingsScreen(link, lock, AppLanguage.PL, {}, {}, {}, store)
        }
        sheet("themes", 400) {
            pl.sinusoide.sinuschat.desktop.ui.settings.SettingsScreen(link, lock, AppLanguage.PL, {}, {}, {}, store, startThemes = true)
        }
        sheet("confirm", 500) {
            pl.sinusoide.sinuschat.desktop.ui.settings.ConfirmDialog(
                "ic_link", pl.sinusoide.sinuschat.desktop.ui.SinusColors.danger, "Rozparuj", "Czy na pewno rozparowa\u0107 telefon?", "Rozparuj", {}, {}
            )
        }
        lock.setPin("482916")
        sheet("pin", 700) {
            pl.sinusoide.sinuschat.desktop.ui.lock.PinScreen(lock, pl.sinusoide.sinuschat.desktop.ui.lock.PinMode.UNLOCK, {})
        }
        sheet("setup", 900) { SetupFlow(SetupStep.LANGUAGE, LinkState.Searching("", false), AppLanguage.PL, SetupActions()) }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.light
        link.setTheme(pl.sinusoide.sinuschat.desktop.ui.Themes.LIGHT)
        render("paper-themes-from-light", listOf(400)) {
            pl.sinusoide.sinuschat.desktop.ui.settings.SettingsScreen(link, lock, AppLanguage.PL, {}, {}, {}, store, startThemes = true)
        }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.dark
        lock.wipe()
        store.shutdown()
    }

    @Test
    fun renderPaperOverlays() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val link = link(store)
        val paper = pl.sinusoide.sinuschat.desktop.ui.Themes.paper
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = paper
        val chat = store.chats.value.first()
        val team = store.chats.value.first { it.isGroup }
        val me = "e".repeat(64)
        val ania = "a".repeat(64)
        val now = System.currentTimeMillis()
        fun over(name: String, ms: Long, content: @Composable () -> Unit) = render("paper-$name", listOf(ms)) {
            Box(Modifier.fillMaxSize().paper(grain = true).background(paper.backgroundSolid)) {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                content()
            }
        }
        over("contact", 500) {
            pl.sinusoide.sinuschat.desktop.ui.chat.ContactPanel(store, chat, chat.id, null, {}, {}, {}, {}, {})
        }
        link.frameListener?.invoke(LinkFrame.GroupInfo(
            team.id, "Projekt SinusChat", "#3FB97A", me,
            listOf(
                pl.sinusoide.sinuschat.link.GroupMemberInfo(me, "B\u0142a\u017cej", "#5288C1", admin = true),
                pl.sinusoide.sinuschat.link.GroupMemberInfo(ania, "Ania", "#E0578B")
            ),
            active = 2, admin = true, createdBy = me
        ))
        over("group", 500) {
            pl.sinusoide.sinuschat.desktop.ui.chat.GroupPanel(store, team, team.id, {}, {}, {}, {})
        }
        over("menu", 900) {
            pl.sinusoide.sinuschat.desktop.ui.chat.ReactionBar(
                false, androidx.compose.ui.geometry.Rect(360f, 560f, 560f, 620f), androidx.compose.ui.unit.IntSize(1180, 760), {}, {}
            )
            pl.sinusoide.sinuschat.desktop.ui.chat.MoreMenu(listOf(
                pl.sinusoide.sinuschat.desktop.ui.chat.MenuItem("ic_copy", "Kopiuj") {},
                pl.sinusoide.sinuschat.desktop.ui.chat.MenuItem("ic_edit", "Edytuj") {},
                pl.sinusoide.sinuschat.desktop.ui.chat.MenuItem("ic_delete", "Usu\u0144", danger = true) {}
            )) {}
        }
        pl.sinusoide.sinuschat.desktop.security.SafeEngine.askTracker({}, {}, {}, {})
        over("safe", 700) { pl.sinusoide.sinuschat.desktop.ui.SafeEngineDialog() }
        pl.sinusoide.sinuschat.desktop.security.SafeEngine.pending.value?.let { pl.sinusoide.sinuschat.desktop.security.SafeEngine.cancel(it) }
        val cs = pl.sinusoide.sinuschat.desktop.i18n.CallStrings.of(AppLanguage.PL.chat)
        val gs = pl.sinusoide.sinuschat.desktop.i18n.GroupStrings.of(AppLanguage.PL.chat)
        over("incoming", 400) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x99000000))) {
                pl.sinusoide.sinuschat.desktop.ui.call.IncomingGroupCard(
                    store, pl.sinusoide.sinuschat.desktop.call.GroupCallManager.Ring(team.id, "Projekt SinusChat", "Ania", false, 0L), cs, gs
                )
            }
        }
        link.frameListener?.invoke(LinkFrame.ChatThemeInfo(chat.id, "aero"))
        over("theme-photo", 600) {}
        for (id in listOf("sinusoide", "love")) {
            link.frameListener?.invoke(LinkFrame.ChatThemeInfo(chat.id, id))
            over("theme-$id", 600) {}
        }
        over("theme-dialog", 700) {
            pl.sinusoide.sinuschat.desktop.ui.chat.ChatThemeDialog(store, chat.id, "Ania",
                pl.sinusoide.sinuschat.desktop.i18n.ContactStrings.of(AppLanguage.PL.chat)) {}
        }
        val items = listOf(
            pl.sinusoide.sinuschat.desktop.ui.TrayMenuItem("ic_chat", "Otw\u00f3rz SinusChat") {},
            pl.sinusoide.sinuschat.desktop.ui.TrayMenuItem("ic_lock", "Zablokuj teraz") {},
            pl.sinusoide.sinuschat.desktop.ui.TrayMenuItem("ic_leave", "Zamknij SinusChat", danger = true) {}
        )
        val tray = ImageComposeScene(300, 300, Density(1f)) {
            SinusTheme { pl.sinusoide.sinuschat.desktop.ui.TrayMenuContent("B\u0142a\u017cej", "#5288C1", null, "Po\u0142\u0105czono z: Pixel 8", true, items) {} }
        }
        try {
            tray.render(0)
            tray.render(500_000_000).encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, "paper-tray.png").writeBytes(it) }
        } finally { tray.close() }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.dark
        store.shutdown()
    }

    @Test
    fun renderPaperWindows() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val paper = pl.sinusoide.sinuschat.desktop.ui.Themes.paper
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = paper
        val chat = store.chats.value.first()
        val cs = pl.sinusoide.sinuschat.desktop.i18n.CallStrings.of(AppLanguage.PL.chat)
        val dark = androidx.compose.ui.graphics.Color(0xFF0A1420)
        val call = pl.sinusoide.sinuschat.desktop.call.CallManager.CallUi(
            "c1", chat.id, "Ania", video = true, incoming = false,
            phase = pl.sinusoide.sinuschat.desktop.call.CallManager.Phase.CONNECTED,
            connectedAt = System.currentTimeMillis() - 65_000L
        )
        val sheet: @Composable (@Composable () -> Unit) -> Unit = { body ->
            Box(Modifier.fillMaxSize().paper(grain = true).background(paper.backgroundSolid)) { body() }
        }
        render("paper-call-on", listOf(400)) {
            sheet { Box(Modifier.fillMaxSize().background(dark)) { pl.sinusoide.sinuschat.desktop.ui.call.ActiveCall(store, call, cs) } }
        }
        render("paper-call-muted", listOf(400)) {
            sheet { Box(Modifier.fillMaxSize().background(dark)) { pl.sinusoide.sinuschat.desktop.ui.call.ActiveCall(store, call.copy(micOn = false, sharing = true), cs) } }
        }
        render("paper-call-in", listOf(400)) {
            sheet {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x99000000))) {
                    pl.sinusoide.sinuschat.desktop.ui.call.IncomingCard(
                        store, call.copy(incoming = true, phase = pl.sinusoide.sinuschat.desktop.call.CallManager.Phase.INCOMING), cs
                    )
                }
            }
        }
        val labels = pl.sinusoide.sinuschat.desktop.ui.PopupLabels("Zamknij", "Odpowiedz", "Napisz odpowied\u017a", "Wy\u015blij")
        render("paper-popup", listOf(600)) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF2F6FA8))) {
                androidx.compose.foundation.layout.Column(Modifier.width(380.dp).paper().padding(16.dp)) {
                    for ((i, replying) in listOf(false, true).withIndex()) {
                        pl.sinusoide.sinuschat.desktop.ui.PopupCard(
                            pl.sinusoide.sinuschat.desktop.ui.AppTray.Popup(i.toLong(), "Ania", "To widzimy si\u0119 jutro o 10?", chat.id, true),
                            appIcon(), labels, replying, {}, {}, {}
                        ) {}
                        androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
        val manifest = pl.sinusoide.sinuschat.desktop.update.UpdateManifest("SinusChat-Desktop", "1.3")
        val pkg = pl.sinusoide.sinuschat.desktop.update.UpdatePackage("https://sinusoide.pl/a.exe", "a".repeat(64), 104_300_000L)
        val updater = pl.sinusoide.sinuschat.desktop.update.DesktopUpdater({ NotifyPrefs() }, {})
        updater.preview(pl.sinusoide.sinuschat.desktop.update.UpdateState.Available(manifest, pkg), false)
        render("paper-update", listOf(700)) {
            sheet { pl.sinusoide.sinuschat.desktop.ui.update.UpdateScreen(updater) {} }
        }
        updater.preview(pl.sinusoide.sinuschat.desktop.update.UpdateState.Ready(manifest, pkg, File("x.exe")), true)
        render("paper-restart", listOf(1200)) {
            sheet {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                pl.sinusoide.sinuschat.desktop.ui.update.RestartDialog(updater) {}
            }
        }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.dark
    }

    @Test
    fun renderPaperPages() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val store = sampleStore()
        val link = link(store)
        val lock = pl.sinusoide.sinuschat.desktop.security.LockManager("lock-pages.bin")
        val paper = pl.sinusoide.sinuschat.desktop.ui.Themes.paper
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = paper
        fun page(name: String, ms: Long, content: @Composable () -> Unit) = render("paper-$name", listOf(ms)) {
            Box(Modifier.fillMaxSize().paper(grain = true).background(paper.backgroundSolid)) {
                androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(horizontal = 200.dp, vertical = 20.dp)) { content() }
            }
        }
        fun over(name: String, ms: Long, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) = render("paper-$name", listOf(ms)) {
            Box(Modifier.fillMaxSize().paper(grain = true).background(paper.backgroundSolid)) {
                MainScreen(LinkState.Connected("Pixel 8"), store, AppLanguage.PL, false, {}, {})
                content()
            }
        }
        page("notify", 500) { pl.sinusoide.sinuschat.desktop.ui.settings.NotificationsPage(link, null, "", {}) }
        page("storage", 900) { pl.sinusoide.sinuschat.desktop.ui.settings.StoragePage(store) }
        page("diagnostics", 900) { pl.sinusoide.sinuschat.desktop.ui.settings.DiagnosticsPage(link, store, lock, "pl") }
        page("experimental", 500) { pl.sinusoide.sinuschat.desktop.ui.settings.ExperimentalPage(link, null, {}) }
        over("delete", 700) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x99000000)), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                pl.sinusoide.sinuschat.desktop.ui.chat.DeleteSheet(store.messages.value.takeLast(1), false, { "Ania" }, {}, {})
            }
        }
        over("avatar", 700) {
            pl.sinusoide.sinuschat.desktop.ui.chat.AvatarViewer("Ania", "#E0578B", null, "Pobierz", {}, {})
        }
        over("call", 500) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0B1119)), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(22.dp)) {
                    pl.sinusoide.sinuschat.desktop.ui.call.ToggleAction("ic_mic", "Wycisz", false) {}
                    pl.sinusoide.sinuschat.desktop.ui.call.ToggleAction("ic_call_video_on", "Kamera", true) {}
                    pl.sinusoide.sinuschat.desktop.ui.call.RoundAction("ic_call_answer", "Odbierz", androidx.compose.ui.graphics.Color(0xFF3FB97A), 64.dp) {}
                    pl.sinusoide.sinuschat.desktop.ui.call.RoundAction("ic_call_end", "Zakończ", androidx.compose.ui.graphics.Color(0xFFE5484D), 64.dp) {}
                }
            }
        }
        pl.sinusoide.sinuschat.desktop.ui.SinusColors.palette = pl.sinusoide.sinuschat.desktop.ui.Themes.dark
        lock.wipe()
        store.shutdown()
    }

    private fun link(store: ChatStore): PhoneLink {
        val f = ChatStore::class.java.getDeclaredField("link").apply { isAccessible = true }
        return f.get(store) as PhoneLink
    }
}
