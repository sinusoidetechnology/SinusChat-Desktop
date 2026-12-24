package pl.sinusoide.sinuschat.desktop.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.sinusoide.sinuschat.desktop.SecureStore
import pl.sinusoide.sinuschat.desktop.SecureStore.Stored
import pl.sinusoide.sinuschat.link.LinkCrypto
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class KeyGuard(private val file: String = FILE, private val names: List<String> = KEY_FILES) {

    @Serializable
    private data class Box(val salt: String, val rounds: Int, val length: Int, val master: String, val hello: String? = null)

    private val json = Json { ignoreUnknownKeys = true }
    private val keys = HashMap<String, ByteArray>()
    private val waiting = ArrayList<() -> Unit>()
    private var box: Box? = null
    private var master: ByteArray? = null

    @Volatile var present = false
        private set

    init {
        reload()
    }

    val readable: Boolean @Synchronized get() = box != null
    val length: Int @Synchronized get() = box?.length ?: 0
    val closed: Boolean @Synchronized get() = present && master == null
    val helloReady: Boolean @Synchronized get() = !present || master != null || box?.hello != null

    @Synchronized
    fun reload() {
        if (master != null) return
        val stored = SecureStore.load(file)
        present = stored != Stored.Missing
        box = (stored as? Stored.Data)?.let { d ->
            runCatching { json.decodeFromString(Box.serializer(), String(d.bytes, Charsets.UTF_8)) }.getOrNull()
        }
    }

    fun whenOpen(action: () -> Unit) {
        val now = synchronized(this) {
            if (closed) waiting += action
            !closed
        }
        if (now) action()
    }

    private fun announce() {
        val ready = synchronized(this) { waiting.toList().also { waiting.clear() } }
        ready.forEach { runCatching(it) }
    }

    fun open(pin: String): Boolean {
        val b = synchronized(this) { box } ?: return false
        if (pin.length != b.length) return false
        val raw = unlock(derive(pin, decode(b.salt), b.rounds), MASTER, decode(b.master)) ?: return false
        adopt(raw)
        return true
    }

    fun openHello(): Boolean {
        if (!closed) return true
        val raw = synchronized(this) { box?.hello }?.let(::decode)?.takeIf { it.size == KEY_BYTES } ?: return false
        adopt(raw)
        return true
    }

    private fun adopt(raw: ByteArray) {
        val first = synchronized(this) {
            if (master != null) return
            master = raw
            settle()
            true
        }
        if (first) announce()
    }

    fun set(pin: String): Boolean {
        val fresh = synchronized(this) {
            if (closed) reload()
            if (closed && box != null) return false
            if (present && box == null && SecureStore.load(file) == Stored.Busy) return false
            val raw = master ?: LinkCrypto.randomBytes(KEY_BYTES)
            val salt = LinkCrypto.randomBytes(16)
            val next = Box(encode(salt), ROUNDS, pin.length, encode(lock(derive(pin, salt, ROUNDS), MASTER, raw)), box?.hello)
            if (!save(next)) return false
            val before = master
            master = raw
            settle()
            before == null
        }
        if (fresh) announce()
        return true
    }

    @Synchronized
    fun setHello(on: Boolean): Boolean {
        val b = box ?: return !present
        val raw = master ?: return false
        if ((b.hello != null) == on) return true
        return save(b.copy(hello = if (on) encode(raw) else null))
    }

    private fun save(next: Box): Boolean {
        if (!SecureStore.write(file, json.encodeToString(Box.serializer(), next).toByteArray(Charsets.UTF_8))) return false
        box = next
        present = true
        return true
    }

    private fun settle() {
        for (name in names) {
            val raw = (SecureStore.load(name) as? Stored.Data)?.bytes?.takeIf { it.size == KEY_BYTES } ?: continue
            if (store(name, raw)) keys[name] = raw
        }
    }

    @Synchronized
    fun release(): Boolean {
        if (!present) return true
        val raw = master ?: return false
        for (name in names) {
            when (val s = SecureStore.load(name)) {
                Stored.Busy -> return false
                is Stored.Data -> {
                    if (s.bytes.size == KEY_BYTES) continue
                    val plain = unlock(raw, name, s.bytes) ?: continue
                    if (!SecureStore.write(name, plain)) return false
                    keys[name] = plain
                }
                else -> Unit
            }
        }
        return true
    }

    @Synchronized
    fun relock() = settle()

    @Synchronized
    fun drop() {
        SecureStore.delete(file)
        box = null
        master = null
        present = false
    }

    fun wipe() {
        synchronized(this) {
            drop()
            keys.clear()
        }
        announce()
    }

    @Synchronized
    fun key(name: String): ByteArray? {
        keys[name]?.let { return it }
        val found = when (val s = SecureStore.load(name)) {
            Stored.Missing -> null
            Stored.Busy -> return null
            Stored.Damaged -> null.also { SecureStore.setAside(name) }
            is Stored.Data -> if (s.bytes.size == KEY_BYTES) s.bytes else {
                if (closed || (master == null && isSealed(s.bytes))) return null
                master?.let { unlock(it, name, s.bytes) }
            }
        }
        if (found == null && closed) return null
        val raw = found ?: LinkCrypto.randomBytes(KEY_BYTES).also { if (!store(name, it)) return null }
        keys[name] = raw
        return raw
    }

    @Synchronized
    fun clearOrphans() {
        if (present) return
        for (name in names) {
            if ((SecureStore.load(name) as? Stored.Data)?.let { isSealed(it.bytes) } == true) SecureStore.delete(name)
        }
    }

    @Synchronized
    fun forget(name: String) {
        SecureStore.delete(name)
        keys.remove(name)
    }

    private fun store(name: String, raw: ByteArray): Boolean = SecureStore.write(name, master?.let { lock(it, name, raw) } ?: raw)

    fun seal(name: String, plain: ByteArray): ByteArray? = key(name)?.let { lock(it, name, plain) }

    fun unseal(name: String, data: ByteArray): ByteArray? = key(name)?.let { unlock(it, name, data) }

    companion object {
        const val FILE = "guard.bin"
        const val CHATS = "cache.key"
        const val BLOBS = "blob.key"
        const val MEDIA = "media.key"
        const val AI = "ai.key"
        val KEY_FILES = listOf(CHATS, BLOBS, MEDIA, AI)
        private const val KEY_BYTES = 32
        private const val ROUNDS = 300_000
        private const val IV = 12
        private const val MASTER = "master"
        private val MAGIC = "SCG1".toByteArray()

        val shared: KeyGuard by lazy { KeyGuard() }

        private fun encode(b: ByteArray): String = Base64.getEncoder().encodeToString(b)

        private fun decode(s: String): ByteArray = runCatching { Base64.getDecoder().decode(s) }.getOrDefault(ByteArray(0))

        private fun derive(pin: String, salt: ByteArray, rounds: Int): ByteArray {
            val spec = PBEKeySpec(pin.toCharArray(), salt, rounds, KEY_BYTES * 8)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

        fun lock(key: ByteArray, label: String, plain: ByteArray): ByteArray {
            val iv = LinkCrypto.randomBytes(IV)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            c.updateAAD(MAGIC + label.toByteArray())
            return MAGIC + iv + c.doFinal(plain)
        }

        fun isSealed(data: ByteArray): Boolean = data.size > MAGIC.size + IV && data.copyOf(MAGIC.size).contentEquals(MAGIC)

        fun unlock(key: ByteArray, label: String, data: ByteArray): ByteArray? {
            if (!isSealed(data)) return null
            return runCatching {
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, MAGIC.size, IV))
                c.updateAAD(MAGIC + label.toByteArray())
                c.doFinal(data, MAGIC.size + IV, data.size - MAGIC.size - IV)
            }.getOrNull()
        }
    }
}
