package pl.sinusoide.sinuschat.desktop.call

import androidx.compose.ui.graphics.ImageBitmap
import dev.onvoid.webrtc.CreateSessionDescriptionObserver
import dev.onvoid.webrtc.PeerConnectionObserver
import dev.onvoid.webrtc.RTCAnswerOptions
import dev.onvoid.webrtc.RTCBundlePolicy
import dev.onvoid.webrtc.RTCConfiguration
import dev.onvoid.webrtc.RTCIceCandidate
import dev.onvoid.webrtc.RTCIceConnectionState
import dev.onvoid.webrtc.RTCIceServer
import dev.onvoid.webrtc.RTCIceTransportPolicy
import dev.onvoid.webrtc.RTCOfferOptions
import dev.onvoid.webrtc.RTCPeerConnection
import dev.onvoid.webrtc.RTCRtcpMuxPolicy
import dev.onvoid.webrtc.RTCRtpSender
import dev.onvoid.webrtc.RTCRtpTransceiver
import dev.onvoid.webrtc.RTCSdpType
import dev.onvoid.webrtc.RTCSessionDescription
import dev.onvoid.webrtc.RTCSignalingState
import dev.onvoid.webrtc.SetSessionDescriptionObserver
import dev.onvoid.webrtc.media.MediaDevices
import dev.onvoid.webrtc.media.audio.AudioOptions
import dev.onvoid.webrtc.media.audio.AudioTrack
import dev.onvoid.webrtc.media.video.CustomVideoSource
import dev.onvoid.webrtc.media.video.VideoCaptureCapability
import dev.onvoid.webrtc.media.video.VideoDesktopSource
import dev.onvoid.webrtc.media.video.VideoDeviceSource
import dev.onvoid.webrtc.media.video.VideoTrack
import dev.onvoid.webrtc.media.video.VideoTrackSink
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import pl.sinusoide.sinuschat.link.IceServer
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class GroupCallEngine(
    private val me: String,
    private val ice: List<IceServer>,
    private val relayOnly: Boolean,
    private val exec: ScheduledExecutorService,
    private val signal: (String, JsonObject) -> Unit,
    private val onChange: () -> Unit,
    private val onRemoteFrame: (String, ImageBitmap, Int) -> Unit,
    private val onLocalFrame: (ImageBitmap) -> Unit
) {

    class PeerView(val hash: String, val connected: Boolean, val videoOn: Boolean, val screenOn: Boolean)

    enum class Attach { OK, FAILED }

    companion object {
        private const val FRAME_MS = 66L
        private const val LOCAL_FRAME_MS = 80L
        private const val ICE_FLUSH_MS = 300L
        private const val MISSING_MS = 45_000L
        private const val RETRY_MS = 2_000L
    }

    private inner class Peer(val hash: String) {
        var pc: RTCPeerConnection? = null
        var state = RTCIceConnectionState.NEW
        var remoteSet = false
        val pendingIce = mutableListOf<RTCIceCandidate>()
        val outIce = mutableListOf<RTCIceCandidate>()
        var flushPosted = false
        var offered = false
        var missingSince = 0L
        var videoOn = false
        var screenOn = false
        var needsRenego = false
        var mediaSent = false
        var frameKey: ByteArray? = null
        var frame: FrameCrypt? = null
        var videoSender: RTCRtpSender? = null
        var remoteVideo: VideoTrack? = null
        var sink: VideoTrackSink? = null
        @Volatile var lastFrame = 0L
        val busy = AtomicBoolean(false)
        val connected get() = state == RTCIceConnectionState.CONNECTED || state == RTCIceConnectionState.COMPLETED
    }

    private val peers = LinkedHashMap<String, Peer>()
    private val offeredKeys = HashMap<String, ByteArray>()
    var members: List<String> = emptyList()
        private set
    private var audioTrack: AudioTrack? = null
    private var blankSource: CustomVideoSource? = null
    private var blank: VideoTrack? = null
    private var cameraSource: VideoDeviceSource? = null
    private var cameraTrack: VideoTrack? = null
    private var screenSource: VideoDesktopSource? = null
    private var screenTrack: VideoTrack? = null
    private var cameraBeforeShare = false
    var micOn = true
        private set
    var cameraOn = false
        private set
    var sharing = false
        private set
    var connectedSince = 0L
        private set
    @Volatile private var closed = false
    @Volatile private var lastLocal = 0L
    private val localBusy = AtomicBoolean(false)

    private val localSink = VideoTrackSink { frame ->
        val now = System.currentTimeMillis()
        if (closed || now - lastLocal < LOCAL_FRAME_MS || !localBusy.compareAndSet(false, true)) return@VideoTrackSink
        try {
            lastLocal = now
            VideoFrames.toBitmap(frame, false)?.let { onLocalFrame(it) }
        } finally {
            localBusy.set(false)
        }
    }

    fun peers(): List<PeerView> = peers.values.map { PeerView(it.hash, it.connected, it.videoOn, it.screenOn) }

    fun open(camera: Boolean): Boolean {
        val f = CallEngine.factory()
        val source = f.createAudioSource(AudioOptions().apply {
            echoCancellation = true
            autoGainControl = true
            noiseSuppression = true
            highpassFilter = true
        })
        audioTrack = f.createAudioTrack("ga", source)
        val placeholder = CustomVideoSource()
        blankSource = placeholder
        blank = f.createVideoTrack("gv", placeholder).also { it.isEnabled = false }
        if (camera) setCamera(true)
        return true
    }

    private fun outgoing(): VideoTrack? = when {
        sharing -> screenTrack
        cameraOn -> cameraTrack
        else -> blank
    }

    fun onState(list: List<String>) {
        if (closed) return
        members = list
        if (me !in list) return
        for (m in list) {
            if (m == me || peers.containsKey(m)) continue
            val p = createPeer(m) ?: continue
            if (me < m) offer(p)
        }
        val now = System.currentTimeMillis()
        for ((hash, peer) in peers.entries.toList()) {
            if (hash in list) {
                peer.missingSince = 0L
                continue
            }
            if (!peer.connected) {
                closePeer(hash)
                continue
            }
            if (peer.missingSince == 0L) peer.missingSince = now
            if (now - peer.missingSince > MISSING_MS) closePeer(hash)
            else exec.schedule({ onState(members) }, MISSING_MS + 1_000L, TimeUnit.MILLISECONDS)
        }
        if (list.size > 1 && connectedSince == 0L && peers.values.any { it.connected }) connectedSince = System.currentTimeMillis()
        onChange()
    }

    private fun createPeer(hash: String): Peer? {
        val f = CallEngine.factory()
        val peer = Peer(hash)
        val config = RTCConfiguration().apply {
            iceServers = ice.map { s ->
                RTCIceServer().apply {
                    urls = s.urls
                    if (s.username.isNotEmpty()) {
                        username = s.username
                        password = s.credential
                    }
                }
            }
            iceTransportPolicy = if (relayOnly) RTCIceTransportPolicy.RELAY else RTCIceTransportPolicy.ALL
            bundlePolicy = RTCBundlePolicy.MAX_BUNDLE
            rtcpMuxPolicy = RTCRtcpMuxPolicy.REQUIRE
        }
        val pc = runCatching { f.createPeerConnection(config, observer(peer)) }.getOrNull() ?: return null
        audioTrack?.let { pc.addTrack(it, listOf("g")) }
        outgoing()?.let { track ->
            peer.videoSender = pc.addTrack(track, listOf("g"))
            tune(peer.videoSender)
        }
        peer.pc = pc
        peers[hash] = peer
        return peer
    }

    private fun observer(peer: Peer) = object : PeerConnectionObserver {
        override fun onIceCandidate(candidate: RTCIceCandidate) {
            exec.execute { queueIce(peer, candidate) }
        }

        override fun onIceConnectionChange(state: RTCIceConnectionState) {
            exec.execute { onIce(peer, state) }
        }

        override fun onTrack(transceiver: RTCRtpTransceiver) {
            peer.frame?.attach(transceiver.receiver)
            val track = runCatching { transceiver.receiver.track }.getOrNull()
            if (track is VideoTrack) exec.execute { attachRemote(peer, track) }
        }
    }

    private fun attachRemote(peer: Peer, track: VideoTrack) {
        if (closed || peers[peer.hash] !== peer) return
        peer.sink?.let { s -> runCatching { peer.remoteVideo?.removeSink(s) } }
        val sink = VideoTrackSink { frame ->
            val now = System.currentTimeMillis()
            if (closed || now - peer.lastFrame < FRAME_MS || !peer.busy.compareAndSet(false, true)) return@VideoTrackSink
            try {
                peer.lastFrame = now
                VideoFrames.toBitmap(frame, !peer.screenOn)?.let { onRemoteFrame(peer.hash, it, frame.rotation) }
            } finally {
                peer.busy.set(false)
            }
        }
        peer.remoteVideo = track
        peer.sink = sink
        track.addSink(sink)
    }

    private fun tune(sender: RTCRtpSender?) {
        sender ?: return
        runCatching {
            val params = sender.parameters
            params.encodings?.forEach {
                it.maxBitrate = if (sharing) 1_500_000 else 600_000
                it.maxFramerate = if (sharing) 15.0 else 24.0
            }
            sender.parameters = params
        }
    }

    private fun queueIce(peer: Peer, c: RTCIceCandidate) {
        if (closed || peers[peer.hash] !== peer) return
        peer.outIce += c
        if (peer.flushPosted) return
        peer.flushPosted = true
        exec.schedule({
            peer.flushPosted = false
            if (peer.outIce.isEmpty() || peers[peer.hash] !== peer) return@schedule
            val batch = peer.outIce.toList()
            peer.outIce.clear()
            signal(peer.hash, buildJsonObject {
                put("t", "ice")
                put("c", buildJsonArray {
                    for (cand in batch) add(buildJsonObject {
                        put("m", cand.sdpMid)
                        put("i", cand.sdpMLineIndex)
                        put("c", cand.sdp)
                    })
                })
            })
        }, ICE_FLUSH_MS, TimeUnit.MILLISECONDS)
    }

    private fun onIce(peer: Peer, s: RTCIceConnectionState) {
        if (closed || peers[peer.hash] !== peer) return
        peer.state = s
        if (peer.connected && connectedSince == 0L) connectedSince = System.currentTimeMillis()
        if (peer.connected && !peer.mediaSent) sendMedia(peer)
        if (s == RTCIceConnectionState.FAILED && me < peer.hash) {
            exec.schedule({
                if (closed || peers[peer.hash] !== peer || peer.hash !in members) return@schedule
                closePeer(peer.hash)
                createPeer(peer.hash)?.let { offer(it) }
                onChange()
            }, RETRY_MS, TimeUnit.MILLISECONDS)
        }
        onChange()
    }

    private fun sendMedia(peer: Peer) {
        peer.mediaSent = true
        signal(peer.hash, buildJsonObject {
            put("t", "media")
            put("v", cameraOn || sharing)
            put("s", sharing)
        })
    }

    private fun broadcastMedia() {
        for (peer in peers.values) sendMedia(peer)
    }

    private fun described(pc: RTCPeerConnection, done: (RTCSessionDescription) -> Unit) = object : CreateSessionDescriptionObserver {
        override fun onSuccess(description: RTCSessionDescription) {
            pc.setLocalDescription(description, object : SetSessionDescriptionObserver {
                override fun onSuccess() {
                    exec.execute { if (!closed) done(description) }
                }

                override fun onFailure(error: String) {
                    System.err.println("grupa local: $error")
                }
            })
        }

        override fun onFailure(error: String) {
            System.err.println("grupa sdp: $error")
        }
    }

    private fun offer(peer: Peer) {
        val pc = peer.pc ?: return
        peer.offered = true
        pc.createOffer(RTCOfferOptions(), described(pc) { sdp ->
            signal(peer.hash, buildJsonObject {
                put("t", "offer")
                put("sdp", sdp.sdp)
            })
        })
    }

    private fun renegotiate(peer: Peer) {
        val pc = peer.pc ?: return
        if (!peer.remoteSet || pc.signalingState != RTCSignalingState.STABLE) {
            peer.needsRenego = true
            return
        }
        peer.needsRenego = false
        peer.frame?.attachAll(pc)
        pc.createOffer(RTCOfferOptions(), described(pc) { sdp ->
            signal(peer.hash, buildJsonObject {
                put("t", "offer")
                put("r", true)
                put("sdp", sdp.sdp)
            })
        })
    }

    fun onSignal(from: String, o: JsonObject) {
        if (closed || from.isEmpty() || from == me) return
        when (o.str("t")) {
            "fkey" -> {
                val k = o.str("k")?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
                if (k != null && k.size == 32) offeredKeys[from] = k
            }
            "offer" -> {
                val sdp = o.str("sdp") ?: return
                val existing = peers[from]
                if (o.bool("r") && existing?.pc != null && existing.remoteSet) {
                    acceptOffer(existing, sdp, renegotiation = true)
                    return
                }
                if (me < from && existing?.offered == true && !existing.connected) return
                existing?.let { if (it.remoteSet || it.offered) closePeer(from) }
                val key = o.str("fk")?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
                    ?.takeIf { it.size == 32 } ?: return
                val peer = peers[from] ?: createPeer(from) ?: return
                peer.frameKey = key
                acceptOffer(peer, sdp, renegotiation = false)
                onChange()
            }
            "answer" -> {
                val peer = peers[from] ?: return
                val pc = peer.pc ?: return
                val sdp = o.str("sdp") ?: return
                val key = offeredKeys[from]
                if (peer.frame == null) {
                    if (key == null || !o.bool("fke")) {
                        System.err.println("grupa: odpowiedź bez szyfrowania klatek, rozłączam")
                        closePeer(from)
                        return
                    }
                    peer.frame = FrameCrypt(key).also { it.attachAll(pc) }
                }
                pc.setRemoteDescription(RTCSessionDescription(RTCSdpType.ANSWER, sdp), object : SetSessionDescriptionObserver {
                    override fun onSuccess() {
                        exec.execute {
                            peer.remoteSet = true
                            drainIce(peer)
                            if (peer.needsRenego) renegotiate(peer)
                        }
                    }

                    override fun onFailure(error: String) {
                        System.err.println("grupa answer: $error")
                    }
                })
            }
            "media" -> {
                val peer = peers[from] ?: return
                peer.videoOn = o.bool("v")
                peer.screenOn = o.bool("s")
                onChange()
            }
            "ice" -> {
                val peer = peers[from] ?: createPeer(from) ?: return
                val arr = o["c"] as? JsonArray ?: return
                for (el in arr) {
                    val c = runCatching { el.jsonObject }.getOrNull() ?: continue
                    val cand = RTCIceCandidate(c.str("m") ?: "", (c["i"] as? JsonPrimitive)?.intOrNull ?: 0, c.str("c") ?: continue)
                    if (peer.remoteSet) runCatching { peer.pc?.addIceCandidate(cand) } else peer.pendingIce += cand
                }
            }
        }
    }

    private fun acceptOffer(peer: Peer, sdp: String, renegotiation: Boolean) {
        val pc = peer.pc ?: return
        val apply = {
            pc.setRemoteDescription(RTCSessionDescription(RTCSdpType.OFFER, sdp), object : SetSessionDescriptionObserver {
                override fun onSuccess() {
                    exec.execute {
                        if (closed || peers[peer.hash] !== peer) return@execute
                        peer.remoteSet = true
                        drainIce(peer)
                        val key = peer.frameKey
                        if (!renegotiation && key != null && peer.frame == null) peer.frame = FrameCrypt(key)
                        val frame = peer.frame ?: run { closePeer(peer.hash); return@execute }
                        frame.attachAll(pc)
                        pc.createAnswer(RTCAnswerOptions(), described(pc) { answer ->
                            signal(peer.hash, buildJsonObject {
                                put("t", "answer")
                                put("sdp", answer.sdp)
                                if (peer.frame != null) put("fke", true)
                            })
                            if (peer.needsRenego) renegotiate(peer)
                        })
                    }
                }

                override fun onFailure(error: String) {
                    System.err.println("grupa offer: $error")
                }
            })
        }
        if (renegotiation && pc.signalingState == RTCSignalingState.HAVE_LOCAL_OFFER) {
            if (me < peer.hash) return
            peer.needsRenego = true
            pc.setLocalDescription(RTCSessionDescription(RTCSdpType.ROLLBACK, ""), object : SetSessionDescriptionObserver {
                override fun onSuccess() {
                    exec.execute { apply() }
                }

                override fun onFailure(error: String) {
                    System.err.println("grupa rollback: $error")
                }
            })
            return
        }
        apply()
    }

    private fun drainIce(peer: Peer) {
        val pc = peer.pc ?: return
        peer.pendingIce.forEach { runCatching { pc.addIceCandidate(it) } }
        peer.pendingIce.clear()
    }

    private fun closePeer(hash: String) {
        val peer = peers.remove(hash) ?: return
        peer.sink?.let { s -> runCatching { peer.remoteVideo?.removeSink(s) } }
        runCatching { peer.pc?.close() }
        peer.pc = null
        onChange()
    }

    fun setMic(on: Boolean) {
        micOn = on
        audioTrack?.isEnabled = on
    }

    private fun replaceAll(track: VideoTrack?) {
        for (peer in peers.values) {
            val sender = peer.videoSender ?: continue
            runCatching { sender.replaceTrack(track) }
            tune(sender)
        }
    }

    fun setCamera(on: Boolean): Attach {
        if (closed) return Attach.FAILED
        if (!on) {
            cameraOn = false
            runCatching { cameraSource?.stop() }
            cameraTrack?.isEnabled = false
            if (!sharing) replaceAll(blank)
            broadcastMedia()
            return Attach.OK
        }
        if (sharing) stopShareInternal()
        val track = cameraTrack ?: run {
            val device = runCatching { MediaDevices.getVideoCaptureDevices().firstOrNull() }.getOrNull() ?: return Attach.FAILED
            try {
                val source = VideoDeviceSource()
                source.setVideoCaptureDevice(device)
                capability(device)?.let { source.setVideoCaptureCapability(it) }
                cameraSource = source
                CallEngine.factory().createVideoTrack("gc", source).also {
                    it.addSink(localSink)
                    cameraTrack = it
                }
            } catch (e: Exception) {
                System.err.println("Kamera: ${e.message}")
                return Attach.FAILED
            }
        }
        try {
            cameraSource?.start()
        } catch (e: Exception) {
            System.err.println("Kamera: ${e.message}")
            return Attach.FAILED
        }
        track.isEnabled = true
        cameraOn = true
        replaceAll(track)
        broadcastMedia()
        return Attach.OK
    }

    private fun capability(device: dev.onvoid.webrtc.media.video.VideoDevice): VideoCaptureCapability? {
        val caps = runCatching { MediaDevices.getVideoCaptureCapabilities(device) }.getOrNull().orEmpty()
        val best = caps.filter { it.width <= 960 && it.height <= 540 && it.frameRate >= 15 }
            .maxWithOrNull(compareBy<VideoCaptureCapability> { it.width * it.height }.thenBy { minOf(it.frameRate, 24) })
            ?: caps.filter { it.width <= 1280 && it.height <= 720 }.maxByOrNull { it.width * it.height }
            ?: return null
        return VideoCaptureCapability(best.width, best.height, minOf(best.frameRate, 24))
    }

    fun startShare(target: ShareTarget): Attach {
        if (closed) return Attach.FAILED
        val oldTrack = screenTrack
        val oldSource = screenSource
        return try {
            val source = VideoDesktopSource()
            source.setSourceId(target.id, target.window)
            source.setFrameRate(15)
            source.setMaxFrameSize(1920, 1080)
            source.start()
            val track = CallEngine.factory().createVideoTrack("gs", source)
            if (!sharing) cameraBeforeShare = cameraOn
            runCatching { cameraSource?.stop() }
            cameraTrack?.isEnabled = false
            screenSource = source
            screenTrack = track
            sharing = true
            replaceAll(track)
            runCatching { oldSource?.stop() }
            runCatching { oldTrack?.dispose() }
            runCatching { oldSource?.dispose() }
            broadcastMedia()
            Attach.OK
        } catch (e: Exception) {
            System.err.println("Ekran: ${e.message}")
            Attach.FAILED
        }
    }

    fun stopShare() {
        if (!sharing) return
        stopShareInternal()
        if (cameraBeforeShare && setCamera(true) == Attach.OK) return
        cameraOn = false
        replaceAll(blank)
        broadcastMedia()
    }

    private fun stopShareInternal() {
        sharing = false
        val track = screenTrack
        val source = screenSource
        screenTrack = null
        screenSource = null
        runCatching { source?.stop() }
        replaceAll(if (cameraOn) cameraTrack else blank)
        runCatching { track?.dispose() }
        runCatching { source?.dispose() }
    }

    fun close() {
        if (closed) return
        closed = true
        for (hash in peers.keys.toList()) {
            val peer = peers.remove(hash) ?: continue
            peer.sink?.let { s -> runCatching { peer.remoteVideo?.removeSink(s) } }
            runCatching { peer.pc?.close() }
        }
        runCatching { cameraTrack?.removeSink(localSink) }
        runCatching { cameraSource?.stop() }
        runCatching { screenSource?.stop() }
        runCatching { screenTrack?.dispose() }
        runCatching { screenSource?.dispose() }
        runCatching { cameraTrack?.dispose() }
        runCatching { cameraSource?.dispose() }
        runCatching { blank?.dispose() }
        runCatching { blankSource?.dispose() }
        runCatching { audioTrack?.dispose() }
        cameraTrack = null
        cameraSource = null
        screenTrack = null
        screenSource = null
        blank = null
        blankSource = null
        audioTrack = null
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.bool(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull == true
}
