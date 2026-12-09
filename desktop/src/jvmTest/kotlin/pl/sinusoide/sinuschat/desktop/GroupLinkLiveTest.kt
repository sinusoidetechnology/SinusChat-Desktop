package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test

class GroupLinkLiveTest {

    private fun waitFor(ms: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(200)
        }
        return check()
    }

    @Test
    fun phoneAnswersGroupFrames() {
        val target = System.getenv("SINUSCHAT_LINK_LIVE") ?: return
        val out = StringBuilder()
        val frames = CopyOnWriteArrayList<LinkFrame>()
        val link = PhoneLink()
        link.frameListener = { frames += it }
        link.start()
        try {
            val connected = waitFor(40_000) { link.state.value is LinkState.Connected }
            out.append("connected=$connected state=${link.state.value::class.simpleName}\n")
            if (!connected) return
            link.send(LinkFrame.ChatsRequest())
            waitFor(15_000) { frames.any { it is LinkFrame.Chats } }
            val locked = frames.filterIsInstance<LinkFrame.PhoneState>().lastOrNull()?.locked
            val chats = frames.filterIsInstance<LinkFrame.Chats>().lastOrNull()?.items.orEmpty()
            val groups = chats.filter { it.isGroup }
            out.append("phoneLocked=$locked chats=${chats.size} groups=${groups.size}\n")
            for ((i, g) in groups.take(3).withIndex()) {
                link.send(LinkFrame.GroupRequest(g.id))
                link.send(LinkFrame.GroupCallQuery(g.id))
                link.send(LinkFrame.MediaListRequest(g.id, 50))
                val info = waitFor(20_000) { frames.any { it is LinkFrame.GroupInfo && it.conv == g.id } }
                waitFor(6_000) { frames.any { it is LinkFrame.MediaList && it.conv == g.id } }
                waitFor(4_000) { frames.any { it is LinkFrame.GroupCallState && it.conv == g.id } }
                val gi = frames.filterIsInstance<LinkFrame.GroupInfo>().lastOrNull { it.conv == g.id }
                val call = frames.filterIsInstance<LinkFrame.GroupCallState>().lastOrNull { it.conv == g.id }
                val media = frames.filterIsInstance<LinkFrame.MediaList>().lastOrNull { it.conv == g.id }
                out.append(
                    "group#$i info=$info ok=${gi?.ok} members=${gi?.members?.size} active=${gi?.active} admin=${gi?.admin} " +
                        "meInMembers=${gi?.members?.any { it.hash == gi.me }} rights=${gi?.rights} ttl=${gi?.ttlMs} " +
                        "callState=${call?.let { "active=${it.active} members=${it.members.size}" }} media=${media?.items?.size}\n"
                )
                if (i == 0 && gi != null && System.getenv("SINUSCHAT_LINK_MUTE") != null) {
                    val before = gi.muteUntil
                    val until = System.currentTimeMillis() + 3_600_000L
                    link.send(LinkFrame.GroupUpdate(g.id, req = "t1", muteUntil = until))
                    val r1 = waitFor(15_000) { frames.any { it is LinkFrame.GroupResult && it.req == "t1" } }
                    val ok1 = frames.filterIsInstance<LinkFrame.GroupResult>().lastOrNull { it.req == "t1" }?.ok
                    waitFor(10_000) { frames.filterIsInstance<LinkFrame.GroupInfo>().any { it.conv == g.id && it.muteUntil == until } }
                    val seen = frames.filterIsInstance<LinkFrame.GroupInfo>().lastOrNull { it.conv == g.id }?.muteUntil == until
                    val listMuted = waitFor(10_000) { frames.filterIsInstance<LinkFrame.Chats>().lastOrNull()?.items?.firstOrNull { it.id == g.id }?.muted == true }
                    link.send(LinkFrame.GroupUpdate(g.id, req = "t2", muteUntil = before))
                    val r2 = waitFor(15_000) { frames.any { it is LinkFrame.GroupResult && it.req == "t2" } }
                    val restored = waitFor(10_000) { frames.filterIsInstance<LinkFrame.GroupInfo>().lastOrNull { it.conv == g.id }?.muteUntil == before }
                    out.append("mute result=$r1/$ok1 infoUpdated=$seen listMuted=$listMuted restore=$r2 restored=$restored before=${if (before == 0L) 0 else "set"}\n")
                }
            }
        } finally {
            link.stop()
            File(target).writeText(out.toString())
        }
    }
}
