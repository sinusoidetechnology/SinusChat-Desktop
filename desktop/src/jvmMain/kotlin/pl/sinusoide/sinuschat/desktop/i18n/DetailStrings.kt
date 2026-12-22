package pl.sinusoide.sinuschat.desktop.i18n

import java.util.Locale

class DetailStrings(
    val locale: Locale,
    val dayUnit: String,
    val hourUnit: String,
    val minuteUnit: String,
    val secondUnit: String,
    val disappears: (String) -> String,
    val statusPending: String,
    val statusSent: String,
    val statusDelivered: String,
    val statusRead: String,
    val statusFailed: String,
    val notDelivered: String,
    val draft: String,
    val codeShow: String,
    val codeHide: String,
    val codeShowFile: String,
    val codeShowAll: String,
    val codeCopy: String,
    val codePlain: String,
    val codeNotText: String,
    val codeReadFailed: String,
    val codeTruncated: String,
    val codeGeneric: String,
    val codeSnippet: String,
    val codeLines: (Int) -> String,
    val copied: String
) {
    companion object {
        private fun slavic(n: Int, one: String, few: String, many: String): String = when {
            n == 1 -> "$n $one"
            n % 10 in 2..4 && n % 100 !in 12..14 -> "$n $few"
            else -> "$n $many"
        }

        val PL = DetailStrings(
            locale = Locale.forLanguageTag("pl"),
            dayUnit = "d",
            hourUnit = "h",
            minuteUnit = "min",
            secondUnit = "s",
            disappears = { "Zniknie: $it" },
            statusPending = "Wysyłanie",
            statusSent = "Wysłano",
            statusDelivered = "Dostarczono",
            statusRead = "Przeczytano",
            statusFailed = "Nie wysłano",
            notDelivered = "Wiadomość nie mogła zostać dostarczona",
            draft = "Wersja robocza:",
            codeShow = "Pokaż kod",
            codeHide = "Zwiń kod",
            codeShowFile = "Pokaż cały plik",
            codeShowAll = "Pokaż całość",
            codeCopy = "Kopiuj kod",
            codePlain = "Tekst",
            codeNotText = "To nie jest plik tekstowy.",
            codeReadFailed = "Nie udało się odczytać pliku.",
            codeTruncated = "Plik jest duży — pokazuję początek.",
            codeGeneric = "Kod",
            codeSnippet = "Fragment kodu",
            codeLines = { slavic(it, "linia", "linie", "linii") },
            copied = "Skopiowano"
        )

        val EN = DetailStrings(
            locale = Locale.ENGLISH,
            dayUnit = "d",
            hourUnit = "h",
            minuteUnit = "min",
            secondUnit = "s",
            disappears = { "Disappears: $it" },
            statusPending = "Sending",
            statusSent = "Sent",
            statusDelivered = "Delivered",
            statusRead = "Read",
            statusFailed = "Not sent",
            notDelivered = "Message could not be delivered",
            draft = "Draft:",
            codeShow = "Show code",
            codeHide = "Hide code",
            codeShowFile = "Show whole file",
            codeShowAll = "Show all",
            codeCopy = "Copy code",
            codePlain = "Plain text",
            codeNotText = "This isn't a text file.",
            codeReadFailed = "Couldn't read the file.",
            codeTruncated = "The file is large — showing the beginning.",
            codeGeneric = "Code",
            codeSnippet = "Code snippet",
            codeLines = { if (it == 1) "1 line" else "$it lines" },
            copied = "Copied"
        )

        val CS = DetailStrings(
            locale = Locale.forLanguageTag("cs"),
            dayUnit = "d",
            hourUnit = "h",
            minuteUnit = "min",
            secondUnit = "s",
            disappears = { "Zmizí: $it" },
            statusPending = "Odesílá se",
            statusSent = "Odesláno",
            statusDelivered = "Doručeno",
            statusRead = "Přečteno",
            statusFailed = "Neodesláno",
            notDelivered = "Zprávu se nepodařilo doručit",
            draft = "Koncept:",
            codeShow = "Zobrazit kód",
            codeHide = "Sbalit kód",
            codeShowFile = "Zobrazit celý soubor",
            codeShowAll = "Zobrazit vše",
            codeCopy = "Kopírovat kód",
            codePlain = "Text",
            codeNotText = "Toto není textový soubor.",
            codeReadFailed = "Soubor se nepodařilo přečíst.",
            codeTruncated = "Soubor je velký — zobrazuji začátek.",
            codeGeneric = "Kód",
            codeSnippet = "Úryvek kódu",
            codeLines = { if (it == 1) "1 řádek" else if (it in 2..4) "$it řádky" else "$it řádků" },
            copied = "Zkopírováno"
        )

        val UK = DetailStrings(
            locale = Locale.forLanguageTag("uk"),
            dayUnit = "д",
            hourUnit = "год",
            minuteUnit = "хв",
            secondUnit = "с",
            disappears = { "Зникне: $it" },
            statusPending = "Надсилається",
            statusSent = "Надіслано",
            statusDelivered = "Доставлено",
            statusRead = "Прочитано",
            statusFailed = "Не надіслано",
            notDelivered = "Не вдалося доставити повідомлення",
            draft = "Чернетка:",
            codeShow = "Показати код",
            codeHide = "Згорнути код",
            codeShowFile = "Показати весь файл",
            codeShowAll = "Показати все",
            codeCopy = "Копіювати код",
            codePlain = "Текст",
            codeNotText = "Це не текстовий файл.",
            codeReadFailed = "Не вдалося прочитати файл.",
            codeTruncated = "Файл великий — показую початок.",
            codeGeneric = "Код",
            codeSnippet = "Фрагмент коду",
            codeLines = { if (it % 10 == 1 && it % 100 != 11) "$it рядок" else slavic(it, "рядок", "рядки", "рядків") },
            copied = "Скопійовано"
        )

        val DE = DetailStrings(
            locale = Locale.GERMAN,
            dayUnit = "T",
            hourUnit = "h",
            minuteUnit = "min",
            secondUnit = "s",
            disappears = { "Verschwindet: $it" },
            statusPending = "Wird gesendet",
            statusSent = "Gesendet",
            statusDelivered = "Zugestellt",
            statusRead = "Gelesen",
            statusFailed = "Nicht gesendet",
            notDelivered = "Die Nachricht konnte nicht zugestellt werden",
            draft = "Entwurf:",
            codeShow = "Code anzeigen",
            codeHide = "Code einklappen",
            codeShowFile = "Ganze Datei anzeigen",
            codeShowAll = "Alles anzeigen",
            codeCopy = "Code kopieren",
            codePlain = "Text",
            codeNotText = "Das ist keine Textdatei.",
            codeReadFailed = "Die Datei konnte nicht gelesen werden.",
            codeTruncated = "Die Datei ist groß – ich zeige den Anfang.",
            codeGeneric = "Code",
            codeSnippet = "Codeausschnitt",
            codeLines = { if (it == 1) "1 Zeile" else "$it Zeilen" },
            copied = "Kopiert"
        )

        val ZH = DetailStrings(
            locale = Locale.TRADITIONAL_CHINESE,
            dayUnit = "天",
            hourUnit = "小時",
            minuteUnit = "分",
            secondUnit = "秒",
            disappears = { "消失時間：$it" },
            statusPending = "傳送中",
            statusSent = "已傳送",
            statusDelivered = "已送達",
            statusRead = "已讀",
            statusFailed = "未傳送",
            notDelivered = "訊息無法送達",
            draft = "草稿：",
            codeShow = "顯示程式碼",
            codeHide = "隱藏程式碼",
            codeShowFile = "顯示整個檔案",
            codeShowAll = "全部顯示",
            codeCopy = "複製程式碼",
            codePlain = "純文字",
            codeNotText = "這不是文字檔案。",
            codeReadFailed = "無法讀取檔案。",
            codeTruncated = "檔案很大，僅顯示開頭部分。",
            codeGeneric = "程式碼",
            codeSnippet = "程式碼片段",
            codeLines = { "$it 行" },
            copied = "已複製"
        )

        fun of(chat: ChatStrings): DetailStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
