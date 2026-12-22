package pl.sinusoide.sinuschat.desktop

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pl.sinusoide.sinuschat.desktop.call.CallEngine
import pl.sinusoide.sinuschat.desktop.call.GroupCallEngine
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroupCallEngineTest {

    private class Node(val hash: String, val exec: ScheduledExecutorService) {
        lateinit var engine: GroupCallEngine
        val frames = ConcurrentHashMap<String, Int>()
    }

    private fun waitFor(timeoutMs: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(100)
        }
        return check()
    }

    private fun throughPhone(from: Node, peer: String, body: JsonObject): JsonObject {
        if (body["t"]?.jsonPrimitive?.content != "offer" || body["r"] != null) return body
        val key = Base64.getEncoder().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })
        from.exec.execute { from.engine.onSignal(peer, buildJsonObject { put("t", "fkey"); put("k", key) }) }
        return JsonObject(body + ("fk" to JsonPrimitive(key)))
    }

    private fun <T> on(node: Node, block: () -> T): T = node.exec.submit<T> { block() }.get(10, TimeUnit.SECONDS)

    @Test
    fun threeWayMeshConnectsAndSharesScreen() {
        val hashes = listOf("a".repeat(64), "b".repeat(64), "c".repeat(64))
        val nodes = hashes.map { Node(it, Executors.newSingleThreadScheduledExecutor()) }
        val byHash = nodes.associateBy { it.hash }
        val signals = java.util.concurrent.atomic.AtomicInteger()
        for (n in nodes) {
            n.engine = GroupCallEngine(
                me = n.hash,
                ice = emptyList(),
                relayOnly = false,
                exec = n.exec,
                signal = { peer, body ->
                    signals.incrementAndGet()
                    val wire = throughPhone(n, peer, body).toString()
                    val target = byHash.getValue(peer)
                    target.exec.execute { target.engine.onSignal(n.hash, Json.parseToJsonElement(wire).jsonObject) }
                },
                onChange = {},
                onRemoteFrame = { peer, _, _ -> n.frames.merge(peer, 1, Int::plus) },
                onLocalFrame = {}
            )
        }
        try {
            for (n in nodes) on(n) { n.engine.open(false) }
            for (n in nodes) on(n) { n.engine.onState(hashes) }
            val connected = waitFor(25_000) {
                nodes.all { n -> on(n) { n.engine.peers().size == 2 && n.engine.peers().all { it.connected } } }
            }
            assertTrue(connected, "siatka nie połączyła się, sygnałów: ${signals.get()}, stany: " +
                nodes.joinToString { n -> n.hash.take(1) + "=" + on(n) { n.engine.peers().map { it.hash.take(1) + ":" + it.connected } } })

            val target = CallEngine.shareTargets().firstOrNull { !it.window }
            assertTrue(target != null, "brak ekranów do udostępnienia")
            val a = nodes[0]
            assertEquals(GroupCallEngine.Attach.OK, on(a) { a.engine.startShare(target!!) })
            val seen = waitFor(15_000) { nodes.drop(1).all { (it.frames[a.hash] ?: 0) >= 3 } }
            assertTrue(seen, "obraz ekranu nie dotarł: ${nodes.map { it.frames }}")
            val flagged = waitFor(5_000) {
                nodes.drop(1).all { n -> on(n) { n.engine.peers().first { it.hash == a.hash }.screenOn } }
            }
            assertTrue(flagged, "brak sygnału media o ekranie")
            on(a) { a.engine.stopShare() }
            assertTrue(!on(a) { a.engine.sharing })

            on(nodes[2]) { nodes[2].engine.close() }
            for (n in nodes.take(2)) on(n) { n.engine.onState(hashes.take(2)) }
            val shrunk = waitFor(5_000) { nodes.take(2).all { n -> on(n) { n.engine.peers().size == 1 } } }
            assertTrue(shrunk, "rozłączony uczestnik nie zniknął")
        } finally {
            for (n in nodes) {
                runCatching { on(n) { n.engine.close() } }
                n.exec.shutdownNow()
            }
        }
    }
}
