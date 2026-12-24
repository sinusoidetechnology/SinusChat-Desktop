package pl.sinusoide.sinuschat.desktop.ai

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.sinusoide.sinuschat.desktop.SecureStore
import pl.sinusoide.sinuschat.desktop.security.KeyGuard
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedDeque

@Serializable
data class AiMessage(
    val id: String,
    val user: Boolean,
    val text: String,
    val thought: String = "",
    val at: Long,
    val model: String = "",
    val fileName: String = "",
    val fileKind: String = "",
    val fileSource: String = "",
    val failed: Boolean = false,
    val cut: Boolean = false
) {
    val artifact: AiArtifacts.Artifact?
        get() = if (fileName.isEmpty()) null else runCatching {
            AiArtifacts.Artifact(fileName, AiArtifacts.Kind.valueOf(fileKind), fileSource)
        }.getOrNull()
}

@Serializable
data class AiChat(val id: String, val title: String = "", val updatedAt: Long = 0L, val messages: List<AiMessage> = emptyList())

@Serializable
data class AiPrefs(
    val modelId: String? = null,
    val thinking: Boolean = false,
    val useGpu: Boolean = true,
    val incognito: Boolean = false
)

@Serializable
private data class AiSaved(val prefs: AiPrefs = AiPrefs(), val chats: List<AiChat> = emptyList())

sealed class AiFileState {
    object Missing : AiFileState()
    object Queued : AiFileState()
    class Downloading(val done: Long, val total: Long) : AiFileState()
    object Verifying : AiFileState()
    object Ready : AiFileState()
}

sealed class AiLoad {
    object Idle : AiLoad()
    class Loading(val model: AiModel) : AiLoad()
    class Ready(val model: AiModel, val gpu: Boolean) : AiLoad()
    class Failed(val model: AiModel) : AiLoad()
}

enum class AiNotice { NO_SPACE, BAD_FILE, DOWNLOAD_FAILED, LOAD_FAILED, GPU_FALLBACK, CUT, TOO_LONG, REPLY_FAILED, UNSUPPORTED, SAVED, SAVE_FAILED }

