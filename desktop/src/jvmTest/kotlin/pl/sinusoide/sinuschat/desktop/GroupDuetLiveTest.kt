package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.link.ChatMessage
import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test

class GroupDuetLiveTest {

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
        val data = rate * ms / 1000 * 2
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
    fun duet() {
        val target = System.getenv("SINUSCHAT_LINK_DUET") ?: return
        val steps = System.getenv("SINUSCHAT_DUET_STEPS").orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        val watchMs = (System.getenv("SINUSCHAT_DUET_WATCH") ?: "120").toLong() * 1000L
        val log = StringBuilder()
        fun note(s: String) { log.append(s).append('\n'); File(target).writeText(log.toString()) }
        val frames = CopyOnWriteArrayList<LinkFrame>()
        val link = PhoneLink()
        link.frameListener = { frames += it }
        link.start()
        try {
            if (!waitFor(40_000) { link.state.value is LinkState.Connected }) { note("not connected"); return }
            link.send(LinkFrame.ChatsRequest(refresh = true))
            waitFor(15_000) { frames.filterIsInstance<LinkFrame.Chats>().any { c -> c.items.any { it.isGroup && it.title.startsWith("Test grup") } } }
            val group = frames.filterIsInstance<LinkFrame.Chats>().lastOrNull()?.items?.firstOrNull { it.isGroup && it.title.startsWith("Test grup") }
                ?: run { note("no test group"); return }
            val conv = group.id
            link.send(LinkFrame.GroupRequest(conv))
            waitFor(20_000) { frames.any { it is LinkFrame.GroupInfo && it.conv == conv } }
            val me = frames.filterIsInstance<LinkFrame.GroupInfo>().last { it.conv == conv }.me
            link.send(LinkFrame.OpenChat(conv, 80))
            waitFor(15_000) { frames.any { it is LinkFrame.Messages && it.conv == conv } }
            fun latest(): List<ChatMessage> = frames.filterIsInstance<LinkFrame.Messages>().lastOrNull { it.conv == conv && it.mode == LinkFrame.MODE_LATEST }?.items.orEmpty()
            fun find(id: String): ChatMessage? = latest().firstOrNull { it.id == id }
            fun dump(tag: String) {
                note("-- $tag")
                for (m in latest().takeLast(8)) {
                    note("  ${if (m.mine) "PC " else "S  "} ${m.kind} '${m.text.take(50)}' edited=${m.edited} status=${m.status} dur=${m.durationMs} reactions=${m.reactions.map { it.key.take(6) + it.value }} id=${m.id.take(8)}")
                }
            }
            dump("start")
            if ("send" in steps) {
                val id = UUID.randomUUID().toString()
                link.send(LinkFrame.SendText(id, conv, "Wiadomosc z komputera"))
                val ok = waitFor(20_000) { find(id)?.status == ChatMessage.STATUS_SENT || find(id)?.status == ChatMessage.STATUS_DELIVERED || find(id)?.status == ChatMessage.STATUS_READ }
                note("pc text sent=$ok id=${id.take(8)}")
                File(target + ".pcid").writeText(id)
            }
            if ("react" in steps) {
                val other = latest().lastOrNull { !it.mine && it.kind != ChatMessage.KIND_SYSTEM }
                if (other != null) {
                    link.send(LinkFrame.ReactMessage(conv, other.id, "👍"))
                    note("pc react on ${other.id.take(8)} ok=${waitFor(15_000) { find(other.id)?.reactions?.get(me) == "👍" }}")
                }
            }
            if ("edit" in steps) {
                val id = File(target + ".pcid").takeIf { it.exists() }?.readText()
                    ?: latest().lastOrNull { it.mine && it.kind == ChatMessage.KIND_TEXT }?.id
                if (id != null) {
                    link.send(LinkFrame.EditMessage(conv, id, "Wiadomosc z komputera (poprawiona)"))
                    note("pc edit ok=${waitFor(15_000) { find(id)?.edited == true }}")
                }
            }
            if ("voice" in steps) {
                val wav = silenceWav(3_000)
                val req = UUID.randomUUID().toString()
                val batch = "voice-" + UUID.randomUUID()
                var up = link.send(LinkFrame.UploadStart(req, batch, "voice.wav", "audio/wav", wav.size.toLong()))
                wav.asList().chunked(LinkFrame.CHUNK_BYTES).forEachIndexed { i, part ->
                    up = up && link.send(LinkFrame.UploadChunk(req, i, java.util.Base64.getEncoder().encodeToString(part.toByteArray())))
                }
                up = up && link.send(LinkFrame.UploadEnd(req)) && link.send(LinkFrame.VoiceCommit(batch, conv, req))
                waitFor(60_000) { frames.any { it is LinkFrame.UploadResult && it.batch == batch } }
                note("pc voice ok=${frames.filterIsInstance<LinkFrame.UploadResult>().lastOrNull { it.batch == batch }?.ok}")
            }
            val end = System.currentTimeMillis() + watchMs
            var last = ""
            while (System.currentTimeMillis() < end) {
                val sig = latest().takeLast(8).joinToString { "${it.id}${it.text}${it.edited}${it.reactions}${it.status}" }
                if (sig != last) {
                    last = sig
                    dump("t+" + ((watchMs - (end - System.currentTimeMillis())) / 1000) + "s")
                }
                Thread.sleep(1_000)
            }
            dump("end")
        } catch (e: Throwable) {
            note("error ${e::class.simpleName}: ${e.message}")
        } finally {
            link.stop()
        }
    }
}
