package pl.sinusoide.sinuschat.desktop.call

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameCryptTest {

    private val key = ByteArray(32) { it.toByte() }

    @Test
    fun audioRoundTripKeepsFirstByte() {
        val a = FrameCrypt(key)
        val b = FrameCrypt(key)
        val data = Random(1).nextBytes(160)
        val enc = a.encrypt(data, FrameCrypt.Codec.AUDIO, false, 0x1234L, 0xFFFFFFF0L)!!
        assertEquals(data[0], enc[0])
        assertEquals(data.size + 16 + 12 + 2, enc.size)
        assertEquals(12, enc[enc.size - 2].toInt())
        assertEquals(0, enc[enc.size - 1].toInt())
        assertContentEquals(data, b.decrypt(enc, FrameCrypt.Codec.AUDIO, false))
    }

    @Test
    fun vp8HeaderStaysClear() {
        val a = FrameCrypt(key)
        val data = Random(2).nextBytes(500)
        val enc = a.encrypt(data, FrameCrypt.Codec.VP8, true, 7L, 90000L)!!
        assertContentEquals(data.copyOfRange(0, 10), enc.copyOfRange(0, 10))
        assertContentEquals(data, a.decrypt(enc, FrameCrypt.Codec.VP8, true))
        val delta = a.encrypt(data, FrameCrypt.Codec.VP8, false, 7L, 93000L)!!
        assertContentEquals(data, a.decrypt(delta, FrameCrypt.Codec.VP8, false))
    }

    @Test
    fun h264WithEscaping() {
        val a = FrameCrypt(key)
        val sps = byteArrayOf(0, 0, 0, 1, 0x67, 0x42, 0x00, 0x1f)
        val pps = byteArrayOf(0, 0, 0, 1, 0x68, 0xce.toByte(), 0x3c, 0x80.toByte())
        val slice = byteArrayOf(0, 0, 0, 1, 0x65, 0x88.toByte()) + Random(3).nextBytes(3000)
        val data = sps + pps + slice
        assertEquals(sps.size + pps.size + 4 + 2, FrameCrypt.headerLength(data, FrameCrypt.Codec.H264, true))
        repeat(50) { n ->
            val enc = a.encrypt(data, FrameCrypt.Codec.H264, true, 99L, 1000L + n)!!
            val head = FrameCrypt.headerLength(data, FrameCrypt.Codec.H264, true)
            val body = enc.copyOfRange(head, enc.size)
            for (i in 0 until body.size - 2) {
                assertTrue(!(body[i].toInt() == 0 && body[i + 1].toInt() == 0 && (body[i + 2].toInt() and 0xFF) <= 2))
            }
            assertContentEquals(data, a.decrypt(enc, FrameCrypt.Codec.H264, true))
        }
    }

    @Test
    fun rbspRoundTrip() {
        val raw = byteArrayOf(0, 0, 0, 0, 0, 1, 0, 0, 2, 0, 0, 3, 5)
        val esc = FrameCrypt.writeRbsp(raw)
        assertContentEquals(raw, FrameCrypt.parseRbsp(esc))
    }

    @Test
    fun wrongKeyIsRejected() {
        val data = Random(4).nextBytes(100)
        val enc = FrameCrypt(key).encrypt(data, FrameCrypt.Codec.AUDIO, false, 1L, 2L)!!
        assertNull(FrameCrypt(ByteArray(32)).decrypt(enc, FrameCrypt.Codec.AUDIO, false))
        assertNull(FrameCrypt(key).decrypt(data, FrameCrypt.Codec.AUDIO, false))
    }

    @Test
    fun keyDerivationMatchesWebrtcHkdf() {
        val prk = javax.crypto.Mac.getInstance("HmacSHA256").run {
            init(javax.crypto.spec.SecretKeySpec("SinusChat frame v1".toByteArray(), "HmacSHA256")); doFinal(key)
        }
        val okm = javax.crypto.Mac.getInstance("HmacSHA256").run {
            init(javax.crypto.spec.SecretKeySpec(prk, "HmacSHA256")); doFinal(ByteArray(128) + byteArrayOf(1))
        }
        assertContentEquals(okm.copyOf(16), FrameCrypt.deriveKey(key))
    }
}
