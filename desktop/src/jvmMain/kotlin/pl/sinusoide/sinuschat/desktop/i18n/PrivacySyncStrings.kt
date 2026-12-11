package pl.sinusoide.sinuschat.desktop.i18n

class PrivacySyncStrings(
    val replyAction: String,
    val replyHint: String,
    val replySend: String
) {
    companion object {
        val PL = PrivacySyncStrings(
            replyAction = "Odpowiedz",
            replyHint = "Napisz odpowiedź",
            replySend = "Wyślij"
        )

        val EN = PrivacySyncStrings(
            replyAction = "Reply",
            replyHint = "Write a reply",
            replySend = "Send"
        )

        val CS = PrivacySyncStrings(
            replyAction = "Odpovědět",
            replyHint = "Napište odpověď",
            replySend = "Odeslat"
        )

        val UK = PrivacySyncStrings(
            replyAction = "Відповісти",
            replyHint = "Напишіть відповідь",
            replySend = "Надіслати"
        )

        val DE = PrivacySyncStrings(
            replyAction = "Antworten",
            replyHint = "Antwort schreiben",
            replySend = "Senden"
        )

        val ZH = PrivacySyncStrings(
            replyAction = "回覆",
            replyHint = "輸入回覆",
            replySend = "傳送"
        )

        fun of(chat: ChatStrings): PrivacySyncStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