class AiStore(
    private val read: () -> ByteArray? = ::readSealed,
    private val write: (ByteArray) -> Unit = { data -> KeyGuard.shared.seal(KeyGuard.AI, data)?.let { SecureStore.write(FILE, it) } },
    private val trust: AiTrust = AiTrust(),
    whenOpen: (() -> Unit) -> Unit = KeyGuard.shared::whenOpen
) {
    @Volatile private var loaded = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val engine = AiEngine(File(AiSystem.dir(), "engine.pid"))
    private val downloader = AiDownloader()
    private val queue = ConcurrentLinkedDeque<String>()
    private var worker: Job? = null
    private var idleJob: Job? = null
    private var replyJob: Job? = null

    val ramGb: Int = AiSystem.totalRamGb()
    val supported: Boolean = AiCatalog.engine() != null

    private val _files = MutableStateFlow(AiCatalog.MODELS.associate { it.id to stateOnDisk(it) })
    val files: StateFlow<Map<String, AiFileState>> = _files.asStateFlow()

    private val _engineFile = MutableStateFlow(engineOnDisk())
    val engineFile: StateFlow<AiFileState> = _engineFile.asStateFlow()

    private val _load = MutableStateFlow<AiLoad>(AiLoad.Idle)
    val load: StateFlow<AiLoad> = _load.asStateFlow()

    private val _prefs = MutableStateFlow(AiPrefs())
    val prefs: StateFlow<AiPrefs> = _prefs.asStateFlow()

    private val _history = MutableStateFlow<List<AiChat>>(emptyList())
    val history: StateFlow<List<AiChat>> = _history.asStateFlow()

    private val _chat = MutableStateFlow(AiChat(newId()))
    val chat: StateFlow<AiChat> = _chat.asStateFlow()

    private val _generating = MutableStateFlow(false)
    val generating: StateFlow<Boolean> = _generating.asStateFlow()

    private val _notices = MutableSharedFlow<AiNotice>(extraBufferCapacity = 8)
    val notices: SharedFlow<AiNotice> = _notices.asSharedFlow()

    init {
        whenOpen(::loadSaved)
    }

    @Synchronized
    private fun loadSaved() {
        if (loaded) return
        val raw = read()
        val saved = runCatching { raw?.let { json.decodeFromString(AiSaved.serializer(), String(it, Charsets.UTF_8)) } }.getOrNull() ?: AiSaved()
        _prefs.value = saved.prefs
        _history.value = saved.chats.sortedByDescending { it.updatedAt }
        loaded = true
        if (raw != null) persist()
    }

    val selected: AiModel? get() = AiCatalog.model(_prefs.value.modelId)?.takeIf { _files.value[it.id] is AiFileState.Ready }

    private fun stateOnDisk(model: AiModel): AiFileState {
        val f = AiSystem.modelFile(model)
        return if (f.isFile && f.length() == model.file.size) AiFileState.Ready else AiFileState.Missing
    }

    private fun engineExe(): File? {
        val build = AiCatalog.engine() ?: return null
        return File(AiSystem.engineDir(build), build.server)
    }

    private fun engineOnDisk(): AiFileState = if (engineExe()?.isFile == true) AiFileState.Ready else AiFileState.Missing

    fun download(model: AiModel) {
        if (!supported) { _notices.tryEmit(AiNotice.UNSUPPORTED); return }
        if (_files.value[model.id] !is AiFileState.Missing) return
        queue.add(model.id)
        setFile(model.id, AiFileState.Queued)
        if (worker?.isActive != true) worker = scope.launch { drain() }
    }

    fun cancelDownload(model: AiModel) {
        if (queue.remove(model.id)) setFile(model.id, AiFileState.Missing)
        if (current == model.id) downloader.cancel()
    }

    @Volatile private var current: String? = null

    private suspend fun drain() {
        while (true) {
            val id = queue.poll() ?: break
            val model = AiCatalog.model(id) ?: continue
            if (!ensureEngine()) {
                setFile(id, AiFileState.Missing)
                queue.forEach { setFile(it, AiFileState.Missing) }
                queue.clear()
                break
            }
            current = id
            val outcome = downloader.fetch(
                model.file, AiSystem.modelFile(model),
                onProgress = { done, total -> setFile(id, AiFileState.Downloading(done, total)) },
                onVerify = { setFile(id, AiFileState.Verifying) }
            )
            current = null
            if (outcome is AiDownloader.Outcome.Done) trust.remember(AiSystem.modelFile(model), model.file.sha256)
            setFile(id, if (outcome is AiDownloader.Outcome.Done) AiFileState.Ready else AiFileState.Missing)
            report(outcome)
            if (outcome is AiDownloader.Outcome.Done && _prefs.value.modelId == null) select(model)
        }
    }

    private fun ensureEngine(): Boolean {
        if (_engineFile.value is AiFileState.Ready) return true
        val build = AiCatalog.engine() ?: return false
        val zip = File(AiSystem.dir(), build.file.name)
        val outcome = downloader.fetch(
            build.file, zip,
            onProgress = { done, total -> _engineFile.value = AiFileState.Downloading(done, total) },
            onVerify = { _engineFile.value = AiFileState.Verifying }
        )
        if (outcome !is AiDownloader.Outcome.Done) {
            _engineFile.value = AiFileState.Missing
            report(outcome)
            return false
        }
        val ok = AiDownloader.unzip(zip, AiSystem.engineDir(build)) && engineExe()?.isFile == true
        if (ok) trust.rememberFolder(AiSystem.engineDir(build))
        zip.delete()
        AiSystem.dir().listFiles { f -> f.isDirectory && f.name.startsWith("engine-") && f.name != AiSystem.engineDir(build).name }
            ?.forEach { it.deleteRecursively() }
        _engineFile.value = if (ok) AiFileState.Ready else AiFileState.Missing
        if (!ok) _notices.tryEmit(AiNotice.DOWNLOAD_FAILED)
        return ok
    }

    private fun report(outcome: AiDownloader.Outcome) {
        when (outcome) {
            is AiDownloader.Outcome.NoSpace -> _notices.tryEmit(AiNotice.NO_SPACE)
            is AiDownloader.Outcome.BadFile -> _notices.tryEmit(AiNotice.BAD_FILE)
            is AiDownloader.Outcome.Failed -> _notices.tryEmit(AiNotice.DOWNLOAD_FAILED)
            else -> {}
        }
    }

    private fun setFile(id: String, state: AiFileState) = _files.update { it + (id to state) }

    fun delete(model: AiModel) {
        if (engine.model?.id == model.id) unload()
        AiSystem.modelFile(model).delete()
        File(AiSystem.dir(), model.file.name + ".part").delete()
        setFile(model.id, AiFileState.Missing)
        if (_prefs.value.modelId == model.id) {
            val next = AiCatalog.MODELS.firstOrNull { _files.value[it.id] is AiFileState.Ready }
            updatePrefs { it.copy(modelId = next?.id) }
        }
    }

    fun select(model: AiModel) {
        if (_files.value[model.id] !is AiFileState.Ready) return
        updatePrefs { it.copy(modelId = model.id) }
        val l = _load.value
        if (l is AiLoad.Ready && l.model.id != model.id) unload()
        if (l is AiLoad.Failed) _load.value = AiLoad.Idle
    }

    fun preload() {
        val model = selected ?: return
        if (_load.value is AiLoad.Idle) scope.launch { ensureLoaded(model) }
        touch()
    }

    private fun ensureLoaded(model: AiModel): Boolean = synchronized(this) {
        val l = _load.value
        if (l is AiLoad.Ready && l.model.id == model.id && engine.running) return true
        _load.value = AiLoad.Loading(model)
        val exe = trustedEngine() ?: run {
            _load.value = AiLoad.Failed(model)
            return false
        }
        if (!trust.check(AiSystem.modelFile(model), model.file.sha256)) {
            setFile(model.id, AiFileState.Missing)
            _load.value = AiLoad.Failed(model)
            _notices.tryEmit(AiNotice.BAD_FILE)
            return false
        }
        val gpu = _prefs.value.useGpu
        var ok = engine.start(model, exe, gpu)
        var usedGpu = gpu
        if (!ok && gpu) {
            ok = engine.start(model, exe, false)
            usedGpu = false
            if (ok) _notices.tryEmit(AiNotice.GPU_FALLBACK)
        }
        _load.value = if (ok) AiLoad.Ready(model, usedGpu) else AiLoad.Failed(model)
        if (!ok) _notices.tryEmit(AiNotice.LOAD_FAILED)
        return ok
    }

    private fun trustedEngine(): File? {
        val build = AiCatalog.engine() ?: return null
        val dir = AiSystem.engineDir(build)
        val exe = File(dir, build.server)
        if (exe.isFile && trust.checkFolder(dir)) return exe
        engine.stop()
        dir.deleteRecursively()
        _engineFile.value = AiFileState.Missing
        return if (ensureEngine()) exe.takeIf { it.isFile } else null
    }

    fun unload() {
        engine.stop()
        _load.value = AiLoad.Idle
    }

    fun setGpu(on: Boolean) {
        if (_prefs.value.useGpu == on) return
        updatePrefs { it.copy(useGpu = on) }
        if (_load.value !is AiLoad.Idle && !_generating.value) unload()
    }

    fun setThinking(on: Boolean) = updatePrefs { it.copy(thinking = on) }

    fun setIncognito(on: Boolean) {
        updatePrefs { it.copy(incognito = on) }
        if (on) newChat()
    }

    fun send(text: String): Boolean {
        val body = text.trim()
        if (body.isEmpty() || _generating.value) return false
        val model = selected ?: return false
        val now = System.currentTimeMillis()
        val user = AiMessage(newId(), true, body, at = now)
        val reply = AiMessage(newId(), false, "", at = now, model = model.title)
        _chat.update { c ->
            c.copy(
                title = c.title.ifEmpty { body.lineSequence().first().take(60) },
                updatedAt = now,
                messages = c.messages + user + reply
            )
        }
        _generating.value = true
        replyJob = scope.launch { generate(model, reply.id) }
        return true
    }

    private fun generate(model: AiModel, replyId: String) {
        try {
            if (!ensureLoaded(model)) {
                patch(replyId) { it.copy(failed = true) }
                return
            }
            touch()
            val thinking = _prefs.value.thinking && model.custom
            val text = StringBuilder()
            val thought = StringBuilder()
            var last = 0L
            fun flush(force: Boolean) {
                val now = System.nanoTime()
                if (!force && now - last < 60_000_000L) return
                last = now
                val t = text.toString()
                val th = thought.toString()
                patch(replyId) { it.copy(text = t, thought = th) }
            }
            val history = _chat.value.messages
                .filter { it.id != replyId && !it.failed && (it.user || it.text.isNotBlank() || it.fileSource.isNotEmpty()) }
                .map { AiEngine.Turn(it.user, if (it.user) it.text else rebuild(it)) }
            var result = engine.chat(history, thinking, { thought.append(it); flush(false) }, { text.append(it); flush(false) })
            if (result is AiEngine.Reply.TooLong && history.size > 2) {
                result = engine.chat(history.takeLast(2), thinking, { thought.append(it); flush(false) }, { text.append(it); flush(false) })
            }
            flush(true)
            val raw = text.toString()
            val parsed = if (model.custom) AiArtifacts.parse(raw) else AiArtifacts.Parsed(raw, null)
            val a = parsed.artifact
            patch(replyId) {
                it.copy(
                    text = parsed.text,
                    fileName = a?.name.orEmpty(),
                    fileKind = a?.kind?.name.orEmpty(),
                    fileSource = a?.source.orEmpty(),
                    failed = result is AiEngine.Reply.Failed || result is AiEngine.Reply.TooLong ||
                        (raw.isBlank() && a == null && result !is AiEngine.Reply.Cancelled),
                    cut = result is AiEngine.Reply.Truncated
                )
            }
            when (result) {
                is AiEngine.Reply.Truncated -> _notices.tryEmit(AiNotice.CUT)
                is AiEngine.Reply.TooLong -> _notices.tryEmit(AiNotice.TOO_LONG)
                is AiEngine.Reply.Failed -> {
                    if (!engine.running) _load.value = AiLoad.Idle
                    _notices.tryEmit(AiNotice.REPLY_FAILED)
                }
                else -> {}
            }
        } finally {
            _generating.value = false
            persistChat()
            touch()
        }
    }

    private fun rebuild(m: AiMessage): String {
        val a = m.artifact ?: return m.text
        val tag = when (a.kind) {
            AiArtifacts.Kind.PPTX -> "pptx"
            AiArtifacts.Kind.DOCX -> "docx"
            AiArtifacts.Kind.XLSX -> "xlsx"
            AiArtifacts.Kind.HTML -> "html"
            AiArtifacts.Kind.CODE -> a.name.substringAfterLast('.', "")
        }
        return (m.text + "\n\n```" + tag + "\n" + a.source + "\n```").trim()
    }

    private fun patch(id: String, change: (AiMessage) -> AiMessage) {
        _chat.update { c -> c.copy(messages = c.messages.map { if (it.id == id) change(it) else it }) }
    }

    fun stop() {
        engine.cancel()
    }

    fun retry() {
        if (_generating.value) return
        val msgs = _chat.value.messages
        val lastUser = msgs.lastOrNull { it.user } ?: return
        _chat.update { c -> c.copy(messages = c.messages.takeWhile { it.id != lastUser.id }) }
        send(lastUser.text)
    }

    fun newChat() {
        if (_generating.value) return
        _chat.value = AiChat(newId())
    }

    fun openChat(id: String) {
        if (_generating.value) return
        _history.value.firstOrNull { it.id == id }?.let { _chat.value = it }
    }

    fun deleteChat(id: String) {
        _history.update { list -> list.filterNot { it.id == id } }
        if (_chat.value.id == id) _chat.value = AiChat(newId())
        persist()
    }

    fun clearHistory() {
        _history.value = emptyList()
        if (!_generating.value) _chat.value = AiChat(newId())
        persist()
    }

    fun saveArtifact(artifact: AiArtifacts.Artifact, target: File) {
        scope.launch {
            val ok = runCatching { AiArtifacts.write(artifact, target) }.isSuccess
            _notices.tryEmit(if (ok) AiNotice.SAVED else AiNotice.SAVE_FAILED)
        }
    }

    private fun persistChat() {
        val c = _chat.value
        if (_prefs.value.incognito || c.messages.none { it.user }) return
        _history.update { list -> (listOf(c) + list.filterNot { it.id == c.id }).take(MAX_CHATS) }
        persist()
    }

    private fun updatePrefs(change: (AiPrefs) -> AiPrefs) {
        _prefs.update(change)
        persist()
    }

    @Synchronized
    private fun persist() {
        if (!loaded) return
        runCatching {
            val data = AiSaved(_prefs.value, _history.value)
            write(json.encodeToString(AiSaved.serializer(), data).toByteArray(Charsets.UTF_8))
        }
    }

    private fun touch() {
        idleJob?.cancel()
        idleJob = scope.launch {
            delay(IDLE_UNLOAD_MS)
            if (!_generating.value && _load.value !is AiLoad.Idle) unload()
        }
    }

    fun wipe() {
        stop()
        loaded = true
        _history.value = emptyList()
        _chat.value = AiChat(newId())
        _prefs.update { AiPrefs(modelId = it.modelId, useGpu = it.useGpu) }
        persist()
    }

    fun shutdown() {
        downloader.cancel()
        engine.stop()
        scope.cancel()
    }

    private fun newId() = UUID.randomUUID().toString()

    companion object {
        private fun readSealed(): ByteArray? {
            val raw = SecureStore.read(FILE) ?: return null
            return if (KeyGuard.isSealed(raw)) KeyGuard.shared.unseal(KeyGuard.AI, raw) else raw
        }

        const val FILE = "sinia.bin"
        private const val MAX_CHATS = 60
        private const val IDLE_UNLOAD_MS = 15 * 60_000L
    }
}
