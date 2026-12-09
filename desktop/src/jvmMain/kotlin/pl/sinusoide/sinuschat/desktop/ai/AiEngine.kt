package pl.sinusoide.sinuschat.desktop.ai

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pl.sinusoide.sinuschat.desktop.system.Platform
import java.io.File
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URI
import java.security.SecureRandom
import java.util.ArrayDeque

class AiEngine(private val pidFile: File) {

    class Turn(val user: Boolean, val text: String)

    sealed class Reply {
        object Done : Reply()
        object Cancelled : Reply()
        object Truncated : Reply()
        object TooLong : Reply()
        class Failed(val reason: String) : Reply()
    }

    @Volatile var model: AiModel? = null
        private set
    @Volatile var gpu: Boolean = false
        private set

    private var process: Process? = null
    private var port = 0
    private var key = ""
    private val log = ArrayDeque<String>()
    @Volatile private var call: HttpURLConnection? = null
    @Volatile private var stopping = false
    @Volatile private var cancelRequested = false

    val running: Boolean get() = process?.isAlive == true

    fun lastLog(): String = synchronized(log) { log.joinToString("\n") }

    @Synchronized
    fun start(model: AiModel, exe: File, useGpu: Boolean, timeoutMs: Long = 240_000L): Boolean {
        stopLocked()
        killStale()
        val file = AiSystem.modelFile(model)
        if (!file.isFile || !exe.isFile) return false
        port = ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress()).use { it.localPort }
        key = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val args = mutableListOf(
            exe.absolutePath,
            "-m", file.absolutePath,
            "--host", "127.0.0.1",
            "--port", port.toString(),
            "--api-key", key,
            "-c", model.context.toString(),
            "-np", "1",
            "--cache-ram", "0",
            "--no-webui"
        )
        if (!useGpu) args += listOf("--device", "none")
        synchronized(log) { log.clear() }
        val p = runCatching {
            ProcessBuilder(args).directory(exe.parentFile).redirectErrorStream(true).start()
        }.getOrNull() ?: return false
        process = p
        stopping = false
        bindToJob(p)
        runCatching { pidFile.writeText(p.pid().toString()) }
        Thread({
            runCatching {
                p.inputStream.bufferedReader().forEachLine { line ->
                    synchronized(log) {
                        log.addLast(line.take(400))
                        while (log.size > 60) log.removeFirst()
                    }
                }
            }
        }, "sinia-engine-log").apply { isDaemon = true }.start()
        val until = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < until) {
            if (!p.isAlive || stopping) break
            if (healthy()) {
                this.model = model
                this.gpu = useGpu
                return true
            }
            Thread.sleep(400)
        }
        stopLocked()
        return false
    }

    fun stop() {
        stopping = true
        cancel()
        synchronized(this) { stopLocked() }
    }

    private fun stopLocked() {
        val p = process ?: return
        process = null
        model = null
        runCatching {
            p.destroy()
            if (!p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly()
        }
        runCatching { pidFile.delete() }
    }

    fun cancel() {
        cancelRequested = true
        runCatching { call?.disconnect() }
    }

    private fun healthy(): Boolean = runCatching {
        val c = (URI("http://127.0.0.1:$port/health").toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 1_000
            readTimeout = 2_000
        }
        try { c.responseCode == 200 } finally { c.disconnect() }
    }.getOrDefault(false)

    fun chat(turns: List<Turn>, thinking: Boolean, onThought: (String) -> Unit, onText: (String) -> Unit): Reply {
        val current = model ?: return Reply.Failed("not loaded")
        if (!running) return Reply.Failed("not running")
        cancelRequested = false
        val body = requestBody(current, trim(turns, current), thinking)
        val c = runCatching {
            (URI("http://127.0.0.1:$port/v1/chat/completions").toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 5_000
                readTimeout = 600_000
                setRequestProperty("Authorization", "Bearer $key")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "text/event-stream")
            }
        }.getOrElse { return Reply.Failed(it.message ?: "connect") }
        call = c
        var finish: String? = null
        try {
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            if (code != 200) {
                val err = runCatching { c.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty()
                return if (code == 400 && err.contains("context", ignoreCase = true)) Reply.TooLong else Reply.Failed("HTTP $code")
            }
            c.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                    val choice = (obj["choices"] as? JsonArray)?.firstOrNull()?.jsonObject ?: continue
                    val delta = choice["delta"] as? JsonObject
                    (delta?.get("reasoning_content") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }?.let(onThought)
                    (delta?.get("content") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }?.let(onText)
                    (choice["finish_reason"] as? JsonPrimitive)?.contentOrNull?.let { finish = it }
                }
            }
        } catch (e: Exception) {
            return when {
                cancelRequested || stopping -> Reply.Cancelled
                !running -> Reply.Failed("engine stopped")
                else -> Reply.Failed(e.message ?: e.javaClass.simpleName)
            }
        } finally {
            call = null
            runCatching { c.disconnect() }
        }
        return if (finish == "length") Reply.Truncated else Reply.Done
    }

    private fun requestBody(model: AiModel, turns: List<Turn>, thinking: Boolean): JsonObject = buildJsonObject {
        put("stream", true)
        put("messages", buildJsonArray {
            if (model.custom) add(buildJsonObject { put("role", "system"); put("content", AiCatalog.SINIA_PROMPT) })
            for (t in turns) add(buildJsonObject { put("role", if (t.user) "user" else "assistant"); put("content", t.text) })
        })
        if (model.custom) {
            put("temperature", AiCatalog.SINIA_TEMPERATURE)
            put("top_k", AiCatalog.SINIA_TOP_K)
            put("top_p", AiCatalog.SINIA_TOP_P)
            put("max_tokens", AiCatalog.SINIA_MAX_TOKENS)
            put("chat_template_kwargs", buildJsonObject { put("enable_thinking", thinking) })
        }
    }

    private fun trim(turns: List<Turn>, model: AiModel): List<Turn> {
        val budget = (model.context - RESERVED_TOKENS) * CHARS_PER_TOKEN
        var used = 0
        val kept = ArrayList<Turn>()
        for (t in turns.asReversed()) {
            used += t.text.length
            if (used > budget && kept.isNotEmpty()) break
            kept += t
        }
        kept.reverse()
        while (kept.size > 1 && !kept.first().user) kept.removeAt(0)
        return kept
    }

    private fun killStale() {
        val pid = runCatching { pidFile.readText().trim().toLong() }.getOrNull() ?: return
        runCatching {
            ProcessHandle.of(pid).ifPresent { h ->
                val cmd = h.info().command().orElse("")
                if (cmd.contains("llama-server", ignoreCase = true)) {
                    h.destroyForcibly()
                }
            }
        }
        runCatching { pidFile.delete() }
    }

    private fun bindToJob(p: Process) {
        if (!Platform.isWindows) return
        runCatching {
            val job = jobHandle ?: return
            val h = Kernel32.INSTANCE.OpenProcess(WinNT.PROCESS_SET_QUOTA or WinNT.PROCESS_TERMINATE, false, p.pid().toInt()) ?: return
            try { JobApi.INSTANCE.AssignProcessToJobObject(job, h) } finally { Kernel32.INSTANCE.CloseHandle(h) }
        }
    }

    private interface JobApi : StdCallLibrary {
        fun CreateJobObjectW(attributes: Pointer?, name: WString?): WinNT.HANDLE?
        fun SetInformationJobObject(job: WinNT.HANDLE, infoClass: Int, info: Pointer, length: Int): Boolean
        fun AssignProcessToJobObject(job: WinNT.HANDLE, process: WinNT.HANDLE): Boolean

        companion object {
            val INSTANCE: JobApi by lazy { Native.load("kernel32", JobApi::class.java, W32APIOptions.DEFAULT_OPTIONS) }
        }
    }

    companion object {
        private const val RESERVED_TOKENS = 2_000
        private const val CHARS_PER_TOKEN = 3
        private const val JOB_EXTENDED_LIMITS = 9
        private const val KILL_ON_JOB_CLOSE = 0x2000
        private const val EXTENDED_LIMITS_SIZE = 144
        private const val LIMIT_FLAGS_OFFSET = 16L

        private val json = Json { ignoreUnknownKeys = true }

        private val jobHandle: WinNT.HANDLE? by lazy {
            if (!Platform.isWindows || Platform.arm) null else runCatching {
                val job = JobApi.INSTANCE.CreateJobObjectW(null, null) ?: return@runCatching null
                val info = Memory(EXTENDED_LIMITS_SIZE.toLong()).apply { clear() }
                info.setInt(LIMIT_FLAGS_OFFSET, KILL_ON_JOB_CLOSE)
                if (JobApi.INSTANCE.SetInformationJobObject(job, JOB_EXTENDED_LIMITS, info, EXTENDED_LIMITS_SIZE)) job else null
            }.getOrNull()
        }
    }
}
