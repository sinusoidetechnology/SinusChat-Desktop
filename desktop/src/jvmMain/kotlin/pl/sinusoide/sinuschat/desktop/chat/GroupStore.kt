package pl.sinusoide.sinuschat.desktop.chat

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import pl.sinusoide.sinuschat.desktop.PhoneLink
import pl.sinusoide.sinuschat.link.LinkFrame
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class GroupStore(private val link: PhoneLink, private val emit: (ChatEvent) -> Unit) {

    private class Pending(val ok: String?, val fail: String?, val onDone: ((Boolean) -> Unit)?)

    private val _info = MutableStateFlow<Map<String, LinkFrame.GroupInfo>>(emptyMap())
    val info: StateFlow<Map<String, LinkFrame.GroupInfo>> = _info

    private val _busy = MutableStateFlow<Set<String>>(emptySet())
    val busy: StateFlow<Set<String>> = _busy

    private val pending = ConcurrentHashMap<String, Pending>()
    private val exec = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "groups").apply { isDaemon = true } }

    fun request(conv: String) {
        link.send(LinkFrame.GroupRequest(conv))
    }

    private fun track(req: String, ok: String?, fail: String?, onDone: ((Boolean) -> Unit)?) {
        pending[req] = Pending(ok, fail, onDone)
        _busy.update { it + req }
        exec.schedule({
            pending.remove(req)?.let { p ->
                _busy.update { it - req }
                p.fail?.let { emit(ChatEvent.Info(it)) }
                p.onDone?.invoke(false)
            }
        }, 60, TimeUnit.SECONDS)
    }

    private fun send(frame: LinkFrame, req: String, ok: String?, fail: String?, onDone: ((Boolean) -> Unit)?): Boolean {
        if (!link.send(frame)) {
            emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
            return false
        }
        track(req, ok, fail, onDone)
        return true
    }

    fun update(update: LinkFrame.GroupUpdate, ok: String? = null, fail: String? = null, onDone: ((Boolean) -> Unit)? = null): Boolean {
        val req = UUID.randomUUID().toString()
        val sent = send(update.copy(req = req), req, ok, fail, onDone)
        if (sent) _info.update { all ->
            val g = all[update.conv] ?: return@update all
            all + (update.conv to g.copy(
                name = update.name ?: g.name,
                color = update.color ?: g.color,
                rights = update.rights ?: g.rights,
                ttlMs = update.ttlMs ?: g.ttlMs,
                trigger = update.trigger ?: g.trigger,
                muteUntil = update.muteUntil ?: g.muteUntil
            ))
        }
        return sent
    }

    fun member(conv: String, hash: String, action: String, ok: String?, fail: String?): Boolean {
        val req = UUID.randomUUID().toString()
        return send(LinkFrame.GroupMemberAction(conv, req, hash, action), req, ok, fail, null)
    }

    fun leave(conv: String, silent: Boolean, ok: String?, fail: String?, onDone: (Boolean) -> Unit): Boolean {
        val req = UUID.randomUUID().toString()
        return send(LinkFrame.GroupLeave(conv, req, silent), req, ok, fail, onDone)
    }

    fun changePhoto(conv: String, file: java.io.File, ok: String?, fail: String?): Boolean {
        if (!link.isConnected) {
            emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
            return false
        }
        val jpeg = ProfilePhoto.prepare(file) ?: return false
        val req = UUID.randomUUID().toString()
        track(req, ok, fail, null)
        exec.execute {
            val up = UUID.randomUUID().toString()
            val sent = link.send(LinkFrame.UploadStart(up, "group-avatar-$up", "group.jpg", "image/jpeg", jpeg.size.toLong())) &&
                jpeg.asList().chunked(LinkFrame.CHUNK_BYTES).withIndex().all { (i, part) ->
                    link.send(LinkFrame.UploadChunk(up, i, java.util.Base64.getEncoder().encodeToString(part.toByteArray())))
                } &&
                link.send(LinkFrame.UploadEnd(up)) &&
                link.send(LinkFrame.GroupUpdate(conv, req = req, avatarReq = up))
            if (!sent) {
                pending.remove(req)
                _busy.update { it - req }
                emit(ChatEvent.SendFailed(ChatStore.ERROR_OFFLINE))
            }
        }
        return true
    }

    fun onFrame(frame: LinkFrame): Boolean {
        when (frame) {
            is LinkFrame.GroupInfo -> if (frame.ok) _info.update { it + (frame.conv to frame) }
            is LinkFrame.GroupResult -> {
                val p = pending.remove(frame.req) ?: return true
                _busy.update { it - frame.req }
                (if (frame.ok) p.ok else p.fail)?.let { emit(ChatEvent.Info(it)) }
                p.onDone?.invoke(frame.ok)
                if (!frame.ok) request(frame.conv)
            }
            else -> return false
        }
        return true
    }

    fun forget(conv: String) {
        _info.update { it - conv }
    }

    fun wipe() {
        _info.value = emptyMap()
        pending.clear()
        _busy.value = emptySet()
    }
}
