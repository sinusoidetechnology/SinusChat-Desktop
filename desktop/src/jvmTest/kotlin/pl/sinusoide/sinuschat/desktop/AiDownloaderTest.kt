package pl.sinusoide.sinuschat.desktop

import com.sun.net.httpserver.HttpServer
import pl.sinusoide.sinuschat.desktop.ai.AiArtifacts
import pl.sinusoide.sinuschat.desktop.ai.AiDownloader
import pl.sinusoide.sinuschat.desktop.ai.AiFile
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AiDownloaderTest {

    private val payload = Random(7).nextBytes(3 * 1024 * 1024 + 123)
    private val sha = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }

    private fun serve(dropFirst: Boolean, agents: MutableList<String>, ranges: MutableList<String>): HttpServer {
        val hits = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/m.gguf") { ex ->
            agents += ex.requestHeaders.getFirst("User-Agent").orEmpty()
            val range = ex.requestHeaders.getFirst("Range")
            ranges += range.orEmpty()
            val start = range?.removePrefix("bytes=")?.substringBefore('-')?.toLong() ?: 0L
            val body = payload.copyOfRange(start.toInt(), payload.size)
            if (range != null) ex.responseHeaders.add("Content-Range", "bytes $start-${payload.size - 1}/${payload.size}")
            ex.sendResponseHeaders(if (range != null) 206 else 200, body.size.toLong())
            ex.responseBody.use { out ->
                if (dropFirst && hits.getAndIncrement() == 0) {
                    out.write(body, 0, body.size / 2)
                    out.flush()
                    ex.close()
                    return@createContext
                }
                out.write(body)
            }
        }
        server.start()
        return server
    }

    @Test
    fun resumesAfterDropAndVerifies() {
        val agents = mutableListOf<String>()
        val ranges = mutableListOf<String>()
        val server = serve(dropFirst = true, agents = agents, ranges = ranges)
        try {
            val dir = Files.createTempDirectory("ai-dl").toFile()
            val target = File(dir, "m.gguf")
            val url = "http://127.0.0.1:${server.address.port}/m.gguf"
            var verified = false
            val outcome = AiDownloader("SinusChat-Desktop/test").fetch(
                AiFile("m.gguf", payload.size.toLong(), sha, url), target, { _, _ -> }, { verified = true }
            )
            assertTrue(outcome is AiDownloader.Outcome.Done, outcome.toString())
            assertTrue(verified)
            assertTrue(target.readBytes().contentEquals(payload))
            assertFalse(File(dir, "m.gguf.part").exists())
            assertTrue(agents.all { it.startsWith("SinusChat-Desktop/") })
            assertTrue(ranges.drop(1).any { it.startsWith("bytes=") && it != "bytes=0-" }, ranges.toString())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun rejectsWrongChecksum() {
        val server = serve(dropFirst = false, agents = mutableListOf(), ranges = mutableListOf())
        try {
            val dir = Files.createTempDirectory("ai-dl").toFile()
            val target = File(dir, "m.gguf")
            val outcome = AiDownloader().fetch(
                AiFile("m.gguf", payload.size.toLong(), "00".repeat(32), "http://127.0.0.1:${server.address.port}/m.gguf"),
                target, { _, _ -> }, {}
            )
            assertTrue(outcome is AiDownloader.Outcome.BadFile)
            assertFalse(target.exists())
            assertFalse(File(dir, "m.gguf.part").exists())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun unzipRefusesPathEscape() {
        val dir = Files.createTempDirectory("ai-zip").toFile()
        val good = File(dir, "good.zip")
        ZipOutputStream(good.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("llama-server.exe")); z.write(byteArrayOf(1, 2, 3)); z.closeEntry()
        }
        val into = File(dir, "engine")
        assertTrue(AiDownloader.unzip(good, into))
        assertEquals(3L, File(into, "llama-server.exe").length())
        val bad = File(dir, "bad.zip")
        ZipOutputStream(bad.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("../evil.exe")); z.write(byteArrayOf(1)); z.closeEntry()
        }
        assertFalse(AiDownloader.unzip(bad, File(dir, "engine2")))
        assertFalse(File(dir, "evil.exe").exists())
    }

    @Test
    fun artifactsBecomeOfficeFiles() {
        val answer = "Proszę, oto prezentacja.\n\n```pptx\n## Kraków\n- Wawel\n- Rynek\n## Historia\n- Stolica do 1596\n```"
        val parsed = AiArtifacts.parse(answer)
        val a = assertNotNull(parsed.artifact)
        assertEquals(AiArtifacts.Kind.PPTX, a.kind)
        assertEquals("Proszę, oto prezentacja.", parsed.text)
        val f = File(Files.createTempDirectory("ai-art").toFile(), a.name)
        AiArtifacts.write(a, f)
        ZipFile(f).use { z -> assertNotNull(z.getEntry("ppt/presentation.xml")) }
        val code = AiArtifacts.parse("Kod:\n```python\nprint(1)\nprint(2)\n```")
        assertEquals(AiArtifacts.Kind.CODE, code.artifact?.kind)
        assertTrue(code.artifact!!.name.endsWith(".py"))
        assertEquals("Krótko.", AiArtifacts.parse("Krótko.").text)
    }
}
