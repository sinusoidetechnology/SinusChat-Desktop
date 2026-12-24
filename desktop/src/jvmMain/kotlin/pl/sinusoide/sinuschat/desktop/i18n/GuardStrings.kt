package pl.sinusoide.sinuschat.desktop.i18n

class GuardStrings(
    val title: String,
    val desc: String,
    val retry: String,
    val reset: String,
    val resetTitle: String,
    val resetDesc: String,
    val resetAction: String,
    val saveFailed: String,
    val offFailed: String,
    val helloFailed: String,
    val secretCopied: String,
    val startFailed: String
) {
    companion object {
        val PL = GuardStrings(
            title = "Nie można odczytać blokady",
            desc = "SinusChat nie może odczytać pliku z kodem PIN, dlatego pozostaje zablokowany. Spróbuj ponownie. Jeśli to nie pomoże, wyczyść dane na tym komputerze i połącz telefon jeszcze raz. Rozmowy w telefonie zostaną.",
            retry = "Spróbuj ponownie",
            reset = "Wyczyść dane i połącz od nowa",
            resetTitle = "Wyczyścić dane na tym komputerze?",
            resetDesc = "Z tego komputera znikną zapisane rozmowy, pliki i połączenie z telefonem. W telefonie nic się nie zmieni.",
            resetAction = "Wyczyść",
            saveFailed = "Nie udało się zapisać kodu. Spróbuj ponownie.",
            offFailed = "Nie udało się wyłączyć blokady. Spróbuj ponownie.",
            helloFailed = "Nie udało się włączyć Windows Hello. Spróbuj ponownie.",
            secretCopied = "Skopiowano. Za minutę zniknie ze schowka.",
            startFailed = "SinusChat nie może teraz odczytać swoich danych, bo systemowy magazyn haseł nie odpowiada. Odblokuj go albo uruchom komputer ponownie, a potem włącz SinusChat jeszcze raz."
        )

        val EN = GuardStrings(
            title = "The lock can't be read",
            desc = "SinusChat can't read the file with your PIN, so it stays locked. Try again. If that doesn't help, clear the data on this computer and connect your phone again. Chats on your phone will stay.",
            retry = "Try again",
            reset = "Clear data and connect again",
            resetTitle = "Clear the data on this computer?",
            resetDesc = "Saved chats, files and the connection to your phone will be removed from this computer. Nothing will change on your phone.",
            resetAction = "Clear",
            saveFailed = "The PIN could not be saved. Try again.",
            offFailed = "The lock could not be turned off. Try again.",
            helloFailed = "Windows Hello could not be turned on. Try again.",
            secretCopied = "Copied. It will leave the clipboard in a minute.",
            startFailed = "SinusChat can't read its data right now because the system password store isn't responding. Unlock it or restart your computer, then open SinusChat again."
        )

        val CS = GuardStrings(
            title = "Zámek nelze přečíst",
            desc = "SinusChat nemůže přečíst soubor s kódem PIN, proto zůstává uzamčený. Zkuste to znovu. Pokud to nepomůže, vymažte data v tomto počítači a připojte telefon znovu. Konverzace v telefonu zůstanou.",
            retry = "Zkusit znovu",
            reset = "Vymazat data a připojit znovu",
            resetTitle = "Vymazat data v tomto počítači?",
            resetDesc = "Z tohoto počítače zmizí uložené konverzace, soubory a připojení k telefonu. V telefonu se nic nezmění.",
            resetAction = "Vymazat",
            saveFailed = "Kód se nepodařilo uložit. Zkuste to znovu.",
            offFailed = "Zámek se nepodařilo vypnout. Zkuste to znovu.",
            helloFailed = "Windows Hello se nepodařilo zapnout. Zkuste to znovu.",
            secretCopied = "Zkopírováno. Za minutu zmizí ze schránky.",
            startFailed = "SinusChat teď nemůže přečíst svá data, protože systémové úložiště hesel neodpovídá. Odemkněte ho nebo restartujte počítač a pak SinusChat spusťte znovu."
        )

        val UK = GuardStrings(
            title = "Не вдається прочитати блокування",
            desc = "SinusChat не може прочитати файл із PIN-кодом, тому залишається заблокованим. Спробуйте ще раз. Якщо це не допоможе, очистьте дані на цьому комп’ютері та під’єднайте телефон знову. Розмови в телефоні залишаться.",
            retry = "Спробувати ще раз",
            reset = "Очистити дані та під’єднати знову",
            resetTitle = "Очистити дані на цьому комп’ютері?",
            resetDesc = "З цього комп’ютера зникнуть збережені розмови, файли та з’єднання з телефоном. У телефоні нічого не зміниться.",
            resetAction = "Очистити",
            saveFailed = "Не вдалося зберегти код. Спробуйте ще раз.",
            offFailed = "Не вдалося вимкнути блокування. Спробуйте ще раз.",
            helloFailed = "Не вдалося ввімкнути Windows Hello. Спробуйте ще раз.",
            secretCopied = "Скопійовано. За хвилину зникне з буфера обміну.",
            startFailed = "SinusChat зараз не може прочитати свої дані, бо системне сховище паролів не відповідає. Розблокуйте його або перезавантажте комп’ютер, а потім відкрийте SinusChat знову."
        )

        val DE = GuardStrings(
            title = "Die Sperre kann nicht gelesen werden",
            desc = "SinusChat kann die Datei mit deiner PIN nicht lesen und bleibt deshalb gesperrt. Versuche es noch einmal. Wenn das nicht hilft, lösche die Daten auf diesem Computer und verbinde dein Telefon neu. Die Chats auf dem Telefon bleiben erhalten.",
            retry = "Erneut versuchen",
            reset = "Daten löschen und neu verbinden",
            resetTitle = "Daten auf diesem Computer löschen?",
            resetDesc = "Gespeicherte Chats, Dateien und die Verbindung zum Telefon werden von diesem Computer entfernt. Auf dem Telefon ändert sich nichts.",
            resetAction = "Löschen",
            saveFailed = "Die PIN konnte nicht gespeichert werden. Versuche es noch einmal.",
            offFailed = "Die Sperre konnte nicht ausgeschaltet werden. Versuche es noch einmal.",
            helloFailed = "Windows Hello konnte nicht eingeschaltet werden. Versuche es noch einmal.",
            secretCopied = "Kopiert. In einer Minute verschwindet es aus der Zwischenablage.",
            startFailed = "SinusChat kann seine Daten gerade nicht lesen, weil der Passwortspeicher des Systems nicht antwortet. Entsperre ihn oder starte den Computer neu und öffne SinusChat dann noch einmal."
        )

        val ZH = GuardStrings(
            title = "無法讀取鎖定資料",
            desc = "SinusChat 無法讀取存有 PIN 碼的檔案，因此保持鎖定。請再試一次。如果仍然無效，請清除這台電腦上的資料，然後重新連接手機。手機上的對話會保留。",
            retry = "再試一次",
            reset = "清除資料並重新連接",
            resetTitle = "要清除這台電腦上的資料嗎？",
            resetDesc = "這台電腦上儲存的對話、檔案以及與手機的連線都會移除。手機上不會有任何變更。",
            resetAction = "清除",
            saveFailed = "無法儲存 PIN 碼，請再試一次。",
            offFailed = "無法關閉鎖定，請再試一次。",
            helloFailed = "無法開啟 Windows Hello，請再試一次。",
            secretCopied = "已複製，一分鐘後會從剪貼簿移除。",
            startFailed = "SinusChat 目前無法讀取資料，因為系統的密碼儲存區沒有回應。請將其解鎖或重新啟動電腦，然後再次開啟 SinusChat。"
        )

        fun of(chat: ChatStrings): GuardStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
