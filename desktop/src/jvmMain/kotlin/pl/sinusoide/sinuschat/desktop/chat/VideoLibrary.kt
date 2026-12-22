package pl.sinusoide.sinuschat.desktop.chat

import org.bytedeco.ffmpeg.global.avutil
import org.bytedeco.javacv.FFmpegFrameGrabber
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask

internal object VideoLibrary {

    private val loading = FutureTask {
        avutil.av_log_set_level(avutil.AV_LOG_QUIET)
        FFmpegFrameGrabber.tryLoad()
    }

    private val loader by lazy { Thread(loading, "video-library").apply { isDaemon = true; start() } }

    fun await() {
        loader
        try {
            loading.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }
}
