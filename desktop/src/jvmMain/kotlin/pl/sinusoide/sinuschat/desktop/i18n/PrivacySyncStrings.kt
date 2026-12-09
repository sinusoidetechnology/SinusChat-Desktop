package pl.sinusoide.sinuschat.desktop.i18n

class PrivacySyncStrings(
    val sectionVisible: String,
    val sectionScreen: String,
    val read: String,
    val readDesc: String,
    val typing: String,
    val typingDesc: String,
    val activity: String,
    val activityDesc: String,
    val reply: String,
    val replyDesc: String,
    val hideLast: String,
    val hideLastDesc: String,
    val discreet: String,
    val discreetDesc: String,
    val offline: String,
    val replyAction: String,
    val replyHint: String,
    val replySend: String
) {
    companion object {
        val PL = PrivacySyncStrings(
            sectionVisible = "Co widzą inni",
            sectionScreen = "Powiadomienia i ekran",
            read = "Wyłącz status odczytu",
            readDesc = "Inni nie zobaczą kiedy odczytałeś wiadomość",
            typing = "Wyłącz status pisania",
            typingDesc = "Inni nie zobaczą kiedy do nich piszesz",
            activity = "Wyłącz status aktywności",
            activityDesc = "Inni nie zobaczą Twojego statusu online",
            reply = "Pozwól odpowiadać z powiadomień",
            replyDesc = "W powiadomieniu o wiadomości pojawi się przycisk Odpowiedz, na telefonie i na tym komputerze",
            hideLast = "Ukryj ostatnią wiadomość",
            hideLastDesc = "Zamiast treści na liście czatów pokazuje kłódkę",
            discreet = "Dyskretne powiadomienia",
            discreetDesc = "Powiadomienia bez nadawcy i treści wiadomości",
            offline = "Ustawienia są zapisane w telefonie. Połącz telefon, żeby je zmienić.",
            replyAction = "Odpowiedz",
            replyHint = "Napisz odpowiedź",
            replySend = "Wyślij"
        )

        val EN = PrivacySyncStrings(
            sectionVisible = "What others see",
            sectionScreen = "Notifications and screen",
            read = "Disable read receipts",
            readDesc = "Others won't see when you read a message",
            typing = "Disable typing status",
            typingDesc = "Others won't see when you are typing",
            activity = "Disable activity status",
            activityDesc = "Others won't see your online status",
            reply = "Allow replying from notifications",
            replyDesc = "A Reply button appears in message notifications, on the phone and on this computer",
            hideLast = "Hide last message",
            hideLastDesc = "Shows a lock icon instead of the text in the chat list",
            discreet = "Discreet notifications",
            discreetDesc = "Notifications without the sender or message text",
            offline = "These settings live on your phone. Connect the phone to change them.",
            replyAction = "Reply",
            replyHint = "Write a reply",
            replySend = "Send"
        )

        val CS = PrivacySyncStrings(
            sectionVisible = "Co vidí ostatní",
            sectionScreen = "Oznámení a obrazovka",
            read = "Vypnout potvrzení o přečtení",
            readDesc = "Ostatní neuvidí, kdy jste si zprávu přečetli",
            typing = "Vypnout stav psaní",
            typingDesc = "Ostatní neuvidí, kdy jim píšete",
            activity = "Vypnout stav aktivity",
            activityDesc = "Ostatní neuvidí váš stav online",
            reply = "Povolit odpovídání z oznámení",
            replyDesc = "V oznámení o zprávě se objeví tlačítko Odpovědět, na telefonu i na tomto počítači",
            hideLast = "Skrýt poslední zprávu",
            hideLastDesc = "V seznamu chatů místo obsahu ukáže zámek",
            discreet = "Diskrétní oznámení",
            discreetDesc = "Oznámení bez odesílatele a textu zprávy",
            offline = "Tato nastavení jsou uložena v telefonu. Připojte telefon, abyste je mohli změnit.",
            replyAction = "Odpovědět",
            replyHint = "Napište odpověď",
            replySend = "Odeslat"
        )

        val UK = PrivacySyncStrings(
            sectionVisible = "Що бачать інші",
            sectionScreen = "Сповіщення й екран",
            read = "Вимкнути статус прочитання",
            readDesc = "Інші не бачитимуть, коли ви прочитали повідомлення",
            typing = "Вимкнути статус набору",
            typingDesc = "Інші не бачитимуть, коли ви їм пишете",
            activity = "Вимкнути статус активності",
            activityDesc = "Інші не бачитимуть вашого статусу в мережі",
            reply = "Дозволити відповідати зі сповіщень",
            replyDesc = "У сповіщенні про повідомлення з’явиться кнопка Відповісти, на телефоні й на цьому комп’ютері",
            hideLast = "Приховувати останнє повідомлення",
            hideLastDesc = "У списку чатів замість вмісту показує замок",
            discreet = "Непомітні сповіщення",
            discreetDesc = "Сповіщення без відправника і тексту повідомлення",
            offline = "Ці налаштування зберігаються в телефоні. Під’єднайте телефон, щоб їх змінити.",
            replyAction = "Відповісти",
            replyHint = "Напишіть відповідь",
            replySend = "Надіслати"
        )

        val DE = PrivacySyncStrings(
            sectionVisible = "Was andere sehen",
            sectionScreen = "Benachrichtigungen und Bildschirm",
            read = "Lesebestätigungen ausschalten",
            readDesc = "Andere sehen nicht, wann du eine Nachricht gelesen hast",
            typing = "Tippstatus ausschalten",
            typingDesc = "Andere sehen nicht, wann du ihnen schreibst",
            activity = "Aktivitätsstatus ausschalten",
            activityDesc = "Andere sehen deinen Online-Status nicht",
            reply = "Antworten aus Benachrichtigungen erlauben",
            replyDesc = "In Nachrichtenbenachrichtigungen erscheint die Schaltfläche Antworten, auf dem Handy und auf diesem Computer",
            hideLast = "Letzte Nachricht verbergen",
            hideLastDesc = "Zeigt in der Chatliste ein Schloss statt des Inhalts",
            discreet = "Diskrete Benachrichtigungen",
            discreetDesc = "Benachrichtigungen ohne Absender und Nachrichtentext",
            offline = "Diese Einstellungen sind auf dem Handy gespeichert. Verbinde das Handy, um sie zu ändern.",
            replyAction = "Antworten",
            replyHint = "Antwort schreiben",
            replySend = "Senden"
        )

        val ZH = PrivacySyncStrings(
            sectionVisible = "其他人看到的內容",
            sectionScreen = "通知和畫面",
            read = "停用已讀回條",
            readDesc = "其他人將看不到你何時讀取訊息",
            typing = "停用輸入狀態",
            typingDesc = "其他人將看不到你正在輸入",
            activity = "停用活動狀態",
            activityDesc = "其他人將看不到你的線上狀態",
            reply = "允許從通知回覆",
            replyDesc = "手機和這台電腦的訊息通知中會出現「回覆」按鈕",
            hideLast = "隱藏最後一則訊息",
            hideLastDesc = "在聊天清單中以鎖頭圖示取代內容",
            discreet = "低調通知",
            discreetDesc = "通知不顯示傳送者和訊息內容",
            offline = "這些設定儲存在手機上。請連接手機以變更設定。",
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
