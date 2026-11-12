package pl.sinusoide.sinuschat.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import pl.sinusoide.sinuschat.desktop.ui.SinusColors
import pl.sinusoide.sinuschat.desktop.ui.SinusTheme
import pl.sinusoide.sinuschat.desktop.ui.Themes
import pl.sinusoide.sinuschat.desktop.ui.TrayMenuContent
import pl.sinusoide.sinuschat.desktop.ui.TrayMenuItem
import java.io.File
import kotlin.test.Test

class TrayMenuPreviewTest {
    @Test
    fun renderTrayMenu() {
        if (System.getenv("SINUSCHAT_INSTALLER_ART") == null) return
        val out = File("build/preview").apply { mkdirs() }
        val items = listOf(
            TrayMenuItem("ic_chat", "Otwórz SinusChat") {},
            TrayMenuItem("ic_notifications_off", "Wycisz na 1 godzinę") {},
            TrayMenuItem("ic_lock", "Zablokuj teraz") {},
            TrayMenuItem("ic_settings", "Ustawienia") {},
            TrayMenuItem("ic_leave", "Zamknij SinusChat", danger = true) {}
        )
        for ((name, p) in listOf("dark" to Themes.dark, "light" to Themes.light)) {
            SinusColors.palette = p
            val scene = ImageComposeScene(300, 370, Density(1f)) {
                SinusTheme { TrayMenuContent("Błażej Stosio", "#5288C1", null, "Połączono z: Pixel 8", true, items) {} }
            }
            try {
                scene.render(0)
                scene.render(500_000_000).encodeToData(EncodedImageFormat.PNG)?.bytes?.let { File(out, "tray-menu-$name.png").writeBytes(it) }
            } finally { scene.close() }
        }
        SinusColors.palette = Themes.dark
    }
}
