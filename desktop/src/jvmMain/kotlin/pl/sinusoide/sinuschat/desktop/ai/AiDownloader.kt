package pl.sinusoide.sinuschat.desktop.ai

import pl.sinusoide.sinuschat.desktop.AppVersion
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipInputStream

class AiDownloader(private val userAgent: String = "SinusChat-Desktop/" + AppVersion.name) {

    sealed class Outcome {
        object Done : Outcome()
        object Cancelled : Outcome()
        object BadFile : Outcome()
        object NoSpace : Outcome()
        class Failed(val reason: String) : Outcome()
    }

    @Volatile private var cancelled = false
    @Volatile private var active: HttpURLConnection? = null

    fun cancel() {
        cancelled = true
        runCatching { active?.disconnect() }
    }

    fun fetch(file: AiFile, target: File, onProgress: (Long, Long) -> Unit, onVerify: () -> Unit, url: String = file.url): Outcome {
        cancelled = false
        if (target.isFile && target.length() == file.size) return Outcome.Done
        val part = File(target.parentFile, target.name + ".part")
        target.parentFile.mkdirs()
        if (part.isFile && part.length() > file.size) part.delete()
        val have = if (part.isFile) part.length() else 0L
        if (target.parentFile.usableSpace < file.size - have + SPACE_MARGIN) return Outcome.NoSpace
        var attempt = 0
        while (true) {
            val result = runCatching { transfer(file, part, url, onProgress) }
            if (cancelled) return Outcome.Cancelled
            val error = result.exceptionOrNull()
            if (error == null && part.length() == file.size) break
            if (error is BadStatus && error.code in 400..499 && error.code != 416) return Outcome.Failed("HTTP ${error.code}")
            if (error is BadStatus && error.code == 416) part.delete()
            attempt++
            if (attempt >= RETRIES) return Outcome.Failed(error?.message ?: "size")
            Thread.sleep(minOf(2_000L * attempt, 10_000L))
            if (cancelled) return Outcome.Cancelled
        }
        onVerify()
        val sum = sha256(part) ?: return if (cancelled) Outcome.Cancelled else Outcome.Failed("read")
        if (!sum.equals(file.sha256, ignoreCase = true)) {
            part.delete()
            return Outcome.BadFile
        }
        target.delete()
        if (!part.renameTo(target)) return Outcome.Failed("rename")
        return Outcome.Done
    }

    private class BadStatus(val code: Int) : Exception("HTTP $code")

    private fun transfer(file: AiFile, part: File, url: String, onProgress: (Long, Long) -> Unit) {
        val start = if (part.isFile) part.length() else 0L
        if (start >= file.size) return
        val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            if (start > 0) setRequestProperty("Range", "bytes=$start-")
        }
        active = conn
        try {
            val code = conn.responseCode
            val resume = code == 206
            if (code != 200 && code != 206) throw BadStatus(code)
            RandomAccessFile(part, "rw").use { out ->
                var done = if (resume) start else 0L
                if (!resume) out.setLength(0)
                out.seek(done)
                val buf = ByteArray(1 shl 16)
                var lastReport = 0L
                conn.inputStream.use { input ->
                    while (!cancelled) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val now = System.nanoTime()
                        if (now - lastReport > 200_000_000L) {
                            lastReport = now
                            onProgress(done, file.size)
                        }
                    }
                }
                onProgress(done, file.size)
            }
        } finally {
            active = null
            runCatching { conn.disconnect() }
        }
    }

    private fun sha256(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(1 shl 20).use { input ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                if (cancelled) return null
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    companion object {
        private const val RETRIES = 6
        private const val SPACE_MARGIN = 512L * 1024 * 1024

        fun unzip(zip: File, into: File): Boolean = runCatching {
            val tmp = File(into.parentFile, into.name + ".tmp")
            tmp.deleteRecursively()
            tmp.mkdirs()
            val root = tmp.canonicalFile
            ZipInputStream(zip.inputStream().buffered()).use { zin ->
                while (true) {
                    val entry = zin.nextEntry ?: break
                    val out = File(tmp, entry.name).canonicalFile
                    if (!out.path.startsWith(root.path + File.separator)) error("zip path")
                    if (entry.isDirectory) out.mkdirs()
                    else {
                        out.parentFile.mkdirs()
                        out.outputStream().use { zin.copyTo(it) }
                    }
                }
            }
            into.deleteRecursively()
            tmp.renameTo(into)
        }.getOrDefault(false)
    }
}
