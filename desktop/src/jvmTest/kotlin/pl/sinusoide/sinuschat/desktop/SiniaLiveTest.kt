package pl.sinusoide.sinuschat.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.ai.AiArtifacts
import pl.sinusoide.sinuschat.desktop.ai.AiCatalog
import pl.sinusoide.sinuschat.desktop.ai.AiDownloader
import pl.sinusoide.sinuschat.desktop.ai.AiLoad
import pl.sinusoide.sinuschat.desktop.ai.AiStore
import pl.sinusoide.sinuschat.desktop.ai.AiSystem
import pl.sinusoide.sinuschat.desktop.i18n.AppLanguage
import pl.sinusoide.sinuschat.desktop.i18n.LocalChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalSettingsStrings
import pl.sinusoide.sinuschat.desktop.i18n.LocalStrings
import pl.sinusoide.sinuschat.desktop.ui.SinusTheme
import pl.sinusoide.sinuschat.desktop.ui.ai.SiniaPane
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.test.Test

class SiniaLiveTest {

    private fun waitFor(ms: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (check()) return true
            Thread.sleep(200)
        }
        return check()
    }

    private fun shot(store: AiStore, file: File, lang: AppLanguage = AppLanguage.PL) {
        val scene = ImageComposeScene(1180 - 341, 760, Density(1f)) {
            SinusTheme {
                CompositionLocalProvider(
                    LocalStrings provides lang.strings,
                    LocalChatStrings provides lang.chat,
                    LocalSettingsStrings provides lang.settings
                ) { SiniaPane(store, lang.locale) {} }
            }
        }
        try {
            var t = 0L
            repeat(60) { scene.render(t); t += 16_000_000L }
            scene.render(t).encodeToData(EncodedImageFormat.PNG)?.let { file.writeBytes(it.bytes) }
        } finally {
            scene.close()
        }
    }

    @Test
    fun live() {
        val source = System.getenv("SINUSCHAT_SINIA_LIVE")?.let(::File) ?: return
        val steps = System.getenv("SINUSCHAT_SINIA_STEPS").orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        val out = File(System.getenv("SINUSCHAT_SINIA_OUT") ?: "build/sinia").apply { mkdirs() }
        val log = StringBuilder()
        fun note(s: String) { log.append(System.currentTimeMillis() / 1000 % 100000).append(' ').append(s).append('\n'); File(out, "log.txt").writeText(log.toString()) }

        System.setProperty("sinuschat.dir", Files.createTempDirectory("sinuschat-sinia").toString())
        val dir = AiSystem.dir()
        val build = AiCatalog.engine()!!
        note("unzip=" + AiDownloader.unzip(File(source, build.file.name), AiSystem.engineDir(build)))
        for (m in AiCatalog.MODELS) {
            val f = File(source, m.file.name)
            if (f.isFile) Files.createLink(File(dir, m.file.name).toPath(), f.toPath())
        }
        val store = AiStore(read = { null }, write = {})
        note("ram=${store.ramGb} files=${store.files.value.mapValues { it.value::class.simpleName }} engine=${store.engineFile.value::class.simpleName}")
        shot(store, File(out, "models.png"))

        fun ask(text: String, limitMs: Long = 600_000): String {
            val started = System.currentTimeMillis()
            check(store.send(text)) { "send refused" }
            waitFor(limitMs) { !store.generating.value }
            val reply = store.chat.value.messages.last()
            val load = store.load.value
            note("Q: $text")
            note("A(${(System.currentTimeMillis() - started) / 1000}s gpu=${(load as? AiLoad.Ready)?.gpu}): ${reply.text.take(400).replace('\n', ' ')}")
            if (reply.thought.isNotBlank()) note("THOUGHT ${reply.thought.length} chars: ${reply.thought.take(160).replace('\n', ' ')}")
            if (reply.fileName.isNotEmpty()) note("FILE ${reply.fileName} ${reply.fileKind} ${reply.fileSource.length} chars")
            if (reply.failed) note("FAILED")
            return reply.text
        }

        try {
            if ("sinia" in steps) {
                store.select(AiCatalog.model("sinia")!!)
                store.setThinking(false)
                ask("Cześć! Kim jesteś?")
                ask("Ile to 17*23?")
                store.setThinking(true)
                ask("Dlaczego niebo jest niebieskie? Krótko.")
                store.setThinking(false)
                ask("What is the capital of Australia?")
                ask("Zrób prezentację o Krakowie, 3 slajdy.")
                store.chat.value.messages.last().artifact?.let { a ->
                    val f = File(out, a.name)
                    AiArtifacts.write(a, f)
                    note("pptx entries=" + runCatching { ZipFile(f).use { z -> z.size() } }.getOrDefault(-1))
                }
                shot(store, File(out, "chat-sinia.png"))
                store.newChat()
            }
            if ("bielik" in steps) {
                store.select(AiCatalog.model("bielik")!!)
                ask("Kim jesteś?")
                ask("Napisz krótki wierszyk o jesieni.")
                shot(store, File(out, "chat-bielik.png"))
                store.newChat()
            }
            if ("bielik11" in steps) {
                store.select(AiCatalog.model("bielik_11b")!!)
                ask("Kim jesteś? Odpowiedz jednym zdaniem.")
                store.newChat()
            }
            if ("stop" in steps) {
                store.select(AiCatalog.model("sinia")!!)
                store.send("Opisz szczegółowo historię Polski od 966 roku, bardzo długo.")
                waitFor(120_000) { store.chat.value.messages.last().text.length > 80 }
                store.stop()
                waitFor(20_000) { !store.generating.value }
                val m = store.chat.value.messages.last()
                note("stopped generating=${store.generating.value} len=${m.text.length} failed=${m.failed}")
            }
            note("history=${store.history.value.size}")
            shot(store, File(out, "en-models.png"), AppLanguage.EN)
        } catch (e: Throwable) {
            note("error ${e::class.simpleName}: ${e.message}")
        } finally {
            store.shutdown()
            note("engine stopped; llama alive=" + ProcessHandle.allProcesses().anyMatch { it.info().command().orElse("").contains("llama-server") })
        }
    }
}
