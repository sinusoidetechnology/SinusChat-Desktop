package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.security.BleScanner
import pl.sinusoide.sinuschat.desktop.security.LinuxBleScanner
import pl.sinusoide.sinuschat.desktop.security.ProximityStatus
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LinuxBleParserTest {

    private fun run(vararg lines: String): List<BleScanner.Event> {
        val p = LinuxBleScanner.Parser(0xFFFF)
        return lines.flatMap { p.feed(it) }
    }

    @Test
    fun newFormat() {
        val ev = run(
            "Discovery started",
            "[CHG] Controller 00:1A:7D:DA:71:13 Discovering: yes",
            "[NEW] Device 5A:11:22:33:44:55 5A-11-22-33-44-55",
            "\u001B[0;93m[CHG]\u001B[0m Device 5A:11:22:33:44:55 RSSI: 0xffffffc4 (-60)",
            "[CHG] Device 5A:11:22:33:44:55 ManufacturerData.Key: 0xffff (65535)",
            "[CHG] Device 5A:11:22:33:44:55 ManufacturerData.Value:",
            "  02 a1 b2 c3 d4 e5 f6 07 18 29 3a              ...........",
            "[CHG] Device 5A:11:22:33:44:55 RSSI: 0xffffffba (-70)"
        )
        val seen = ev.filterIsInstance<BleScanner.Event.Seen>()
        assertTrue(ev.first() is BleScanner.Event.Started)
        assertEquals(listOf(-60, -70), seen.map { it.rssi })
        assertContentEquals(byteArrayOf(2, 0xa1.toByte(), 0xb2.toByte(), 0xc3.toByte(), 0xd4.toByte(), 0xe5.toByte(),
            0xf6.toByte(), 7, 0x18, 0x29, 0x3a), seen.last().data)
    }

    @Test
    fun oldFormatAndOtherCompanies() {
        val ev = run(
            "[CHG] Device 11:22:33:44:55:66 ManufacturerData Key: 0x004c",
            "[CHG] Device 11:22:33:44:55:66 ManufacturerData Value:",
            "  10 05 01 18 4c 2a 7e                             ....L*~",
            "[CHG] Device 11:22:33:44:55:66 RSSI: -50",
            "[CHG] Device 22:22:33:44:55:66 ManufacturerData Key: 0xffff",
            "[CHG] Device 22:22:33:44:55:66 ManufacturerData Value:",
            "  02 01 02 03 04 05 06 07 08 09 0a 0b 0c 0d 0e 0f  ................",
            "  10                                               .",
            "[CHG] Device 22:22:33:44:55:66 RSSI: -55"
        )
        val seen = ev.filterIsInstance<BleScanner.Event.Seen>()
        assertEquals(1, seen.size)
        assertEquals(-55, seen[0].rssi)
        assertEquals(17, seen[0].data.size)
    }

    @Test
    fun bluetoothOff() {
        val ev = run("Failed to start discovery: org.bluez.Error.NotReady")
        assertEquals(BleScanner.Event.Failed(ProximityStatus.BLUETOOTH_OFF), ev.single())
        assertEquals(BleScanner.Event.Failed(ProximityStatus.BLUETOOTH_OFF), run("No default controller available").single())
    }
}
