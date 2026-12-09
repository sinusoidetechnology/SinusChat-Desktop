package pl.sinusoide.sinuschat.desktop.call

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import pl.sinusoide.sinuschat.desktop.PhoneLink
import pl.sinusoide.sinuschat.link.LinkFrame
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

class GroupCallManager(private val link: PhoneLink) {

    enum class Phase { JOINING, ACTIVE, ENDED }

    data class Tile(val hash: String, val name: String, val connected: Boolean, val videoOn: Boolean, val screenOn: Boolean)

    data class GroupCallUi(
        val id: String,
        val conv: String,
        val title: String,
        val video: Boolean,
        val phase: Phase,
        val me: String = "",
        val tiles: List<Tile> = emptyList(),
        val waiting: Boolean = true,
        val micOn: Boolean = true,
        val cameraOn: Boolean = false,
        val sharing: Boolean = false,
        val connectedAt: Long = 0L,
        val endReason: String? = null
    )

    data class Ring(val conv: String, val title: String, val starter: String, val video: Boolean, val until: Long)

    companion object {
        const val ERROR_OFFLINE = CallManager.ERROR_OFFLINE
        const val ERROR_NO_CAMERA = CallManager.ERROR_NO_CAMERA
        const val ERROR_SHARE = CallManager.ERROR_SHARE
        private const val SETUP_MS = 30_000L
        private const val ENDED_MS = 2_500L
        private const val STALL_MS = 3_000L
        private const val ALONE_MS = 15 * 60_000L
    }

    private val _state = MutableStateFlow<GroupCallUi?>(null)
    val state: StateFlow<GroupCallUi?> = _state

    private val _frames = MutableStateFlow<Map<String, CallManager.RemoteFrame>>(emptyMap())
    val frames: StateFlow<Map<String, CallManager.RemoteFrame>> = _frames

    private val _local = MutableStateFlow<ImageBitmap?>(null)
    val local: StateFlow<ImageBitmap?> = _local

    private val _ring = MutableStateFlow<Ring?>(null)
    val ring: StateFlow<Ring?> = _ring

    private val _running = MutableStateFlow<Map<String, LinkFrame.GroupCallState>>(emptyMap())
    val running: StateFlow<Map<String, LinkFrame.GroupCallState>> = _running

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice

