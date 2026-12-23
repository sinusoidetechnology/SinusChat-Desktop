package pl.sinusoide.sinuschat.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import pl.sinusoide.sinuschat.desktop.chat.ChatCache
import pl.sinusoide.sinuschat.desktop.chat.ChatEvent
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.chat.Downloads
import pl.sinusoide.sinuschat.desktop.i18n.AccountStrings
import pl.sinusoide.sinuschat.desktop.i18n.ChatStrings
import pl.sinusoide.sinuschat.desktop.security.SafeEngine
import pl.sinusoide.sinuschat.desktop.security.SecretClipboard
import pl.sinusoide.sinuschat.desktop.ui.chat.AccountDraft
import pl.sinusoide.sinuschat.desktop.ui.chat.ChatFormat
import pl.sinusoide.sinuschat.desktop.ui.chat.MediaActions
import pl.sinusoide.sinuschat.link.AccountCard
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.LinkBeacon
import pl.sinusoide.sinuschat.link.LinkConnection
import pl.sinusoide.sinuschat.link.LinkFrame
import pl.sinusoide.sinuschat.link.PairingCode
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.SystemFlavorMap
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountSendTest {

    private class Discover(private val phone: PhoneLinkFlowTest.FakePhone) : Discovery {
        override fun start() {}
        override fun refresh() {}
        override fun stop() {}
        override fun candidates() =
            listOf(Discovery.Candidate(LinkBeacon.create(phone.identity, phone.known.toList()), "127.0.0.1", phone.server.localPort, System.currentTimeMillis()))
    }

    private class Setup(features: List<String>) {
        val phone = run {
            System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-account").toString())
            SecureStore.delete("device.bin")
            PhoneLinkFlowTest.FakePhone().also { it.features = features }
        }
        val link = PhoneLink(Discover(phone))
        val store = ChatStore(link, ChatCache(Files.createTempDirectory("sinuschat-cache").toFile()))
        val events = CopyOnWriteArrayList<ChatEvent>()
        val scope = CoroutineScope(Dispatchers.Default)
        val accounts: List<LinkFrame.SendAccount> get() = phone.received.filterIsInstance<LinkFrame.SendAccount>()

        init {
            scope.launch { store.events.collect { events += it } }
            link.frameListener!!(LinkFrame.Chats(listOf(ChatSummary(CONV, "Ania", lastAt = 1))))
            store.open(CONV)
        }

        fun connect() {
            link.start()
            phone.pending = assertNotNull(PairingCode.decode((link.state.value as LinkState.Pairing).code))
            waitFor { link.isConnected && link.features.value != null }
        }

        fun close() {
            scope.cancel()
            link.stop()
            phone.server.close()
        }
    }

    private val key = Random(3).nextBytes(411)
    private val login = AccountCard(AccountCard.EMAIL, "ania@example.com", "Zaq1!  ąę")
    private val server = assertNotNull(AccountCard.withFile(AccountCard.NAME, "root", "id_ed25519.pem", key))

    @AfterTest
    fun reset() {
        SafeEngine.pending.value?.let { SafeEngine.cancel(it) }
        SafeEngine.enabled = true
        Downloads.rootOverride = null
        SecretClipboard.override = null
    }

    @Test
    fun accountReachesThePhoneAndStaysCovered() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT))
        try {
            s.connect()
            assertTrue(s.store.sendAccount(CONV, server, "m1"))
            waitFor { s.accounts.isNotEmpty() }
            val sent = s.accounts.single()
            assertEquals(server, sent.card)
            assertEquals("m1", sent.replyTo)
            assertNull(sent.source)

            val waiting = s.store.messages.value.single()
            assertEquals(ChatMessage.KIND_ACCOUNT, waiting.kind)
            assertEquals(ChatMessage.STATUS_PENDING, waiting.status)
            assertEquals("", waiting.text)
            assertContentEquals(key, waiting.account?.fileBytes())

            s.phone.connection!!.send(LinkFrame.Messages(CONV, listOf(
                ChatMessage(sent.id, CONV, "me", mine = true, text = "Zaktualizuj SinusChat", kind = ChatMessage.KIND_ACCOUNT, at = 5, status = "sent", account = server.withoutFile())
            ), LinkFrame.MODE_LATEST, more = false))
            waitFor { s.store.messages.value.singleOrNull()?.status == "sent" }
            val back = s.store.messages.value.single()
            assertEquals("", back.text)
            assertEquals("id_ed25519.pem", back.account?.fileName)
            assertNull(back.account?.fileBytes())
            assertTrue(s.events.none { it is ChatEvent.SendFailed })
        } finally {
            s.close()
        }
    }

    @Test
    fun placeReachesThePhone() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT, LinkFrame.FEATURE_LOCATION))
        try {
            val point = assertNotNull(pl.sinusoide.sinuschat.link.GeoPoint.parse("52.2297, 21.0122"))
            assertTrue(s.store.sendPlace(CONV, point))
            assertEquals(ChatMessage.KIND_LOCATION, s.store.messages.value.single().kind)
            s.connect()
            waitFor { s.phone.received.any { it is LinkFrame.SendLocation } }
            val sent = s.phone.received.filterIsInstance<LinkFrame.SendLocation>().first()
            assertEquals(52.2297, sent.lat)
            assertEquals(21.0122, sent.lon)
            assertTrue(s.phone.received.none { it is LinkFrame.SendText })
            s.phone.connection!!.send(LinkFrame.Messages(CONV, listOf(
                ChatMessage(sent.id, CONV, "me", mine = true, text = point.toString(), kind = ChatMessage.KIND_LOCATION, at = 5, status = "sent")
            ), LinkFrame.MODE_LATEST, more = false))
            waitFor { s.store.messages.value.singleOrNull()?.status == "sent" }
            assertTrue(s.events.none { it is ChatEvent.SendFailed })
        } finally {
            s.close()
        }
    }

    @Test
    fun oldPhoneGetsNoPlace() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT))
        try {
            val point = assertNotNull(pl.sinusoide.sinuschat.link.GeoPoint.parse("52.2297, 21.0122"))
            assertTrue(s.store.sendPlace(CONV, point))
            s.connect()
            waitFor { s.events.any { it is ChatEvent.SendFailed } }
            assertTrue(!s.store.sendPlace(CONV, point))
            assertTrue(s.store.messages.value.isEmpty())
            assertTrue(s.phone.received.none { it is LinkFrame.SendLocation || it is LinkFrame.SendText })
        } finally {
            s.close()
        }
    }

    private fun icon(): ByteArray = java.io.ByteArrayOutputStream().also {
        javax.imageio.ImageIO.write(java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", it)
    }.toByteArray()

    @Test
    fun phoneFetchesTheSiteIcon() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT, LinkFrame.FEATURE_SITE))
        val icon = icon()
        try {
            s.connect()
            assertTrue(s.store.canAddSite())
            s.phone.handler = { c, f ->
                if (f is LinkFrame.SiteIconGet) c.send(LinkFrame.SiteIcon(f.req, when {
                    "dobra" in f.url -> Base64.getEncoder().encodeToString(icon)
                    "zla" in f.url -> Base64.getEncoder().encodeToString("<svg/>".toByteArray())
                    else -> ""
                }))
            }
            val draft = AccountDraft().apply { login = "root"; password = "x"; title = "Panel" }
            kotlinx.coroutines.runBlocking {
                draft.changeSite("zla.pl")
                draft.fetchIcon(s.store::siteIcon)
                assertEquals(AccountDraft.IconState.FAILED, draft.iconState)
                draft.changeSite("dobra.pl")
                assertEquals(AccountDraft.IconState.OFFER, draft.iconState)
                draft.fetchIcon(s.store::siteIcon)
                assertEquals(AccountDraft.IconState.DONE, draft.iconState)
                draft.changeSite("dobra.pl/logowanie")
                assertContentEquals(icon, draft.icon)
            }
            assertEquals("https://dobra.pl", (s.phone.received.last { it is LinkFrame.SiteIconGet } as LinkFrame.SiteIconGet).url)
            assertTrue(s.store.sendAccount(CONV, assertNotNull(draft.card()), null))
            waitFor { s.accounts.isNotEmpty() }
            val sent = s.accounts.single().card
            assertEquals("Panel", sent.title)
            assertEquals("https://dobra.pl/logowanie", sent.site)
            assertContentEquals(icon, sent.iconBytes())
            draft.changeSite("inna.pl")
            assertNull(draft.icon)
            draft.changeSite("nie link")
            assertFalse(draft.ready)
            draft.wipe()
            assertTrue(draft.empty)
        } finally {
            s.close()
        }
    }

    @Test
    fun phoneWithoutSitesIsNotAsked() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT))
        try {
            s.connect()
            assertFalse(s.store.canAddSite())
        } finally {
            s.close()
        }
    }

    @Test
    fun oldPhoneGetsNothing() {
        val s = Setup(emptyList())
        try {
            assertTrue(s.store.sendAccount(CONV, login, null))
            assertEquals(1, s.store.messages.value.size)
            s.connect()
            waitFor { s.events.any { it is ChatEvent.SendFailed } }
            assertEquals(ChatStore.ERROR_OLD_PHONE, (s.events.first { it is ChatEvent.SendFailed } as ChatEvent.SendFailed).error)
            assertTrue(s.store.messages.value.isEmpty())

            s.events.clear()
            assertFalse(s.store.sendAccount(CONV, login, null))
            assertFalse(s.store.forward(CONV, listOf(ChatMessage("a", CONV, "x", at = 1, kind = ChatMessage.KIND_ACCOUNT, account = login))))
            waitFor { s.events.size == 2 }
            assertTrue(s.store.messages.value.isEmpty())
            assertTrue(s.store.send("zwykła", null))
            waitFor { s.phone.received.any { it is LinkFrame.SendText } }
            assertTrue(s.accounts.isEmpty())
        } finally {
            s.close()
        }
    }

    @Test
    fun waitingAccountGoesOutOnceAfterConnecting() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT))
        try {
            assertTrue(s.store.sendAccount(CONV, login, null))
            assertTrue(s.store.send("po koncie", null))
            s.connect()
            waitFor { s.accounts.isNotEmpty() && s.phone.received.any { it is LinkFrame.SendText } }
            Thread.sleep(300)
            assertEquals(login, s.accounts.single().card)
            assertEquals(1, s.phone.received.count { it is LinkFrame.SendText })
            assertTrue(s.phone.received.filterIsInstance<LinkFrame.SendText>().none { it.text.contains(login.password) || it.text.isEmpty() })
        } finally {
            s.close()
        }
    }

    @Test
    fun forwardingPointsToTheMessageOnThePhone() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT))
        try {
            s.connect()
            val items = listOf(
                ChatMessage("t", CONV, "x", text = " hej ", at = 1),
                ChatMessage("k", CONV, "x", at = 2, kind = ChatMessage.KIND_ACCOUNT, account = server.withoutFile()),
                ChatMessage("v", CONV, "x", text = "raz", at = 3, viewOnce = true),
                ChatMessage("p", CONV, "x", at = 4, kind = ChatMessage.KIND_PHOTO)
            )
            assertEquals(listOf("t", "k"), items.filter(s.store::canForward).map { it.id })
            assertTrue(s.store.forward("druga", items))
            waitFor { s.accounts.isNotEmpty() }
            val card = s.accounts.single()
            assertEquals("druga", card.conv)
            assertEquals("k", card.source)
            assertEquals("root", card.card.login)
            assertNull(card.card.fileBytes())
            assertEquals(listOf("hej"), s.phone.received.filterIsInstance<LinkFrame.SendText>().map { it.text })
        } finally {
            s.close()
        }
    }

    @Test
    fun keyIsSavedUnderItsOwnName() {
        val s = Setup(listOf(LinkFrame.FEATURE_ACCOUNT))
        val root = Files.createTempDirectory("sinuschat-key").toFile()
        Downloads.rootOverride = root
        s.phone.handler = { c, f -> if (f is LinkFrame.MediaRequest) serve(c, f) }
        try {
            s.connect()
            val mine = ChatMessage("mine", CONV, "me", mine = true, at = 1, kind = ChatMessage.KIND_ACCOUNT, account = server)
            MediaActions.requestSaveKey(s.store, mine)
            val ask = assertNotNull(SafeEngine.pending.value)
            assertEquals(SafeEngine.Risk.SAVE_FILE, ask.risk)
            assertEquals("id_ed25519.pem", ask.subject)
            assertFalse(File(root, Downloads.FOLDER).exists())
            SafeEngine.proceed(ask)
            waitFor { s.events.any { it is ChatEvent.Saved } }
            val first = (s.events.first { it is ChatEvent.Saved } as ChatEvent.Saved).file
            assertEquals("id_ed25519.pem", first.name)
            assertContentEquals(key, first.readBytes())

            s.events.clear()
            SafeEngine.enabled = false
            MediaActions.requestSaveKey(s.store, mine.copy(id = "far", account = server.copy(fileName = "id_rsa").withoutFile()))
            waitFor { s.events.any { it is ChatEvent.Saved } }
            val second = (s.events.first { it is ChatEvent.Saved } as ChatEvent.Saved).file
            assertEquals("id_rsa", second.name)
            assertContentEquals(key, second.readBytes())
            assertEquals(setOf("id_ed25519.pem", "id_rsa"), second.parentFile.list()!!.toSet())

            s.events.clear()
            MediaActions.requestSaveKey(s.store, mine.copy(id = "gone", account = server.withoutFile()))
            waitFor { s.events.any { it is ChatEvent.MediaFailed } }
            assertEquals(LinkFrame.ERROR_GONE, (s.events.first { it is ChatEvent.MediaFailed } as ChatEvent.MediaFailed).error)
            assertEquals(2, second.parentFile.list()!!.size)
        } finally {
            s.close()
            root.deleteRecursively()
        }
    }

    private fun serve(c: LinkConnection, f: LinkFrame.MediaRequest) {
        if (f.kind != LinkFrame.MEDIA_KEY || f.msg == "gone") {
            c.send(LinkFrame.MediaError(f.req, LinkFrame.ERROR_GONE))
            return
        }
        c.send(LinkFrame.MediaStart(f.req, "id_rsa", "application/octet-stream", key.size.toLong()))
        c.send(LinkFrame.MediaChunk(f.req, 0, Base64.getEncoder().encodeToString(key)))
        c.send(LinkFrame.MediaEnd(f.req))
    }

    @Test
    fun previewNeverShowsTheLogin() {
        for (c in listOf(ChatStrings.PL, ChatStrings.EN, ChatStrings.CS, ChatStrings.UK, ChatStrings.DE, ChatStrings.ZH)) {
            val title = AccountStrings.of(c).title
            assertEquals(title, ChatFormat.preview(ChatMessage.KIND_ACCOUNT, "ania@example.com", null, c))
            assertEquals(title, ChatFormat.listPreview(ChatMessage.KIND_ACCOUNT, "ania@example.com", c))
        }
        assertEquals("ic_key", ChatFormat.kindIcon(ChatMessage.KIND_ACCOUNT))
    }

    @Test
    fun draftTakesOnlySensibleData() {
        val d = AccountDraft()
        assertTrue(d.empty)
        assertFalse(d.ready)
        d.login = "  ania  "
        assertFalse(d.ready)
        d.password = "  spacje zostają "
        assertTrue(d.ready)
        assertEquals(AccountCard(AccountCard.NAME, "ania", "  spacje zostają "), d.card())

        d.byKey = true
        assertFalse(d.ready)
        d.take("duzy.pem", ByteArray(AccountCard.MAX_FILE + 1))
        assertEquals(AccountDraft.Problem.TOO_BIG, d.problem)
        d.take("pusty.pem", ByteArray(0))
        assertEquals(AccountDraft.Problem.EMPTY, d.problem)
        d.take("zly.pem", null)
        assertEquals(AccountDraft.Problem.UNREADABLE, d.problem)
        assertFalse(d.ready)
        val held = key.copyOf()
        d.take("C:\\klucze\\id_ed25519", held)
        assertNull(d.problem)
        assertTrue(d.ready)
        val card = assertNotNull(d.card())
        assertEquals("", card.password)
        assertContentEquals(key, card.fileBytes())
        assertFalse(card.fileName.contains('\\'))
        d.wipe()
        assertTrue(held.all { it == 0.toByte() })
        assertTrue(d.empty)

        val dir = Files.createTempDirectory("sinuschat-draft").toFile()
        val big = File(dir, "big").apply { writeBytes(ByteArray(300_000)) }
        assertEquals(AccountCard.MAX_FILE + 1, AccountDraft.read(big)?.size)
        assertNull(AccountDraft.read(File(dir, "brak")))
        assertNull(AccountDraft.read(dir))
        dir.deleteRecursively()
    }

    @Test
    fun copiedSecretStaysOutOfClipboardHistory() {
        val own = Clipboard("test")
        SecretClipboard.override = own
        assertTrue(SecretClipboard.copy("Zaq1!"))
        assertEquals("Zaq1!", own.getData(DataFlavor.stringFlavor))
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val map = SystemFlavorMap.getDefaultFlavorMap() as SystemFlavorMap
        for (native in SecretClipboard.guards) {
            val flavor = map.getFlavorsForNative(native).first { own.isDataFlavorAvailable(it) }
            assertTrue(native in map.getNativesForFlavor(flavor))
            assertContentEquals(ByteArray(4), (own.getData(flavor) as InputStream).readBytes())
        }
    }

    companion object {
        private val CONV = "a".repeat(64) + "_me"

        private fun waitFor(timeoutMs: Long = 15_000, check: () -> Boolean) {
            val end = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < end) {
                if (check()) return
                Thread.sleep(20)
            }
            throw AssertionError("timeout")
        }
    }
}
