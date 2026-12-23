package pl.sinusoide.sinuschat.desktop.i18n

class ShareStrings(
    val camera: String,
    val shoot: String,
    val starting: String,
    val cameraFailed: String,
    val device: String,
    val deviceNote: String,
    val searching: String,
    val denied: String,
    val openSettings: String,
    val notFound: String,
    val accuracy: String,
    val field: String,
    val example: String,
    val bad: String,
    val openMap: String,
    val updatePhone: String
) {

    companion object {
        val PL = ShareStrings(
            camera = "Aparat",
            shoot = "Zrób zdjęcie",
            starting = "Włączanie kamery…",
            cameraFailed = "Nie można włączyć kamery. Sprawdź, czy jest podłączona i czy nie używa jej inna aplikacja.",
            device = "Pobierz z urządzenia",
            deviceNote = "Położenie ustala Windows, może przy tym zapytać serwer Microsoftu",
            searching = "Ustalanie położenia…",
            denied = "Windows nie pozwala aplikacjom na dostęp do lokalizacji",
            openSettings = "Otwórz ustawienia Windows",
            notFound = "Nie udało się ustalić położenia",
            accuracy = "Dokładność około %s",
            field = "Współrzędne",
            example = "Na przykład 52.2297, 21.0122",
            bad = "To nie wygląda na współrzędne",
            openMap = "Kliknij, aby otworzyć mapę",
            updatePhone = "Zaktualizuj SinusChat w telefonie, aby wysyłać lokalizację"
        )

        val EN = ShareStrings(
            camera = "Camera",
            shoot = "Take a photo",
            starting = "Turning on the camera…",
            cameraFailed = "Can’t turn on the camera. Check that it’s connected and not used by another app.",
            device = "Get from this device",
            deviceNote = "Windows finds the location and may ask a Microsoft server",
            searching = "Finding your location…",
            denied = "Windows doesn’t let apps use your location",
            openSettings = "Open Windows settings",
            notFound = "Couldn’t find your location",
            accuracy = "Accurate to about %s",
            field = "Coordinates",
            example = "For example 52.2297, 21.0122",
            bad = "This doesn’t look like coordinates",
            openMap = "Click to open the map",
            updatePhone = "Update SinusChat on your phone to send your location"
        )

        val CS = ShareStrings(
            camera = "Fotoaparát",
            shoot = "Vyfotit",
            starting = "Zapínání kamery…",
            cameraFailed = "Kameru nelze zapnout. Zkontrolujte, zda je připojená a nepoužívá ji jiná aplikace.",
            device = "Zjistit ze zařízení",
            deviceNote = "Polohu zjišťuje Windows a může se zeptat serveru Microsoftu",
            searching = "Zjišťování polohy…",
            denied = "Windows nedovoluje aplikacím přístup k poloze",
            openSettings = "Otevřít nastavení Windows",
            notFound = "Polohu se nepodařilo zjistit",
            accuracy = "Přesnost asi %s",
            field = "Souřadnice",
            example = "Například 52.2297, 21.0122",
            bad = "Tohle nevypadá jako souřadnice",
            openMap = "Kliknutím otevřete mapu",
            updatePhone = "Pro odesílání polohy aktualizujte SinusChat v telefonu"
        )

        val UK = ShareStrings(
            camera = "Камера",
            shoot = "Зробити фото",
            starting = "Увімкнення камери…",
            cameraFailed = "Не вдалося ввімкнути камеру. Перевірте, чи вона під’єднана і чи не використовує її інша програма.",
            device = "Взяти з пристрою",
            deviceNote = "Місце визначає Windows і може запитати сервер Microsoft",
            searching = "Визначення місця…",
            denied = "Windows не дозволяє програмам доступ до геопозиції",
            openSettings = "Відкрити налаштування Windows",
            notFound = "Не вдалося визначити місце",
            accuracy = "Точність близько %s",
            field = "Координати",
            example = "Наприклад, 52.2297, 21.0122",
            bad = "Це не схоже на координати",
            openMap = "Натисніть, щоб відкрити карту",
            updatePhone = "Оновіть SinusChat у телефоні, щоб надсилати місцезнаходження"
        )

        val DE = ShareStrings(
            camera = "Kamera",
            shoot = "Foto aufnehmen",
            starting = "Kamera wird eingeschaltet…",
            cameraFailed = "Die Kamera lässt sich nicht einschalten. Prüfe, ob sie angeschlossen ist und keine andere App sie nutzt.",
            device = "Vom Gerät abrufen",
            deviceNote = "Windows ermittelt den Standort und fragt dabei eventuell einen Microsoft-Server",
            searching = "Standort wird ermittelt…",
            denied = "Windows erlaubt Apps keinen Zugriff auf den Standort",
            openSettings = "Windows-Einstellungen öffnen",
            notFound = "Der Standort konnte nicht ermittelt werden",
            accuracy = "Genauigkeit etwa %s",
            field = "Koordinaten",
            example = "Zum Beispiel 52.2297, 21.0122",
            bad = "Das sieht nicht wie Koordinaten aus",
            openMap = "Klicken, um die Karte zu öffnen",
            updatePhone = "Aktualisiere SinusChat auf dem Handy, um den Standort zu senden"
        )

        val ZH = ShareStrings(
            camera = "相機",
            shoot = "拍照",
            starting = "正在開啟相機…",
            cameraFailed = "無法開啟相機。請確認已連接，且沒有其他應用程式正在使用。",
            device = "從裝置取得",
            deviceNote = "由 Windows 判斷位置，過程中可能會詢問 Microsoft 伺服器",
            searching = "正在判斷位置…",
            denied = "Windows 不允許應用程式使用位置資訊",
            openSettings = "開啟 Windows 設定",
            notFound = "無法判斷位置",
            accuracy = "誤差約 %s",
            field = "座標",
            example = "例如 52.2297, 21.0122",
            bad = "這看起來不像座標",
            openMap = "點一下開啟地圖",
            updatePhone = "請更新手機上的 SinusChat，才能傳送位置"
        )

        fun of(chat: ChatStrings): ShareStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
