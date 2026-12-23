package pl.sinusoide.sinuschat.desktop.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import pl.sinusoide.sinuschat.link.GeoPoint
import java.util.Base64
import java.util.concurrent.TimeUnit

object PcLocation {

    sealed class Result {
        class Found(val point: GeoPoint, val meters: Int) : Result()
        object Denied : Result()
        object Failed : Result()
    }

    @Volatile var override: (suspend () -> Result)? = null

    private val isWindows = System.getProperty("os.name", "").startsWith("Windows")

    val available: Boolean get() = override != null || isWindows

    private const val WAIT_SECONDS = 40L

    private val SCRIPT = """
${'$'}ErrorActionPreference = 'Stop'
${'$'}geo = ${'$'}null
try {
    Add-Type -AssemblyName System.Runtime.WindowsRuntime
    ${'$'}asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { ${'$'}_.Name -eq 'AsTask' -and ${'$'}_.GetParameters().Count -eq 1 -and ${'$'}_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
    [Windows.Devices.Geolocation.Geolocator, Windows.Devices.Geolocation, ContentType = WindowsRuntime] | Out-Null
    ${'$'}geo = New-Object Windows.Devices.Geolocation.Geolocator
    ${'$'}geo.DesiredAccuracy = [Windows.Devices.Geolocation.PositionAccuracy]::High
    ${'$'}task = ${'$'}asTask.MakeGenericMethod([Windows.Devices.Geolocation.Geoposition]).Invoke(${'$'}null, @(${'$'}geo.GetGeopositionAsync()))
    if (-not ${'$'}task.Wait(30000)) { 'FAILED'; exit }
    ${'$'}c = ${'$'}task.Result.Coordinate
    ${'$'}n = [Globalization.CultureInfo]::InvariantCulture
    'FOUND ' + ${'$'}c.Point.Position.Latitude.ToString('F7', ${'$'}n) + ' ' + ${'$'}c.Point.Position.Longitude.ToString('F7', ${'$'}n) + ' ' + ${'$'}c.Accuracy.ToString('F0', ${'$'}n)
} catch {
    ${'$'}e = ${'$'}_.Exception
    ${'$'}denied = ${'$'}false
    while (${'$'}e) { if (${'$'}e -is [UnauthorizedAccessException] -or ${'$'}e.HResult -eq -2147024891) { ${'$'}denied = ${'$'}true }; ${'$'}e = ${'$'}e.InnerException }
    if (${'$'}geo -and ${'$'}geo.LocationStatus -eq 'Disabled') { ${'$'}denied = ${'$'}true }
    if (${'$'}denied) { 'DENIED' } else { 'FAILED' }
}
"""

    suspend fun find(): Result {
        override?.let { return it() }
        if (!isWindows) return Result.Failed
        return runInterruptible(Dispatchers.IO) { ask() }
    }

    private fun ask(): Result {
        val encoded = Base64.getEncoder().encodeToString(SCRIPT.toByteArray(Charsets.UTF_16LE))
        val p = try {
            ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
        } catch (_: Exception) {
            return Result.Failed
        }
        return try {
            if (p.waitFor(WAIT_SECONDS, TimeUnit.SECONDS)) read(p.inputStream.bufferedReader().readText()) else Result.Failed
        } finally {
            p.destroyForcibly()
        }
    }

    internal fun read(output: String): Result {
        val line = output.lineSequence().map { it.trim() }.lastOrNull { it.isNotEmpty() } ?: return Result.Failed
        if (line == "DENIED") return Result.Denied
        val parts = line.split(' ')
        if (parts.size != 4 || parts[0] != "FOUND") return Result.Failed
        val point = GeoPoint.of(parts[1].toDoubleOrNull() ?: return Result.Failed, parts[2].toDoubleOrNull() ?: return Result.Failed)
            ?: return Result.Failed
        return Result.Found(point, parts[3].toIntOrNull()?.coerceAtLeast(0) ?: return Result.Failed)
    }

    fun openSettings() {
        if (isWindows) runCatching { ProcessBuilder("explorer.exe", "ms-settings:privacy-location").start() }
    }
}