    private val exec = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "group-call").apply { isDaemon = true } }
    private val tone = RingTone()
    private var engine: GroupCallEngine? = null
    private var timeout: ScheduledFuture<*>? = null
    private var ringTimeout: ScheduledFuture<*>? = null
    private val names = HashMap<String, String>()
    private val lastFrame = HashMap<String, Long>()
    @Volatile private var aloneSince = 0L

    init {
        exec.scheduleWithFixedDelay({ watch() }, 1, 1, TimeUnit.SECONDS)
    }

    private fun active(): GroupCallUi? = _state.value?.takeIf { it.phase != Phase.ENDED }

    val busy: Boolean get() = active() != null

    fun query(conv: String) {
        link.send(LinkFrame.GroupCallQuery(conv))
    }

    fun nameOf(hash: String): String = synchronized(names) { names[hash].orEmpty() }

    fun join(conv: String, title: String, video: Boolean) = exec.execute {
        if (active() != null) return@execute
        stopRing(conv)
        val running = _running.value[conv]
        val id = UUID.randomUUID().toString()
        reset()
        _state.value = GroupCallUi(id, conv, title, running?.video ?: video, Phase.JOINING, cameraOn = running?.video ?: video)
        if (!link.send(LinkFrame.GroupCallJoin(id, conv, running?.video ?: video, start = running == null))) {
            finish(id, ERROR_OFFLINE)
            return@execute
        }
        armTimeout(id)
    }

    fun decline() = exec.execute {
        val r = _ring.value ?: return@execute
        stopRing(r.conv)
        link.send(LinkFrame.GroupCallDecline(r.conv))
    }

    fun leave() = exec.execute {
        val s = active() ?: return@execute
        link.send(LinkFrame.GroupCallLeave(s.id, s.conv, LinkFrame.CALL_HANGUP))
        finish(s.id, LinkFrame.CALL_HANGUP)
    }

    fun toggleMic() = exec.execute {
        val s = active() ?: return@execute
        val on = !s.micOn
        engine?.setMic(on)
        _state.value = s.copy(micOn = on)
    }

    fun toggleCamera() = exec.execute {
        val s = active() ?: return@execute
        val e = engine ?: return@execute
        val on = !(s.cameraOn && !s.sharing)
        if (e.setCamera(on) == GroupCallEngine.Attach.FAILED) {
            _notice.value = ERROR_NO_CAMERA
            return@execute
        }
        if (!on) _local.value = null
        _state.value = s.copy(cameraOn = e.cameraOn, sharing = e.sharing)
    }

    fun shareTargets(): List<ShareTarget> = CallEngine.shareTargets()

    fun startShare(target: ShareTarget) = exec.execute {
        val s = active() ?: return@execute
        val e = engine ?: return@execute
        if (e.startShare(target) == GroupCallEngine.Attach.FAILED) {
            _notice.value = ERROR_SHARE
            return@execute
        }
        _local.value = null
        _state.value = s.copy(sharing = true, cameraOn = false)
    }

    fun stopShare() = exec.execute {
        val s = active() ?: return@execute
        val e = engine ?: return@execute
        e.stopShare()
        _state.value = s.copy(sharing = false, cameraOn = e.cameraOn)
    }

    fun clearNotice() {
        _notice.value = null
    }

    fun onLinkUp() = exec.execute {
        val s = active() ?: return@execute
        link.send(LinkFrame.GroupCallJoin(s.id, s.conv, s.video, start = false))
        link.send(LinkFrame.GroupCallQuery(s.conv))
    }

    fun onLinkDown() = exec.execute {
        val s = active() ?: return@execute
        if (s.phase == Phase.JOINING) finish(s.id, ERROR_OFFLINE)
        _ring.value?.let { stopRing(it.conv) }
    }

    fun onFrame(frame: LinkFrame): Boolean {
        when (frame) {
            is LinkFrame.GroupCallState -> exec.execute { onCallState(frame) }
            is LinkFrame.GroupCallSetup -> exec.execute { onSetup(frame) }
            is LinkFrame.GroupCallSignal -> exec.execute { onSignal(frame) }
            is LinkFrame.GroupCallLeave -> exec.execute { onLeave(frame) }
            else -> return false
        }
        return true
    }

    private fun onCallState(f: LinkFrame.GroupCallState) {
        synchronized(names) { names.putAll(f.names) }
        _running.update { if (f.active) it + (f.conv to f) else it - f.conv }
        val s = active()
        if (s != null && s.conv == f.conv) {
            val e = engine
            if (e != null && f.active) e.onState(f.members)
            refresh()
        }
        val r = _ring.value
        when {
            !f.active || f.ringMs < 0L -> if (r?.conv == f.conv) stopRing(f.conv)
            f.ringMs > 0L && active() == null -> startRing(f)
        }
    }

    private fun startRing(f: LinkFrame.GroupCallState) {
        val starter = f.names[f.startedBy].orEmpty()
        _ring.value = Ring(f.conv, f.title, starter, f.video, System.currentTimeMillis() + f.ringMs)
        link.notifyPrefs.value.let { p -> tone.start(RingTone.Kind.INCOMING, p.ring, p.ringVolume) }
        ringTimeout?.cancel(false)
        ringTimeout = exec.schedule({ stopRing(f.conv) }, f.ringMs, TimeUnit.MILLISECONDS)
    }

    private fun stopRing(conv: String) {
        if (_ring.value?.conv != conv) return
        _ring.value = null
        ringTimeout?.cancel(false)
        if (active() == null) tone.stop()
    }

    private fun onSetup(f: LinkFrame.GroupCallSetup) {
        val s = active()?.takeIf { it.id == f.call } ?: return
        if (engine != null) return
        val e = GroupCallEngine(
            me = f.me,
            ice = f.ice,
            relayOnly = f.relayOnly,
            exec = exec,
            signal = { peer, body -> sendSignal(s.id, peer, body) },
            onChange = { refresh() },
            onRemoteFrame = { peer, img, rotation -> onRemote(s.id, peer, img, rotation) },
            onLocalFrame = { img -> if (_state.value?.id == s.id && _state.value?.cameraOn == true) _local.value = img }
        )
        engine = e
        try {
            e.open(s.video)
        } catch (ex: Exception) {
            System.err.println("WebRTC grupa: ${ex.message}")
            link.send(LinkFrame.GroupCallLeave(s.id, s.conv, LinkFrame.CALL_FAILED))
            finish(s.id, LinkFrame.CALL_FAILED)
            return
        }
        timeout?.cancel(false)
        aloneSince = System.currentTimeMillis()
        _state.value = s.copy(
            phase = Phase.ACTIVE,
            me = f.me,
            title = f.title.ifBlank { s.title },
            cameraOn = e.cameraOn,
            video = s.video
        )
        _running.value[s.conv]?.let { if (it.active) e.onState(it.members) }
        refresh()
    }

    private fun onSignal(f: LinkFrame.GroupCallSignal) {
        val s = active()?.takeIf { it.id == f.call } ?: return
        val e = engine ?: return
        val body = runCatching { Json.parseToJsonElement(f.body).jsonObject }.getOrNull() ?: return
        e.onSignal(f.peer, body)
        if (s.phase != Phase.ACTIVE) refresh()
    }

    private fun onLeave(f: LinkFrame.GroupCallLeave) {
        val s = active()?.takeIf { it.id == f.call } ?: return
        finish(s.id, f.reason.ifEmpty { LinkFrame.CALL_FAILED })
    }

    private fun sendSignal(id: String, peer: String, body: JsonObject) {
        if (_state.value?.id != id) return
        link.send(LinkFrame.GroupCallSignal(id, peer, body.toString()))
    }

    private fun onRemote(id: String, peer: String, img: ImageBitmap, rotation: Int) {
        val s = _state.value ?: return
        if (s.id != id || s.phase == Phase.ENDED) return
        val tile = s.tiles.firstOrNull { it.hash == peer }
        if (tile != null && !tile.videoOn && !tile.screenOn) return
        synchronized(lastFrame) { lastFrame[peer] = System.currentTimeMillis() }
        _frames.update { it + (peer to CallManager.RemoteFrame(img, rotation)) }
    }

    private fun refresh() {
        val s = active() ?: return
        val e = engine ?: return
        val peers = e.peers()
        val running = _running.value[s.conv]
        val others = (running?.members.orEmpty() + peers.map { it.hash }).distinct().filter { it != s.me }
        val tiles = others.map { h ->
            val p = peers.firstOrNull { it.hash == h }
            Tile(h, nameOf(h), p?.connected == true, p?.videoOn == true, p?.screenOn == true)
        }
        val gone = _frames.value.keys.filter { k -> tiles.none { it.hash == k && (it.videoOn || it.screenOn) } }
        if (gone.isNotEmpty()) _frames.update { it - gone.toSet() }
        val anyConnected = tiles.any { it.connected }
        _state.value = s.copy(
            tiles = tiles,
            waiting = !anyConnected,
            connectedAt = if (s.connectedAt == 0L && anyConnected) System.currentTimeMillis() else s.connectedAt,
            micOn = e.micOn,
            cameraOn = e.cameraOn,
            sharing = e.sharing
        )
        if (tiles.isNotEmpty()) aloneSince = 0L else if (aloneSince == 0L) aloneSince = System.currentTimeMillis()
    }

    private fun watch() {
        val s = active() ?: return
        if (s.phase != Phase.ACTIVE) return
        val now = System.currentTimeMillis()
        val stale = synchronized(lastFrame) { lastFrame.filter { now - it.value > STALL_MS }.keys.toList() }
        if (stale.isNotEmpty()) {
            synchronized(lastFrame) { stale.forEach { lastFrame.remove(it) } }
            _frames.update { it - stale.toSet() }
        }
        if (aloneSince > 0L && now - aloneSince > ALONE_MS) {
            link.send(LinkFrame.GroupCallLeave(s.id, s.conv, LinkFrame.CALL_ALONE))
            finish(s.id, LinkFrame.CALL_ALONE)
        }
    }

    private fun armTimeout(id: String) {
        timeout?.cancel(false)
        timeout = exec.schedule({
            val s = active()?.takeIf { it.id == id } ?: return@schedule
            if (s.phase != Phase.JOINING) return@schedule
            link.send(LinkFrame.GroupCallLeave(id, s.conv, LinkFrame.CALL_FAILED))
            finish(id, LinkFrame.CALL_FAILED)
        }, SETUP_MS, TimeUnit.MILLISECONDS)
    }

    private fun finish(id: String, reason: String) {
        val s = _state.value?.takeIf { it.id == id } ?: return
        if (s.phase == Phase.ENDED) return
        timeout?.cancel(false)
        engine?.close()
        engine = null
        if (_ring.value == null) tone.stop()
        _frames.value = emptyMap()
        _local.value = null
        synchronized(lastFrame) { lastFrame.clear() }
        _state.value = s.copy(phase = Phase.ENDED, endReason = reason)
        exec.schedule({
            if (_state.value?.id == id && _state.value?.phase == Phase.ENDED) _state.value = null
        }, ENDED_MS, TimeUnit.MILLISECONDS)
        link.send(LinkFrame.GroupCallQuery(s.conv))
    }

    private fun reset() {
        _frames.value = emptyMap()
        _local.value = null
        synchronized(lastFrame) { lastFrame.clear() }
        aloneSince = 0L
    }
}
