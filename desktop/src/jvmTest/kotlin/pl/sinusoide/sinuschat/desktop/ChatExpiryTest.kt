package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.chat.ChatCache
import pl.sinusoide.sinuschat.desktop.chat.ChatStore
import pl.sinusoide.sinuschat.desktop.chat.MediaVault
import pl.sinusoide.sinuschat.desktop.chat.withoutExpired
import pl.sinusoide.sinuschat.desktop.i18n.ChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.ContactStrings
import pl.sinusoide.sinuschat.desktop.i18n.DetailStrings
import pl.sinusoide.sinuschat.desktop.ui.chat.ChatFormat
import pl.sinusoide.sinuschat.desktop.ui.chat.Countdown
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.ChatSummary
import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatExpiryTest {

    private val link = run {
        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-expiry").toString())
        PhoneLink(object : Discovery {
            override fun start() {}
            override fun refresh() {}
            override fun candidates() = emptyList<Discovery.Candidate>()
            override fun stop() {}
        })
    }

    private fun msg(id: String, at: Long, expiresAt: Long? = null, kind: String = ChatMessage.KIND_TEXT) =
        ChatMessage(id, "c", "s", text = id, at = at, expiresAt = expiresAt, kind = kind)

    private fun folder(): File = Files.createTempDirectory("sinuschat-cache").toFile()

    private fun until(check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(20)
        }
        return check()
    }

    @Test
    fun onlyPassedMomentsCount() {
        val list = listOf(msg("forever", 1), msg("unset", 2, 0L), msg("past", 3, 99L), msg("now", 4, 100L), msg("later", 5, 101L))
        assertEquals(listOf("forever", "unset", "later"), withoutExpired(list, 100L).map { it.id })
    }

    @Test
    fun timedMessageLeavesWithoutThePhone() {
        val store = ChatStore(link, ChatCache(folder()))
        val deliver = link.frameListener!!
        val now = System.currentTimeMillis()
        deliver(LinkFrame.Chats(listOf(ChatSummary("c", "Ania", lastText = "secret", lastAt = now, lastKind = ChatMessage.KIND_TEXT))))
        store.open("c")
        store.media.vault.put(MediaVault.fileKey("secret"), ByteArray(64) { 1 }, MediaVault.Meta("c", ChatMessage.KIND_PHOTO))
        deliver(LinkFrame.Messages("c", listOf(msg("stays", now - 1_000), msg("secret", now, now + 900)), LinkFrame.MODE_LATEST, more = false))
        assertEquals(listOf("stays", "secret"), store.messages.value.map { it.id })
        assertTrue(store.media.vault.has(MediaVault.fileKey("secret")))

        assertTrue(until { store.messages.value.map { it.id } == listOf("stays") })
        assertTrue(until { !store.media.vault.has(MediaVault.fileKey("secret")) })
        assertTrue(until { store.chats.value.first().lastText == "stays" })
    }

    @Test
    fun expiredWhileClosedIsGoneAtStart() {
        val dir = folder()
        val now = System.currentTimeMillis()
        val before = ChatCache(dir)
        before.saveChats(listOf(ChatSummary("c", "Ania", lastText = "secret", lastAt = now - 5_000)), false)
        before.saveMessages("c", listOf(msg("stays", now - 9_000), msg("secret", now - 5_000, now - 1_000)))
        before.flush()
        assertEquals(2, ChatCache(dir).loadMessages("c").size)

        val cache = ChatCache(dir)
        val store = ChatStore(link, cache)
        assertTrue(until { store.chats.value.first().lastText == "stays" })
        cache.flush()
        assertEquals(listOf("stays"), ChatCache(dir).loadMessages("c").map { it.id })
    }

    @Test
    fun lastMessageGoneLeavesTheClock() {
        val store = ChatStore(link, ChatCache(folder()))
        val deliver = link.frameListener!!
        val now = System.currentTimeMillis()
        val until = now + 700
        deliver(LinkFrame.Chats(listOf(
            ChatSummary("c", "Ania", lastText = "secret", lastAt = now, lastExpiresAt = until),
            ChatSummary("d", "Bartek", lastText = "never opened", lastAt = now, lastExpiresAt = until),
            ChatSummary("e", "Celina", lastText = "plain", lastAt = now)
        )))
        store.open("c")
        deliver(LinkFrame.Messages("c", listOf(msg("secret", now, until)), LinkFrame.MODE_LATEST, more = false))
        assertEquals("secret", store.chats.value.first().lastText)

        assertTrue(until { store.chats.value.take(2).all { it.lastKind == ChatMessage.KIND_VANISHED } })
        assertTrue(store.chats.value.take(2).all { it.lastText.isEmpty() && it.lastExpiresAt == null && it.lastAt == now })
        assertEquals("plain", store.chats.value[2].lastText)
        assertEquals(ContactStrings.PL.disappearing, ChatFormat.listPreview(ChatMessage.KIND_VANISHED, "", ChatStrings.PL))
    }

    @Test
    fun previewOfUnopenedChatFallsBackToWhatIsKept() {
        val dir = folder()
        val now = System.currentTimeMillis()
        val before = ChatCache(dir)
        before.saveChats(listOf(
            ChatSummary("c", "Ania", lastText = "secret", lastAt = now - 5_000, lastExpiresAt = now - 1_000),
            ChatSummary("d", "Bartek", lastText = "secret", lastAt = now - 5_000, lastExpiresAt = now - 1_000)
        ), false)
        before.saveMessages("c", listOf(msg("stays", now - 9_000)))
        before.flush()

        val store = ChatStore(link, ChatCache(dir))
        assertTrue(store.chats.value.none { it.lastText == "secret" })
        assertTrue(until { store.chats.value.first().lastText == "stays" })
        assertEquals(ChatMessage.KIND_TEXT, store.chats.value.first().lastKind)
        assertEquals(ChatMessage.KIND_VANISHED, store.chats.value.last().lastKind)
    }

    @Test
    fun deletingRemovesSavedMedia() {
        val store = ChatStore(link, ChatCache(folder()))
        val deliver = link.frameListener!!
        val now = System.currentTimeMillis()
        deliver(LinkFrame.Chats(listOf(ChatSummary("c", "Ania", lastAt = now))))
        store.open("c")
        deliver(LinkFrame.Messages("c", listOf(msg("a", now - 2), msg("b", now - 1)), LinkFrame.MODE_LATEST, more = false))
        for (id in listOf("a", "b")) store.media.vault.put(MediaVault.fileKey(id), ByteArray(64) { 2 }, MediaVault.Meta("c", ChatMessage.KIND_PHOTO))
        deliver(LinkFrame.MessagesDeleted("c", listOf("a")))
        assertFalse(store.media.vault.has(MediaVault.fileKey("a")))
        assertTrue(store.media.vault.has(MediaVault.fileKey("b")))
    }

    @Test
    fun draftsSurviveRestart() {
        val dir = folder()
        val cache = ChatCache(dir)
        val store = ChatStore(link, cache)
        link.frameListener!!(LinkFrame.Chats(listOf(ChatSummary("c", "Ania"), ChatSummary("d", "Bartek"))))
        store.saveDraft("c", "nie skończone")
        store.saveDraft("d", "   ")
        store.saveDraft("unknown", "x")
        cache.saveChats(store.chats.value, false)
        cache.flush()
        assertEquals(mapOf("c" to "nie skończone"), ChatStore(link, ChatCache(dir)).drafts.value)
        store.saveDraft("c", "")
        cache.flush()
        assertTrue(ChatCache(dir).loadDrafts().isEmpty())
    }

    @Test
    fun countdownReadsExactly() {
        val s = DetailStrings.PL
        assertEquals("42 s", Countdown.text(42_000, s))
        assertEquals("42 s", Countdown.text(41_001, s))
        assertEquals("4 min 05 s", Countdown.text(245_000, s))
        assertEquals("7 h 59 min 12 s", Countdown.text(28_752_000, s))
        assertEquals("6 d 23 h 12 min", Countdown.text((6 * 86_400L + 23 * 3_600 + 12 * 60 + 5) * 1_000, s))
        assertEquals("0 s", Countdown.text(-5, s))
        assertEquals(1_000L, Countdown.nextChange(42_000))
        assertEquals(1L, Countdown.nextChange(41_001))
        for (left in listOf(1L, 999L, 60_000L, 86_400_000L, 86_461_234L, 600_000_123L)) {
            val next = left - Countdown.nextChange(left)
            assertTrue(Countdown.text(left, s) != Countdown.text(next, s), "left=$left")
            if (Countdown.nextChange(left) > 1) assertEquals(Countdown.text(left, s), Countdown.text(next + 1, s), "left=$left")
        }
    }
}
