package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.call.GroupCallManager
import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test

class GroupActionsLiveTest {

    private fun waitFor(ms: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(200)
        }
        return check()
    }

    private fun silenceWav(ms: Int): ByteArray {
        val rate = LinkFrame.VOICE_RATE
        val samples = rate * ms / 1000
        val data = samples * 2
        val out = ByteArrayOutputStream()
        fun int(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
        fun short(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
        out.write("RIFF".toByteArray()); int(36 + data); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); int(16); short(1); short(1); int(rate); int(rate * 2); short(2); short(16)
        out.write("data".toByteArray()); int(data)
        out.write(ByteArray(data))
        return out.toByteArray()
    }

    @Test
    fun reactionEditVoiceAndCall() {
        val target = System.getenv("SINUSCHAT_LINK_SEND") ?: return
        val log = StringBuilder()
        fun note(s: String) { log.append(s).append('\n'); File(target).writeText(log.toString()) }
        val frames = CopyOnWriteArrayList<LinkFrame>()
        val link = PhoneLink()
        val calls = GroupCallManager(link)
        link.frameListener = { f ->
            frames += f
            calls.onFrame(f)
        }
        link.start()
        try {
            if (!waitFor(40_000) { link.state.value is LinkState.Connected }) { note("not connected"); return }
            link.send(LinkFrame.ChatsRequest())
            waitFor(15_000) { frames.any { it is LinkFrame.Chats } }
            val group = frames.filterIsInstance<LinkFrame.Chats>().last().items.firstOrNull { it.isGroup } ?: run { note("no group"); return }
            val conv = group.id
            link.send(LinkFrame.GroupRequest(conv))
            waitFor(20_000) { frames.any { it is LinkFrame.GroupInfo && it.conv == conv } }
            val me = frames.filterIsInstance<LinkFrame.GroupInfo>().last { it.conv == conv }.me
            link.send(LinkFrame.OpenChat(conv, 80))
            waitFor(15_000) { frames.any { it is LinkFrame.Messages && it.conv == conv } }
            fun latest(): List<ChatMessage> = frames.filterIsInstance<LinkFrame.Messages>().lastOrNull { it.conv == conv && it.mode == LinkFrame.MODE_LATEST }?.items.orEmpty()
            fun find(id: String): ChatMessage? = latest().firstOrNull { it.id == id }
            note("opened messages=${latest().size}")

            val other = latest().lastOrNull { !it.mine && it.kind != ChatMessage.KIND_SYSTEM }
            if (other != null) {
                link.send(LinkFrame.ReactMessage(conv, other.id, "👍"))
                val added = waitFor(15_000) { find(other.id)?.reactions?.get(me) == "👍" }
                Thread.sleep(3_000)
                link.send(LinkFrame.ReactMessage(conv, other.id, "👍"))
                val removed = waitFor(15_000) { find(other.id)?.reactions?.containsKey(me) == false }
                note("reaction added=$added removed=$removed")
            } else note("reaction skipped: no message from others")

            val textId = UUID.randomUUID().toString()
            link.send(LinkFrame.SendText(textId, conv, "Test SinusChat z komputera (zaraz zniknie)"))
            val sent = waitFor(20_000) { frames.any { it is LinkFrame.SendResult && it.id == textId } }
            val sentOk = frames.filterIsInstance<LinkFrame.SendResult>().lastOrNull { it.id == textId }?.ok
            val shown = waitFor(15_000) { find(textId)?.status?.let { it == ChatMessage.STATUS_SENT || it == ChatMessage.STATUS_DELIVERED || it == ChatMessage.STATUS_READ } == true }
            link.send(LinkFrame.EditMessage(conv, textId, "Test SinusChat z komputera, poprawiony (zaraz zniknie)"))
            val edited = waitFor(15_000) { find(textId)?.let { it.edited && it.text.contains("poprawiony") } == true }
            note("text sent=$sent ok=$sentOk visible=$shown edited=$edited")

            val before = latest().map { it.id }.toSet()
            val wav = silenceWav(2_000)
            val req = UUID.randomUUID().toString()
            val batch = "voice-" + UUID.randomUUID()
            var up = link.send(LinkFrame.UploadStart(req, batch, "voice.wav", "audio/wav", wav.size.toLong()))
            wav.asList().chunked(LinkFrame.CHUNK_BYTES).forEachIndexed { i, part ->
                up = up && link.send(LinkFrame.UploadChunk(req, i, java.util.Base64.getEncoder().encodeToString(part.toByteArray())))
            }
            up = up && link.send(LinkFrame.UploadEnd(req)) && link.send(LinkFrame.VoiceCommit(batch, conv, req))
            val result = waitFor(60_000) { frames.any { it is LinkFrame.UploadResult && it.batch == batch } }
            val r = frames.filterIsInstance<LinkFrame.UploadResult>().lastOrNull { it.batch == batch }
            waitFor(15_000) { latest().any { it.mine && it.kind == ChatMessage.KIND_VOICE && it.id !in before } }
            val voice = latest().lastOrNull { it.mine && it.kind == ChatMessage.KIND_VOICE && it.id !in before }
            note("voice upload=$up result=$result ok=${r?.ok} error=${r?.error} message=${voice != null} status=${voice?.status} duration=${voice?.durationMs}")

            Thread.sleep(4_000)
            val toDelete = listOfNotNull(textId.takeIf { find(it) != null }, voice?.id)
            link.send(LinkFrame.DeleteMessages(conv, toDelete))
            val gone = waitFor(20_000) { toDelete.none { find(it) != null } }
            note("deleted ${toDelete.size} gone=$gone")

            calls.join(conv, group.title, false)
            val active = waitFor(30_000) { calls.state.value?.phase == GroupCallManager.Phase.ACTIVE }
            val inState = waitFor(15_000) { calls.running.value[conv]?.members?.contains(me) == true }
            note("call active=$active meInServerState=$inState end=${calls.state.value?.endReason}")
            var peers = 0
            val until = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < until) {
                peers = maxOf(peers, calls.state.value?.tiles?.count { it.connected } ?: 0)
                Thread.sleep(500)
            }
            calls.leave()
            val left = waitFor(10_000) { calls.state.value?.phase != GroupCallManager.Phase.ACTIVE }
            val serverLeft = waitFor(15_000) { calls.running.value[conv]?.members?.contains(me) != true }
            note("call connectedPeers=$peers left=$left serverLeft=$serverLeft")
        } catch (e: Throwable) {
            note("error ${e::class.simpleName}: ${e.message}")
        } finally {
            link.stop()
        }
    }
}
