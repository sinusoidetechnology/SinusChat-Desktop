package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test

class GroupProbeLiveTest {

    private fun waitFor(ms: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(200)
        }
        return check()
    }

    @Test
    fun listGroups() {
        val target = System.getenv("SINUSCHAT_LINK_PROBE") ?: return
        val out = StringBuilder()
        val frames = CopyOnWriteArrayList<LinkFrame>()
        val link = PhoneLink()
        link.frameListener = { frames += it }
        link.start()
        try {
            if (!waitFor(40_000) { link.state.value is LinkState.Connected }) { out.append("not connected\n"); return }
            link.send(LinkFrame.ChatsRequest(refresh = true))
            waitFor(15_000) { frames.any { it is LinkFrame.Chats } }
            Thread.sleep(3_000)
            val chats = frames.filterIsInstance<LinkFrame.Chats>().last().items
            for (c in chats) {
                out.append("chat group=${c.isGroup} id=${c.id.take(10)} peer=${c.peer.take(8)} title=${c.title.take(1)}… unread=${c.unread}\n")
                if (c.isGroup) {
                    link.send(LinkFrame.GroupRequest(c.id))
                    waitFor(20_000) { frames.any { it is LinkFrame.GroupInfo && it.conv == c.id } }
                    val g = frames.filterIsInstance<LinkFrame.GroupInfo>().lastOrNull { it.conv == c.id }
                    out.append("  me=${g?.me?.take(8)} members=${g?.members?.map { it.hash.take(8) + (if (it.admin) "*" else "") }} active=${g?.active}\n")
                }
            }
        } finally {
            link.stop()
            File(target).writeText(out.toString())
        }
    }
}
