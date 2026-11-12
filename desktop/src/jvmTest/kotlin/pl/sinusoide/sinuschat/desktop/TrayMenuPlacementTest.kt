package pl.sinusoide.sinuschat.desktop

import androidx.compose.ui.window.application
import pl.sinusoide.sinuschat.desktop.ui.SinusTheme
import pl.sinusoide.sinuschat.desktop.ui.TrayMenu
import pl.sinusoide.sinuschat.desktop.ui.TrayMenuItem
import java.awt.Point
import java.io.File
import kotlin.test.Test

class TrayMenuPlacementTest {
    @Test
    fun menuLandsAboveTaskbar() {
        val target = System.getenv("SINUSCHAT_TRAY_LIVE") ?: return
        Thread {
            Thread.sleep(2500)
            val gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
            val ins = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
            val lines = java.awt.Window.getWindows().filter { it.isVisible }.joinToString("") {
                "window=${it.bounds} screen=${gc.bounds} insets=$ins usableBottom=${gc.bounds.height - ins.bottom}\n"
            }
            File(target).writeText(lines.ifEmpty { "no window\n" })
            Runtime.getRuntime().halt(0)
        }.start()
        application(exitProcessOnExit = false) {
            SinusTheme {
                TrayMenu(
                    Point(1850, 1050), "Test", "#5288C1", null, "Połączono z: Pixel 8", true,
                    listOf(TrayMenuItem("ic_chat", "Otwórz SinusChat") {}, TrayMenuItem("ic_leave", "Zamknij", danger = true) {})
                ) {}
            }
        }
    }
}
