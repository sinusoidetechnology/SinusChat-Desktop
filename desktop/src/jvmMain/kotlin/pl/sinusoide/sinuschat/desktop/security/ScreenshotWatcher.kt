package pl.sinusoide.sinuschat.desktop.security

import java.io.File
import java.nio.file.FileSystems
import java.nio.file.Path
import java.nio.file.StandardWatchEventKinds
import java.nio.file.WatchKey
import java.nio.file.WatchService
import java.util.concurrent.TimeUnit

object ScreenshotWatcher {

    private val os = System.getProperty("os.name").orEmpty().lowercase()
    private val home = File(System.getProperty("user.home").orEmpty())

    private val prefixes = listOf(
        "screenshot", "screen shot", "zrzut ekranu", "zrzut", "bildschirmfoto", "snímek obrazovky",
        "знімок екрана", "снимок экрана", "螢幕截圖", "截圖", "屏幕截图", "capture d", "schermata",
        "captura de pantalla", "spectacle", "flameshot", "scrot", "grim", "shot-", "ksnip"
    )
    private val images = setOf("png", "jpg", "jpeg", "webp", "heic", "bmp", "gif", "mp4", "mov", "webm", "mkv")

    @Volatile var sink: ((String) -> Unit)? = null
    @Volatile private var conv: String? = null
    @Volatile private var lastAt = 0L
    private var thread: Thread? = null
    private var service: WatchService? = null
    private val dedicated = HashSet<Path>()

    @Synchronized
    fun watch(conversation: String) {
        conv = conversation
        if (thread == null) start()
    }

    @Synchronized
    fun unwatch(conversation: String) {
        if (conv == conversation) conv = null
    }

    fun report() {
        val c = conv ?: return
        val now = System.currentTimeMillis()
        if (now - lastAt < 4000) return
        lastAt = now
        runCatching { sink?.invoke(c) }
    }

    private fun xdgPictures(): File? {
        val cfg = File(System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() } ?: "${home.path}/.config", "user-dirs.dirs")
        val line = runCatching { cfg.readLines() }.getOrNull()?.firstOrNull { it.startsWith("XDG_PICTURES_DIR=") } ?: return null
        val raw = line.substringAfter('=').trim().trim('"').replace("\$HOME", home.path)
        return File(raw).takeIf { it.isDirectory }
    }

    private fun macLocation(): File? = runCatching {
        val p = ProcessBuilder("defaults", "read", "com.apple.screencapture", "location").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText().trim()
        if (!p.waitFor(3, TimeUnit.SECONDS) || p.exitValue() != 0) null
        else File(out.replaceFirst(Regex("^~"), home.path)).takeIf { it.isDirectory }
    }.getOrNull()

    private fun folders(): Pair<List<File>, List<File>> {
        val special = ArrayList<File>()
        val general = ArrayList<File>()
        when {
            os.contains("mac") -> {
                macLocation()?.let { general += it }
                general += File(home, "Desktop")
                special += File(home, "Pictures/Screenshots")
            }
            os.contains("win") -> {
                special += File(home, "Pictures/Screenshots")
                special += File(home, "OneDrive/Pictures/Screenshots")
                special += File(home, "OneDrive/Obrazy/Zrzuty ekranu")
                special += File(home, "Videos/Captures")
            }
            else -> {
                val pics = xdgPictures() ?: File(home, "Pictures")
                special += File(pics, "Screenshots")
                special += File(pics, "Zrzuty ekranu")
                special += File(home, "Pictures/Screenshots")
                special += File(home, "Videos/Screencasts")
                general += pics
                general += File(home, "Pictures")
                general += File(home, "Desktop")
            }
        }
        fun clean(l: List<File>) = l.filter { it.isDirectory }.map { it.canonicalFile }.distinct()
        val s = clean(special)
        return s to clean(general).filter { it !in s }
    }

    private fun start() {
        val (special, general) = folders()
        if (special.isEmpty() && general.isEmpty()) return
        val ws = runCatching { FileSystems.getDefault().newWatchService() }.getOrNull() ?: return
        val keys = HashMap<WatchKey, Path>()
        for (dir in special + general) {
            val path = dir.toPath()
            runCatching {
                keys[path.register(ws, StandardWatchEventKinds.ENTRY_CREATE)] = path
                if (dir in special) dedicated.add(path)
            }
        }
        if (keys.isEmpty()) {
            runCatching { ws.close() }
            return
        }
        service = ws
        thread = Thread({
            while (true) {
                val key = runCatching { ws.take() }.getOrNull() ?: break
                val dir = keys[key]
                for (ev in key.pollEvents()) {
                    val name = (ev.context() as? Path)?.fileName?.toString() ?: continue
                    if (dir != null && matches(dir, name)) report()
                }
                if (!key.reset()) keys.remove(key)
                if (keys.isEmpty()) break
            }
        }, "screenshot-watch").apply { isDaemon = true; start() }
    }

    internal fun matches(dir: Path, name: String): Boolean = looksLike(name, dir in dedicated)

    internal fun looksLike(name: String, dedicatedFolder: Boolean): Boolean {
        val lower = name.lowercase()
        if (lower.startsWith(".")) return false
        val ext = lower.substringAfterLast('.', "")
        if (ext !in images) return false
        if (dedicatedFolder) return true
        return prefixes.any { lower.startsWith(it) }
    }
}
