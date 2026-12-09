package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.call.GroupCallManager
import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test

class GroupCallDuetLiveTest {

    private fun waitFor(ms: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(250)
        }
        return check()
    }

    @Test
    fun callBothWays() {
        val target = System.getenv("SINUSCHAT_CALL_DUET") ?: return
        val log = StringBuilder()
        fun note(s: String) { log.append(System.currentTimeMillis() / 1000 % 100000).append(' ').append(s).append('\n'); File(target).writeText(log.toString()) }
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
            link.send(LinkFrame.ChatsRequest(refresh = true))
            waitFor(15_000) { frames.filterIsInstance<LinkFrame.Chats>().any { c -> c.items.any { it.isGroup && it.title.startsWith("Test grup") } } }
            val group = frames.filterIsInstance<LinkFrame.Chats>().last().items.first { it.isGroup && it.title.startsWith("Test grup") }
            val conv = group.id
            link.send(LinkFrame.GroupRequest(conv))
            waitFor(20_000) { frames.any { it is LinkFrame.GroupInfo && it.conv == conv } }

            calls.join(conv, group.title, false)
            note("A: started active=${waitFor(30_000) { calls.state.value?.phase == GroupCallManager.Phase.ACTIVE }}")
            val joined = waitFor(90_000) { calls.state.value?.tiles?.any { it.connected } == true }
            note("A: peer connected=$joined tiles=${calls.state.value?.tiles?.map { it.name.take(1) + ":" + it.connected }}")
            Thread.sleep(10_000)
            note("A: still connected=${calls.state.value?.tiles?.any { it.connected }} waiting=${calls.state.value?.waiting}")
            calls.leave()
            waitFor(10_000) { calls.state.value == null }
            note("A: left")

            val rang = waitFor(120_000) { calls.ring.value?.conv == conv }
            note("B: ring=$rang video=${calls.ring.value?.video} starter=${calls.ring.value?.starter?.take(1)}")
            if (rang) {
                calls.join(conv, group.title, calls.ring.value?.video == true)
                val ok = waitFor(45_000) { calls.state.value?.tiles?.any { it.connected } == true }
                note("B: joined connected=$ok")
                Thread.sleep(10_000)
                note("B: still connected=${calls.state.value?.tiles?.any { it.connected }}")
                calls.leave()
                waitFor(10_000) { calls.state.value == null }
                note("B: left")
            }
        } catch (e: Throwable) {
            note("error ${e::class.simpleName}: ${e.message}")
        } finally {
            link.stop()
        }
    }
}
