package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.security.ScreenshotWatcher
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScreenshotWatcherTest {

    @Test
    fun recognizesScreenshotsOutsideDedicatedFolders() {
        assertTrue(ScreenshotWatcher.looksLike("Screenshot 2026-12-09 at 14.02.11.png", false))
        assertTrue(ScreenshotWatcher.looksLike("Zrzut ekranu 2026-12-09 140211.png", false))
        assertTrue(ScreenshotWatcher.looksLike("Bildschirmfoto vom 2026-12-09.png", false))
        assertTrue(ScreenshotWatcher.looksLike("Screen Recording 2026-12-09.mov".replace("Screen Recording", "Screenshot"), false))
        assertFalse(ScreenshotWatcher.looksLike("wakacje.jpg", false))
        assertFalse(ScreenshotWatcher.looksLike("Screenshot notes.txt", false))
        assertFalse(ScreenshotWatcher.looksLike(".Screenshot 2026.png", false))
    }

    @Test
    fun acceptsAnyImageInDedicatedFolder() {
        assertTrue(ScreenshotWatcher.looksLike("2026-12-09_14-02.png", true))
        assertFalse(ScreenshotWatcher.looksLike("2026-12-09_14-02.png.part", true))
    }
}
