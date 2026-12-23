package pl.sinusoide.sinuschat.desktop.call

import androidx.compose.ui.graphics.ImageBitmap
import dev.onvoid.webrtc.media.MediaDevices
import dev.onvoid.webrtc.media.video.VideoCaptureCapability
import dev.onvoid.webrtc.media.video.VideoDeviceSource
import dev.onvoid.webrtc.media.video.VideoTrack
import dev.onvoid.webrtc.media.video.VideoTrackSink

interface CameraFeed {
    fun start(onFrame: (ImageBitmap, Int) -> Unit): Boolean
    fun close()
}

object Cameras {
    @Volatile var override: (() -> CameraFeed)? = null

    fun open(): CameraFeed = override?.invoke() ?: CameraShot()
}

private class CameraShot : CameraFeed {

    private var source: VideoDeviceSource? = null
    private var track: VideoTrack? = null
    private var sink: VideoTrackSink? = null
    @Volatile private var closed = false
    @Volatile private var last = 0L

    @Synchronized
    override fun start(onFrame: (ImageBitmap, Int) -> Unit): Boolean {
        if (closed) return false
        val device = runCatching { MediaDevices.getVideoCaptureDevices().firstOrNull() }.getOrNull() ?: return false
        return try {
            val src = VideoDeviceSource().also { source = it }
            src.setVideoCaptureDevice(device)
            runCatching { MediaDevices.getVideoCaptureCapabilities(device) }.getOrNull().orEmpty()
                .filter { it.width <= MAX_WIDTH && it.height <= MAX_HEIGHT && it.frameRate >= MIN_RATE }
                .maxWithOrNull(compareBy<VideoCaptureCapability> { it.width * it.height }.thenBy { minOf(it.frameRate, RATE) })
                ?.let { src.setVideoCaptureCapability(VideoCaptureCapability(it.width, it.height, minOf(it.frameRate, RATE))) }
            src.start()
            val seen = VideoTrackSink { frame ->
                val now = System.currentTimeMillis()
                if (closed || now - last < FRAME_MS) return@VideoTrackSink
                last = now
                VideoFrames.toBitmap(frame, false)?.let { onFrame(it, frame.rotation) }
            }
            sink = seen
            track = CallEngine.factory().createVideoTrack("photo0", src).also { it.addSink(seen) }
            true
        } catch (e: Exception) {
            System.err.println("Aparat: ${e.message}")
            false
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        sink?.let { s -> runCatching { track?.removeSink(s) } }
        runCatching { source?.stop() }
        runCatching { track?.dispose() }
        runCatching { source?.dispose() }
        sink = null
        track = null
        source = null
    }

    private companion object {
        const val MAX_WIDTH = 1920
        const val MAX_HEIGHT = 1080
        const val MIN_RATE = 10
        const val RATE = 30
        const val FRAME_MS = 40L
    }
}
