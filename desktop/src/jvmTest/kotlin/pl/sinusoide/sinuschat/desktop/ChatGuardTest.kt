package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.ai.AiTrust
import pl.sinusoide.sinuschat.desktop.chat.ChatCache
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.security.KeyGuard
import pl.sinusoide.sinuschat.desktop.security.SecretClipboard
import pl.sinusoide.sinuschat.desktop.update.DesktopUpdater
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.LinkBeacon
import pl.sinusoide.sinuschat.link.LinkFrame
import pl.sinusoide.sinuschat.link.PairingCode
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatGuardTest {

    private class Discover(@Volatile var phone: PhoneLinkFlowTest.FakePhone?) : Discovery {
        override fun start() {}
        override fun refresh() {}
        override fun stop() {}
        override fun candidates() = phone?.let {
            listOf(Discovery.Candidate(LinkBeacon.create(it.identity, it.known.toList()), "127.0.0.1", it.server.localPort, System.currentTimeMillis()))
        }.orEmpty()
    }

    private fun folder(): File = Files.createTempDirectory("sinuschat-guarded").toFile()

    private fun msg(id: String, at: Long) = ChatMessage(id, "c", "peer", mine = false, text = id, at = at, status = "sent")

    @AfterTest
    fun reset() {
        SecretClipboard.override = null
    }

    @Test
    fun chatsWaitForThePinAndMergeWithWhatThePhoneSent() {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-guard").toString())
        val dir = folder()
        val file = "guard-${UUID.randomUUID().toString().take(8)}.bin"
        val names = listOf(KeyGuard.CHATS)
        val first = KeyGuard(file, names)
        try {
            val before = ChatCache(dir, first)
            before.saveChats(listOf(ChatSummary("c", "Ania", lastAt = 5)), false)
            before.saveMessages("c", listOf(msg("a", 1), msg("b", 2), msg("gone", 3)))
            before.saveDrafts(mapOf("c" to "szkic"))
            before.flush()
            assertTrue(first.set("482916"))

            val guard = KeyGuard(file, names)
            val cache = ChatCache(dir, guard)
            assertFalse(cache.ready)
            assertTrue(cache.loadChats().first.isEmpty())
            val link = PhoneLink(Discover(null))
            val store = ChatStore(link, cache)
            val deliver = link.frameListener!!
            assertTrue(store.chats.value.isEmpty())
            store.open("c")
            deliver(LinkFrame.MessagesDeleted("c", listOf("gone")))
            deliver(LinkFrame.Messages("c", listOf(msg("d", 4)), LinkFrame.MODE_LATEST, more = true))
            assertEquals(listOf("d"), store.messages.value.map { it.id })

            assertTrue(guard.open("482916"))
            waitFor { store.messages.value.size == 3 && store.chats.value.size == 1 && store.drafts.value.isNotEmpty() }
            assertEquals(listOf("a", "b", "d"), store.messages.value.map { it.id })
            assertEquals("szkic", store.drafts.value["c"])
            store.shutdown()
            assertEquals(listOf("a", "b", "d"), ChatCache(dir, guard).loadMessages("c").map { it.id })
        } finally {
            KeyGuard(file, names).also { it.open("482916"); it.release(); it.drop() }
        }
    }

    @Test
    fun nothingWaitsForTheNextPhoneAfterUnpairing() {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-queue").toString())
        SecureStore.delete("device.bin")
        val old = PhoneLinkFlowTest.FakePhone().also { it.features = listOf(LinkFrame.FEATURE_ACCOUNT, LinkFrame.FEATURE_LOCATION) }
        val fresh = PhoneLinkFlowTest.FakePhone().also { it.features = listOf(LinkFrame.FEATURE_ACCOUNT, LinkFrame.FEATURE_LOCATION) }
        val discover = Discover(old)
        val link = PhoneLink(discover)
        val store = ChatStore(link, ChatCache(folder()))
        try {
            link.start()
            old.pending = assertNotNull(PairingCode.decode((link.state.value as LinkState.Pairing).code))
            waitFor { link.isConnected && link.features.value != null }
            link.frameListener!!(LinkFrame.Chats(listOf(ChatSummary("c", "Ania", lastAt = 1))))
            store.open("c")
            discover.phone = null
            old.connection!!.close(LinkFrame.BYE_CLOSING)
            waitFor { !link.isConnected }

            assertTrue(store.send("tylko dla starego telefonu", null))
            assertTrue(store.sendPlace("c", pl.sinusoide.sinuschat.link.GeoPoint.parse("52.2297, 21.0122")!!))
            store.deleteMessages("c", listOf("x"), 1_500)
            assertTrue(store.uploads.stageImage("c", BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB)))
            val picture = store.uploads.staged.value["c"]!!.single().file
            assertTrue(picture.isFile)

            link.unpair()
            assertFalse(store.uploads.hasStaged("c"))
            assertFalse(picture.exists())
            assertTrue(store.chats.value.isEmpty())
            discover.phone = fresh
            fresh.pending = assertNotNull(PairingCode.decode((link.state.value as LinkState.Pairing).code))
            link.retryNow()
            waitFor { link.isConnected && link.features.value != null }
            Thread.sleep(2_000)
            assertTrue(fresh.received.none { it is LinkFrame.SendText || it is LinkFrame.SendLocation || it is LinkFrame.DeleteMessages }, fresh.received.toString())
        } finally {
            link.stop()
            old.server.close()
            fresh.server.close()
        }
    }

    @Test
    fun secretLeavesTheClipboardUnlessSomethingElseIsThere() {
        val own = Clipboard("test")
        SecretClipboard.override = own
        assertTrue(SecretClipboard.copy("Zaq1!", keepMs = 200))
        assertEquals("Zaq1!", own.getData(DataFlavor.stringFlavor))
        waitFor { own.getData(DataFlavor.stringFlavor) == "" }
        assertTrue(SecretClipboard.copy("Zaq2!", keepMs = 200))
        val other = StringSelection("notatka")
        own.setContents(other, other)
        Thread.sleep(500)
        assertEquals("notatka", own.getData(DataFlavor.stringFlavor))
        assertTrue(SecretClipboard.copy("Zaq3!"))
        SecretClipboard.clear()
        assertEquals("", own.getData(DataFlavor.stringFlavor))
    }

    @Test
    fun changedAssistantFilesAreRefused() {
        var saved: ByteArray? = null
        fun trust() = AiTrust({ saved }, { saved = it })
        val dir = folder()
        val model = File(dir, "m.gguf").apply { writeBytes(ByteArray(4000) { it.toByte() }) }
        val sha = AiTrust.sha256(model)!!
        assertFalse(trust().check(model, "0".repeat(64)))
        assertTrue(trust().check(model, sha))
        model.writeBytes(ByteArray(4000) { (it + 1).toByte() })
        model.setLastModified(System.currentTimeMillis() + 5_000)
        assertFalse(trust().check(model, sha))

        val engine = File(dir, "engine-b1").apply { mkdirs() }
        File(engine, "llama-server.exe").writeBytes(byteArrayOf(1, 2, 3))
        File(engine, "readme.txt").writeText("a")
        trust().rememberFolder(engine)
        assertTrue(trust().checkFolder(engine))
        File(engine, "readme.txt").writeText("b")
        assertTrue(trust().checkFolder(engine))
        File(engine, "ggml.dll").writeBytes(byteArrayOf(9))
        assertFalse(trust().checkFolder(engine))
        File(engine, "ggml.dll").delete()
        File(engine, "llama-server.exe").writeBytes(byteArrayOf(1, 2, 4))
        assertFalse(trust().checkFolder(engine))
    }

    @Test
    fun changedInstallerIsNotStarted() {
        val file = File(folder(), "SinusChat-Setup-9.9.exe").apply { writeBytes(ByteArray(900)) }
        assertNull(DesktopUpdater.launchInstaller(file, "0".repeat(64)))
        assertNull(DesktopUpdater.launchInstaller(file, ""))
        assertNull(DesktopUpdater.launchInstaller(File(file.parentFile, "none.exe"), "0".repeat(64)))
    }

    private fun waitFor(timeoutMs: Long = 15_000, check: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (check()) return
            Thread.sleep(20)
        }
        throw AssertionError("timeout")
    }
}
