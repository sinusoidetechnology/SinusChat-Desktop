package pl.sinusoide.sinuschat.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.application
import kotlinx.coroutines.delay
import pl.sinusoide.sinuschat.desktop.ui.AppTray
import pl.sinusoide.sinuschat.desktop.ui.NotificationPopups
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue

class NotificationPopupLiveTest {

    @Test
    fun popupsShowAndShot() {
        if (System.getenv("SINUSCHAT_POPUP_LIVE") == null) return
        val tray = AppTray()
        var shot = false
        application(exitProcessOnExit = false) {
            NotificationPopups(tray, appIcon(), pl.sinusoide.sinuschat.desktop.ui.PopupLabels("Zamknij", "Odpowiedz", "Napisz odpowiedź", "Wyślij"), { _, _ -> }) {}
            LaunchedEffect(Unit) {
                tray.notify("Anna", "Cześć! Widzimy się jutro o 18?", "c1", silent = true, reply = true)
                delay(400)
                tray.notify("Rodzina", "Tata: Zdjęcie", "g_1", silent = true)
                delay(1200)
                val area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
                val r = java.awt.Rectangle(area.x + area.width - 420, area.y + area.height - 260, 420, 260)
                val img = java.awt.Robot().createScreenCapture(r)
                File("build/preview").mkdirs()
                ImageIO.write(img, "png", File("build/preview/popup.png"))
                shot = true
                exitApplication()
            }
        }
        assertTrue(shot)
    }
}
