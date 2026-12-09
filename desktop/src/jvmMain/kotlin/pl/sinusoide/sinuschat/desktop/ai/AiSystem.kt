package pl.sinusoide.sinuschat.desktop.ai

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import pl.sinusoide.sinuschat.desktop.system.AppMode
import pl.sinusoide.sinuschat.desktop.system.Platform
import java.io.File

object AiSystem {

    enum class Fit { GREEN, YELLOW, RED }

    fun dir(): File {
        val base = when {
            AppMode.portable || System.getProperty("sinuschat.dir") != null -> Platform.dataDir()
            Platform.isWindows -> File(System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() } ?: Platform.dataDir().path, "SinusChat")
            else -> Platform.dataDir()
        }
        return File(base, "ai").apply { mkdirs() }
    }

    fun modelFile(model: AiModel): File = File(dir(), model.file.name)

    fun engineDir(build: AiEngineBuild): File = File(dir(), "engine-" + build.build)

    fun totalRamBytes(): Long = runCatching {
        when {
            Platform.isWindows -> WinBase.MEMORYSTATUSEX().let { if (Kernel32.INSTANCE.GlobalMemoryStatusEx(it)) it.ullTotalPhys.toLong() else 0L }
            Platform.isLinux -> File("/proc/meminfo").readLines().firstOrNull { it.startsWith("MemTotal:") }
                ?.filter { it.isDigit() }?.toLongOrNull()?.times(1024L) ?: 0L
            Platform.isMac -> Platform.run("sysctl", "-n", "hw.memsize")?.second?.trim()?.toLongOrNull() ?: 0L
            else -> 0L
        }
    }.getOrDefault(0L)

    fun totalRamGb(): Int {
        val bytes = totalRamBytes()
        return if (bytes <= 0L) 0 else Math.round(bytes / 1_073_741_824.0).toInt()
    }

    fun fit(model: AiModel, ramGb: Int = totalRamGb()): Fit = when {
        ramGb <= 0 -> Fit.YELLOW
        ramGb >= model.ramGreenGb -> Fit.GREEN
        ramGb >= model.ramYellowGb -> Fit.YELLOW
        else -> Fit.RED
    }

    fun freeSpace(): Long = runCatching { dir().usableSpace }.getOrDefault(Long.MAX_VALUE)
}
