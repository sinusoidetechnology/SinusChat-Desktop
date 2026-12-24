package pl.sinusoide.sinuschat.desktop

import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.Win32Exception
import pl.sinusoide.sinuschat.desktop.system.KeyVault
import pl.sinusoide.sinuschat.desktop.system.Platform
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object SecureStore {

    sealed interface Stored {
        data object Missing : Stored
        data object Busy : Stored
        data object Damaged : Stored
        class Data(val bytes: ByteArray) : Stored
    }

    private const val TRIES = 5
    private const val PAUSE_MS = 40L
    private const val ASIDE = ".bad"
    private val badData = setOf(13, 0x80090005.toInt(), 0x8009000B.toInt())
    private val entropy = "pl.sinusoide.sinuschat.desktop".toByteArray()

    val dir: File by lazy {
        Platform.dataDir().apply { mkdirs() }.also { KeyVault.dir = it }
    }

    private val windows: Boolean get() = Platform.isWindows

    fun protect(data: ByteArray): ByteArray =
        if (windows) Crypt32Util.cryptProtectData(data, entropy, 0, "SinusChat", null)
        else KeyVault.also { dir }.encrypt(data)

    fun unprotect(data: ByteArray): ByteArray =
        if (windows) Crypt32Util.cryptUnprotectData(data, entropy, 0, null)
        else KeyVault.also { dir }.decrypt(data)

    @Synchronized
    fun write(name: String, data: ByteArray): Boolean {
        val tmp = File(dir, "$name.tmp")
        return try {
            val sealed = protect(data)
            FileOutputStream(tmp).use {
                it.write(sealed)
                it.fd.sync()
            }
            replace(tmp, File(dir, name))
            true
        } catch (_: Exception) {
            tmp.delete()
            false
        }
    }

    fun load(name: String): Stored {
        val f = File(dir, name)
        repeat(TRIES) { turn ->
            if (Files.notExists(f.toPath())) return Stored.Missing
            val raw = try {
                f.readBytes()
            } catch (_: IOException) {
                null
            }
            if (raw != null) return open(raw)
            if (turn < TRIES - 1) Thread.sleep(PAUSE_MS)
        }
        return Stored.Busy
    }

    private fun open(raw: ByteArray): Stored = try {
        Stored.Data(unprotect(raw))
    } catch (_: KeyVault.Away) {
        Stored.Busy
    } catch (e: Win32Exception) {
        if (e.errorCode in badData || e.hr?.toInt() in badData) Stored.Damaged else Stored.Busy
    } catch (_: Exception) {
        Stored.Damaged
    }

    fun read(name: String): ByteArray? = (load(name) as? Stored.Data)?.bytes

    @Synchronized
    fun setAside(name: String) {
        runCatching { replace(File(dir, name), File(dir, name + ASIDE)) }
    }

    @Synchronized
    fun delete(name: String): Boolean {
        File(dir, "$name.tmp").delete()
        val f = File(dir, name)
        repeat(TRIES) { turn ->
            if (f.delete() || Files.notExists(f.toPath())) return true
            if (turn < TRIES - 1) Thread.sleep(PAUSE_MS)
        }
        return false
    }

    fun replace(from: File, to: File) {
        var failure: IOException? = null
        repeat(TRIES) { turn ->
            try {
                Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE)
                return
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
                return
            } catch (e: IOException) {
                failure = e
                if (turn < TRIES - 1) Thread.sleep(PAUSE_MS)
            }
        }
        throw failure ?: IOException("replace")
    }
}
