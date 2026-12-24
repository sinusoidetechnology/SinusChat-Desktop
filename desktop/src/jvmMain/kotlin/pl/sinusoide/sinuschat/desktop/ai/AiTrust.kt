package pl.sinusoide.sinuschat.desktop.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import pl.sinusoide.sinuschat.desktop.SecureStore
import java.io.File
import java.security.MessageDigest

class AiTrust(
    private val read: () -> ByteArray? = { SecureStore.read(FILE) },
    private val write: (ByteArray) -> Unit = { SecureStore.write(FILE, it) }
) {

    @Serializable
    private data class Seen(val size: Long = 0L, val time: Long = 0L, val sha: String = "", val parts: Map<String, String> = emptyMap())

    private val json = Json { ignoreUnknownKeys = true }
    private val format = MapSerializer(String.serializer(), Seen.serializer())
    private val seen: MutableMap<String, Seen> by lazy {
        runCatching { read()?.let { json.decodeFromString(format, String(it, Charsets.UTF_8)) } }.getOrNull().orEmpty().toMutableMap()
    }

    private fun save() {
        runCatching { write(json.encodeToString(format, seen).toByteArray(Charsets.UTF_8)) }
    }

    @Synchronized
    fun remember(f: File, sha: String) {
        seen[f.name] = Seen(f.length(), f.lastModified(), sha.lowercase())
        save()
    }

    @Synchronized
    fun check(f: File, sha: String): Boolean {
        val s = seen[f.name]
        if (s != null && s.size == f.length() && s.time == f.lastModified() && s.sha.equals(sha, ignoreCase = true)) return true
        if (!sha256(f).equals(sha, ignoreCase = true)) return false
        remember(f, sha)
        return true
    }

    @Synchronized
    fun rememberFolder(dir: File) {
        seen[dir.name] = Seen(parts = programs(dir))
        save()
    }

    @Synchronized
    fun checkFolder(dir: File): Boolean {
        val known = seen[dir.name]?.parts
        if (known.isNullOrEmpty()) {
            rememberFolder(dir)
            return true
        }
        return programs(dir) == known
    }

    private fun programs(dir: File): Map<String, String> = dir.walkTopDown()
        .filter { it.isFile && it.extension.lowercase() in PROGRAMS }
        .associate { it.relativeTo(dir).invariantSeparatorsPath to sha256(it).orEmpty() }

    companion object {
        const val FILE = "ai.files"
        private val PROGRAMS = setOf("exe", "dll", "so", "dylib")

        fun sha256(file: File, stop: () -> Boolean = { false }): String? = runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(1 shl 20)
                while (true) {
                    if (stop()) return null
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
