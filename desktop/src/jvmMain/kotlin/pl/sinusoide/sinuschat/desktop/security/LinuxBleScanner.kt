package pl.sinusoide.sinuschat.desktop.security

import pl.sinusoide.sinuschat.link.LinkProximity
import java.io.File

class LinuxBleScanner(private val command: List<String> = listOf(find() ?: "bluetoothctl")) : BleScanner {

    @Volatile private var process: Process? = null

    class Parser(private val companyId: Int = LinkProximity.COMPANY_ID) {

        private class Device {
            var rssi: Int? = null
            var key: Int? = null
            var data: ByteArray? = null
        }

        private val devices = HashMap<String, Device>()
        private var capture: Pair<String, ByteArrayBuilder>? = null

        private class ByteArrayBuilder {
            val out = java.io.ByteArrayOutputStream()
        }

        fun feed(raw: String): List<BleScanner.Event> {
            val line = ANSI.replace(raw, "").replace("\r", "")
            val out = ArrayList<BleScanner.Event>()
            val hex = HEX_LINE.matchEntire(line)
            val cap = capture
            if (cap != null && hex != null) {
                hex.groupValues[1].trim().split(Regex("\\s+")).forEach { cap.second.out.write(it.toInt(16)) }
                return out
            }
            if (cap != null) {
                capture = null
                val dev = devices.getOrPut(cap.first) { Device() }
                dev.data = cap.second.out.toByteArray()
                emit(dev, out)
            }
            when {
                line.contains("No default controller available") -> out += BleScanner.Event.Failed(ProximityStatus.BLUETOOTH_OFF)
                line.contains("org.bluez.Error.NotReady") || line.contains("Powered: no") ->
                    out += BleScanner.Event.Failed(ProximityStatus.BLUETOOTH_OFF)
                line.contains("org.bluez.Error") && line.contains("discovery", true) ->
                    out += BleScanner.Event.Failed(ProximityStatus.UNSUPPORTED)
                line.contains("Discovery started") || line.contains("Discovering: yes") -> out += BleScanner.Event.Started
            }
            val m = DEVICE.find(line) ?: return out
            val addr = m.groupValues[1].uppercase()
            val rest = m.groupValues[2]
            if (line.contains("[DEL]")) { devices.remove(addr); return out }
            val dev = devices.getOrPut(addr) { Device() }
            RSSI.find(rest)?.let { r ->
                val value = r.groupValues[2].ifEmpty { r.groupValues[1] }
                dev.rssi = value.toIntOrNull() ?: value.removePrefix("0x").toLongOrNull(16)?.toInt()
                emit(dev, out)
            }
            KEY.find(rest)?.let { k ->
                dev.key = k.groupValues[1].removePrefix("0x").toIntOrNull(16)
                if (dev.key != companyId) dev.data = null
            }
            if (VALUE.containsMatchIn(rest)) capture = addr to ByteArrayBuilder()
            return out
        }

        private fun emit(dev: Device, out: MutableList<BleScanner.Event>) {
            val rssi = dev.rssi ?: return
            val data = dev.data ?: return
            if (dev.key != companyId || rssi >= 0 || rssi < -127) return
            out += BleScanner.Event.Seen(rssi, data)
        }

        private companion object {
            val ANSI = Regex("\u001B\\[[0-9;?]*[A-Za-z]|\u0001|\u0002")
            val HEX_LINE = Regex("^\\s+((?:[0-9a-fA-F]{2} ){1,16}).*$")
            val DEVICE = Regex("\\[(?:NEW|CHG|DEL)\\]\\s+Device\\s+([0-9A-Fa-f:]{17})\\s*(.*)")
            val RSSI = Regex("RSSI:\\s*(-?\\w+)(?:\\s*\\((-?\\d+)\\))?")
            val KEY = Regex("ManufacturerData[ .]Key:\\s*(0x[0-9a-fA-F]+)")
            val VALUE = Regex("ManufacturerData[ .]Value:\\s*$")
        }
    }

    override fun start(onEvent: (BleScanner.Event) -> Unit) {
        val p = runCatching {
            ProcessBuilder(command).redirectErrorStream(true).also { it.environment()["NO_COLOR"] = "1" }.start()
        }.getOrNull()
        if (p == null) {
            onEvent(BleScanner.Event.Failed(ProximityStatus.UNSUPPORTED))
            return
        }
        process = p
        runCatching {
            p.outputStream.bufferedWriter().apply {
                write("menu scan\ntransport le\nduplicate-data on\nback\nscan on\n")
                flush()
            }
        }
        Thread({
            var failed = false
            val parser = Parser()
            runCatching {
                p.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        for (e in parser.feed(line)) {
                            if (e is BleScanner.Event.Failed) {
                                if (failed) continue
                                failed = true
                            }
                            onEvent(e)
                        }
                    }
                }
            }
            if (!failed && process === p) onEvent(BleScanner.Event.Failed(ProximityStatus.UNSUPPORTED))
        }, "sinuschat-ble").apply { isDaemon = true }.start()
    }

    override fun stop() {
        val p = process ?: return
        process = null
        runCatching {
            p.outputStream.bufferedWriter().apply { write("scan off\nquit\n"); flush() }
        }
        runCatching { p.outputStream.close() }
        runCatching { if (!p.waitFor(1, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly() }
    }

    companion object {
        fun find(): String? = listOf("/usr/bin/bluetoothctl", "/bin/bluetoothctl", "/usr/local/bin/bluetoothctl")
            .firstOrNull { File(it).canExecute() }

        fun available(): Boolean = find() != null
    }
}
