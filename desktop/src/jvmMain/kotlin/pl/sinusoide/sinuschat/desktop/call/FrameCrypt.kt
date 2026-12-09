package pl.sinusoide.sinuschat.desktop.call

import dev.onvoid.webrtc.RTCEncodedFrame
import dev.onvoid.webrtc.RTCEncodedFrameTransformer
import dev.onvoid.webrtc.RTCEncodedVideoFrame
import dev.onvoid.webrtc.RTCRtpReceiver
import dev.onvoid.webrtc.RTCRtpSender
import pl.sinusoide.sinuschat.link.LinkCrypto
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class FrameCrypt(key: ByteArray) {

    enum class Codec { AUDIO, VP8, H264, OTHER }

    private val aes = SecretKeySpec(deriveKey(key), "AES")
    private val counts = ConcurrentHashMap<Long, Int>()
    private val random = SecureRandom()
    private val attached = HashSet<String>()
    @Volatile var failures = 0L
        private set

    private val encrypter = RTCEncodedFrameTransformer { frame -> transform(frame, true) }
    private val decrypter = RTCEncodedFrameTransformer { frame -> transform(frame, false) }

    @Synchronized
    fun attach(sender: RTCRtpSender?) {
        val id = "s:" + (runCatching { sender?.track?.id }.getOrNull() ?: return)
        if (!attached.add(id)) return
        runCatching { sender!!.setTransform(encrypter) }.onFailure { attached.remove(id) }
    }

    @Synchronized
    fun attachAll(pc: dev.onvoid.webrtc.RTCPeerConnection?) {
        val peer = pc ?: return
        runCatching { peer.senders }.getOrNull()?.forEach { attach(it) }
        runCatching { peer.receivers }.getOrNull()?.forEach { attach(it) }
    }

    @Synchronized
    fun attach(receiver: RTCRtpReceiver?) {
        val id = "r:" + (runCatching { receiver?.track?.id }.getOrNull() ?: return)
        if (!attached.add(id)) return
        runCatching { receiver!!.setTransform(decrypter) }.onFailure { attached.remove(id) }
    }

    private fun codecOf(frame: RTCEncodedFrame): Codec {
        if (frame !is RTCEncodedVideoFrame) return Codec.AUDIO
        val mime = runCatching { frame.mimeType }.getOrNull().orEmpty().lowercase()
        return when {
            mime.endsWith("vp8") -> Codec.VP8
            mime.endsWith("h264") -> Codec.H264
            else -> Codec.OTHER
        }
    }

    private fun transform(frame: RTCEncodedFrame, encrypt: Boolean) {
        try {
            val buf = frame.data ?: return
            if (buf.remaining() == 0) return
            val data = ByteArray(buf.remaining()).also { buf.duplicate().get(it) }
            val codec = codecOf(frame)
            val key = frame is RTCEncodedVideoFrame && frame.isKeyFrame
            val out = if (encrypt) {
                encrypt(data, codec, key, frame.ssrc, frame.timestamp)
            } else {
                decrypt(data, codec, key)
            }
            if (out == null) {
                failures++
                frame.drop()
            } else {
                frame.setData(out)
            }
        } catch (_: Throwable) {
            failures++
            runCatching { frame.drop() }
        }
    }

    private fun nextIv(ssrc: Long, timestamp: Long): ByteArray {
        val count = counts.compute(ssrc) { _, c -> if (c == null) random.nextInt(0xFFFF) else c + 1 }!!
        return ByteBuffer.allocate(IV_LEN)
            .putInt(ssrc.toInt())
            .putInt(timestamp.toInt())
            .putInt((timestamp - (count.toLong() and 0xFFFFFFFFL) % 0xFFFF).toInt())
            .array()
    }

    fun encrypt(data: ByteArray, codec: Codec, keyFrame: Boolean, ssrc: Long, timestamp: Long): ByteArray? {
        val head = headerLength(data, codec, keyFrame).coerceAtMost(data.size)
        val header = data.copyOfRange(0, head)
        val iv = nextIv(ssrc, timestamp)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, aes, GCMParameterSpec(TAG_BITS, iv))
        c.updateAAD(header)
        val sealed = c.doFinal(data, head, data.size - head)
        val tail = sealed + iv + byteArrayOf(IV_LEN.toByte(), 0)
        return if (codec == Codec.H264) header + writeRbsp(tail) else header + tail
    }

    fun decrypt(data: ByteArray, codec: Codec, keyFrame: Boolean): ByteArray? {
        if (data.size < 2) return null
        val head = headerLength(data, codec, keyFrame)
        if (data.size < head + IV_LEN + 2 + TAG_BITS / 8) return null
        var body = data.copyOfRange(head, data.size)
        if (codec == Codec.H264 && needsUnescape(body)) body = parseRbsp(body)
        val ivLen = body[body.size - 2].toInt() and 0xFF
        val payloadLen = body.size - ivLen - 2
        if (ivLen != IV_LEN || payloadLen < TAG_BITS / 8) return null
        val iv = body.copyOfRange(payloadLen, payloadLen + ivLen)
        val header = data.copyOfRange(0, head)
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, aes, GCMParameterSpec(TAG_BITS, iv))
            c.updateAAD(header)
            header + c.doFinal(body, 0, payloadLen)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val IV_LEN = 12
        private const val TAG_BITS = 128
        private val SALT = "SinusChat frame v1".toByteArray()

        fun deriveKey(key: ByteArray): ByteArray = LinkCrypto.hkdf(SALT, key, ByteArray(128), 16)

        fun headerLength(data: ByteArray, codec: Codec, keyFrame: Boolean): Int = when (codec) {
            Codec.AUDIO -> 1
            Codec.VP8 -> if (keyFrame) 10 else 3
            Codec.H264 -> h264Header(data)
            Codec.OTHER -> 0
        }

        private fun h264Header(data: ByteArray): Int {
            var i = 0
            val n = data.size
            while (i < n - 3) {
                val b2 = data[i + 2].toInt() and 0xFF
                if (b2 > 1) {
                    i += 3
                } else if (b2 == 1) {
                    if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) {
                        val start = i + 3
                        if (start < n) {
                            val type = data[start].toInt() and 0x1F
                            if (type == 5 || type == 1) return (start + 2) and 0xFF
                        }
                    }
                    i += 3
                } else {
                    i++
                }
            }
            return 0
        }

        fun writeRbsp(data: ByteArray): ByteArray {
            val out = ByteArrayOutputStream(data.size + 16)
            var zeros = 0
            for (b in data) {
                val v = b.toInt() and 0xFF
                if (v <= 3 && zeros >= 2) {
                    out.write(3)
                    zeros = 0
                }
                out.write(v)
                if (v == 0) zeros++ else zeros = 0
            }
            return out.toByteArray()
        }

        fun needsUnescape(data: ByteArray): Boolean {
            for (i in 0 until data.size - 3) {
                if (data[i].toInt() == 0 && data[i + 1].toInt() == 0 && data[i + 2].toInt() == 3) return true
            }
            return false
        }

        fun parseRbsp(data: ByteArray): ByteArray {
            val out = ByteArrayOutputStream(data.size)
            var i = 0
            while (i < data.size) {
                if (data.size - i >= 3 && data[i].toInt() == 0 && data[i + 1].toInt() == 0 && data[i + 2].toInt() == 3) {
                    out.write(0)
                    out.write(0)
                    i += 3
                } else {
                    out.write(data[i].toInt())
                    i++
                }
            }
            return out.toByteArray()
        }
    }
}
