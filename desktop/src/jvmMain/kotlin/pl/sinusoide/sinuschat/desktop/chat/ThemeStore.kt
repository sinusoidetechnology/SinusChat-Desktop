package pl.sinusoide.sinuschat.desktop.chat

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.jetbrains.skia.Image
import pl.sinusoide.sinuschat.desktop.PhoneLink
import pl.sinusoide.sinuschat.link.LinkFrame
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ThemeStore(
    private val link: PhoneLink,
    private val media: MediaStore,
    private val cache: ChatCache,
    private val blobs: BlobCache,
    private val emit: (ChatEvent) -> Unit
) {

    companion object {
        const val NONE = ""
        const val SINUSOIDE = "sinusoide"
        const val LOVE = "love"
        const val AERO = "aero"
        const val CUSTOM = "custom"
        val BUILT_IN = listOf(SINUSOIDE, LOVE, AERO)
        private const val MAX_SIDE = 2400

        private val builtIn = ConcurrentHashMap<String, ImageBitmap>()

        fun builtInImage(id: String): ImageBitmap? = load(id, "")

        fun builtInWide(id: String): ImageBitmap? = load(id, "_wide") ?: load(id, "")

        private fun load(id: String, suffix: String): ImageBitmap? {
            if (id !in BUILT_IN) return null
            val key = id + suffix
            builtIn[key]?.let { return it }
            val bytes = ThemeStore::class.java.getResourceAsStream("/themes/chat_theme_$key.webp")?.use { it.readBytes() } ?: return null
            val img = runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull() ?: return null
            builtIn[key] = img
            return img
        }
    }

    private class Pending(val ok: String?, val fail: String?)

    private val _info = MutableStateFlow(cache.loadThemes().associateBy { it.conv })
    val info: StateFlow<Map<String, LinkFrame.ChatThemeInfo>> = _info

    private val _custom = MutableStateFlow<Map<String, Pair<Long, ImageBitmap>>>(emptyMap())
    val custom: StateFlow<Map<String, Pair<Long, ImageBitmap>>> = _custom

    private val _busy = MutableStateFlow<Set<String>>(emptySet())
    val busy: StateFlow<Set<String>> = _busy

    private val pending = ConcurrentHashMap<String, Pending>()
    private val fetching = ConcurrentHashMap<String, Long>()
    private val exec = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "themes").apply { isDaemon = true } }

    init {
        showSaved()
    }

    fun loadSaved() {
        val saved = cache.loadThemes().associateBy { it.conv }
        _info.update { saved + it }
        persist()
        showSaved()
    }

    private fun showSaved() {
        val saved = _info.value.values.filter { it.id == CUSTOM }
        if (saved.isNotEmpty()) exec.execute {
            for (i in saved) {
                val img = blobs.get(imageKey(i.conv, i.stamp))?.let { media.decode(it) } ?: continue
                _custom.update { if (it[i.conv]?.first == i.stamp) it else it + (i.conv to (i.stamp to img)) }
            }
        }
    }

    private fun imageKey(conv: String, stamp: Long) = "theme:$conv:$stamp"

    private fun persist() {
        cache.saveThemes(_info.value.values.toList())
    }

    fun request(conv: String) {
        link.send(LinkFrame.ChatThemeRequest(conv))
    }

    fun image(conv: String): ImageBitmap? {
        val i = _info.value[conv] ?: return null
        return when (i.id) {
            CUSTOM -> _custom.value[conv]?.takeIf { it.first == i.stamp }?.second
            else -> builtInWide(i.id)
        }
    }

    private fun track(conv: String, req: String, ok: String?, fail: String?) {
        pending[req] = Pending(ok, fail)
        _busy.update { it + conv }
        exec.schedule({
            pending.remove(req)?.let { p ->
                _busy.update { it - conv }
                p.fail?.let { emit(ChatEvent.Info(it)) }
                request(conv)
            }
        }, 90, TimeUnit.SECONDS)
    }

    fun set(conv: String, id: String, scope: String, image: File?, ok: String?, fail: String?): Boolean {
        if (!link.isConnected) {
            emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
            return false
        }
        val req = UUID.randomUUID().toString()
        if (id != CUSTOM) {
            if (!link.send(LinkFrame.ChatThemeSet(conv, req, id, scope))) {
                emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
                return false
            }
            track(conv, req, ok, fail)
            return true
        }
        val file = image ?: return false
        track(conv, req, ok, fail)
        exec.execute {
            val jpeg = prepare(file)
            if (jpeg == null) {
                pending.remove(req)
                _busy.update { it - conv }
                fail?.let { emit(ChatEvent.Info(it)) }
                return@execute
            }
            val up = UUID.randomUUID().toString()
            val sent = link.send(LinkFrame.UploadStart(up, "theme-$up", "theme.jpg", "image/jpeg", jpeg.size.toLong())) &&
                jpeg.asList().chunked(LinkFrame.CHUNK_BYTES).withIndex().all { (i, part) ->
                    link.send(LinkFrame.UploadChunk(up, i, java.util.Base64.getEncoder().encodeToString(part.toByteArray())))
                } &&
                link.send(LinkFrame.UploadEnd(up)) &&
                link.send(LinkFrame.ChatThemeSet(conv, req, CUSTOM, scope, up))
            if (!sent) {
                pending.remove(req)
                _busy.update { it - conv }
                emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
            }
        }
        return true
    }

    fun respond(conv: String, accept: Boolean, ok: String?, fail: String?): Boolean {
        val req = UUID.randomUUID().toString()
        val scope = if (accept) LinkFrame.THEME_ACCEPT else LinkFrame.THEME_DECLINE
        if (!link.send(LinkFrame.ChatThemeSet(conv, req, scope = scope))) {
            emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
            return false
        }
        track(conv, req, ok, fail)
        return true
    }

    private fun prepare(file: File): ByteArray? = runCatching {
        val src = Image.makeFromEncoded(file.readBytes())
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(src.width, src.height))
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        surface.canvas.drawImageRect(src, org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()))
        val bytes = surface.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 88)?.bytes
        bytes?.takeIf { it.size <= LinkFrame.THEME_IMAGE_MAX_BYTES }
    }.getOrNull()

    private fun fetchCustom(info: LinkFrame.ChatThemeInfo) {
        if (_custom.value[info.conv]?.first == info.stamp) return
        if (fetching.put(info.conv, info.stamp) == info.stamp) return
        media.fetch(info.conv, info.stamp.toString(), LinkFrame.MEDIA_THEME, null) { r ->
            fetching.remove(info.conv)
            if (r !is MediaStore.Result.Bytes) return@fetch
            val img = media.decode(r.data) ?: return@fetch
            _info.value[info.conv]?.takeIf { it.id == CUSTOM && it.stamp == info.stamp }?.let { exec.execute { blobs.put(imageKey(info.conv, info.stamp), r.data) } }
            _custom.update { it + (info.conv to (info.stamp to img)) }
        }
    }

    fun onFrame(frame: LinkFrame): Boolean {
        when (frame) {
            is LinkFrame.ChatThemeInfo -> {
                val old = _info.value[frame.conv]
                _info.update { it + (frame.conv to frame) }
                if (old != frame) {
                    persist()
                    if (old?.id == CUSTOM && (frame.id != CUSTOM || frame.stamp != old.stamp)) exec.execute { blobs.remove(imageKey(old.conv, old.stamp)) }
                }
                if (frame.id == CUSTOM) fetchCustom(frame)
            }
            is LinkFrame.ChatThemeResult -> {
                val p = pending.remove(frame.req) ?: return true
                _busy.update { it - frame.conv }
                (if (frame.ok) p.ok else p.fail)?.let { emit(ChatEvent.Info(it)) }
                request(frame.conv)
            }
            else -> return false
        }
        return true
    }

    fun forget(conv: String) {
        _info.value[conv]?.takeIf { it.id == CUSTOM }?.let { old -> exec.execute { blobs.remove(imageKey(old.conv, old.stamp)) } }
        _info.update { it - conv }
        persist()
        _custom.update { it - conv }
    }

    fun wipe() {
        _info.value = emptyMap()
        _custom.value = emptyMap()
        pending.clear()
        fetching.clear()
        _busy.value = emptySet()
    }
}
