package pl.sinusoide.sinuschat.desktop.i18n

class ChatThemeStrings(
    val title: String,
    val none: String,
    val custom: String,
    val descDirect: String,
    val descLocal: String,
    val descGroupAdmin: String,
    val scopeTitle: String,
    val scopeDesc: (String) -> String,
    val scopeLocal: String,
    val scopeBoth: String,
    val scopeGroup: String,
    val scopeGroupDesc: String,
    val reqSent: String,
    val reqFailed: String,
    val reqDesc: (String, String) -> String,
    val accept: String,
    val decline: String,
    val setDone: String,
    val groupDone: String,
    val failed: String,
    val chooseImage: String,
    val waiting: String
) {
    fun label(id: String): String = when (id) {
        "sinusoide" -> "Sinusoide"
        "love" -> "Love"
        "aero" -> "Aero"
        "custom" -> custom
        else -> none
    }

    companion object {
        val PL = ChatThemeStrings(
            title = "Motyw czatu",
            none = "Brak",
            custom = "Własne zdjęcie",
            descDirect = "Tło tej rozmowy. Możesz ustawić je tylko u siebie albo poprosić rozmówcę o ten sam motyw.",
            descLocal = "Tło tej rozmowy na telefonie i na komputerze.",
            descGroupAdmin = "Tło tej grupy. Możesz ustawić je dla wszystkich w grupie albo tylko u siebie.",
            scopeTitle = "Gdzie ustawić motyw?",
            scopeDesc = { "Motyw u obu osób włączy się, gdy $it zaakceptuje prośbę." },
            scopeLocal = "Tylko u mnie",
            scopeBoth = "U obu osób",
            scopeGroup = "Dla wszystkich w grupie",
            scopeGroupDesc = "Motyw dla wszystkich zobaczy każda osoba w grupie. Każdy może potem zmienić go tylko u siebie.",
            reqSent = "Prośba wysłana",
            reqFailed = "Nie udało się wysłać. Sprawdź połączenie.",
            reqDesc = { who, theme -> "$who chce ustawić u was obojga motyw: $theme." },
            accept = "Akceptuj",
            decline = "Odrzuć",
            setDone = "Motyw ustawiony",
            groupDone = "Motyw ustawiony dla grupy",
            failed = "Nie udało się ustawić motywu. Sprawdź połączenie.",
            chooseImage = "Wybierz zdjęcie na tło czatu",
            waiting = "Czeka na akceptację"
        )
        val EN = ChatThemeStrings(
            title = "Chat theme",
            none = "None",
            custom = "Own photo",
            descDirect = "The background of this conversation. Set it just for you or ask the other person for the same theme.",
            descLocal = "The background of this conversation on your phone and computer.",
            descGroupAdmin = "Background of this group. You can set it for everyone in the group or just for yourself.",
            scopeTitle = "Where to set the theme?",
            scopeDesc = { "The theme for both of you turns on when $it accepts the request." },
            scopeLocal = "Just for me",
            scopeBoth = "For both of us",
            scopeGroup = "For everyone in the group",
            scopeGroupDesc = "Everyone in the group will see this theme. Each person can later change it just for themselves.",
            reqSent = "Request sent",
            reqFailed = "Could not send. Check your connection.",
            reqDesc = { who, theme -> "$who wants to set this theme for both of you: $theme." },
            accept = "Accept",
            decline = "Decline",
            setDone = "Theme set",
            groupDone = "Theme set for the group",
            failed = "Could not set the theme. Check your connection.",
            chooseImage = "Choose a photo for the chat background",
            waiting = "Waiting for approval"
        )
        val CS = ChatThemeStrings(
            title = "Motiv chatu",
            none = "Žádný",
            custom = "Vlastní fotka",
            descDirect = "Pozadí této konverzace. Můžete ho nastavit jen u sebe, nebo požádat druhou osobu o stejný motiv.",
            descLocal = "Pozadí této konverzace v telefonu i v počítači.",
            descGroupAdmin = "Pozadí této skupiny. Můžete ho nastavit pro všechny ve skupině nebo jen pro sebe.",
            scopeTitle = "Kde nastavit motiv?",
            scopeDesc = { "Motiv u obou se zapne, až $it žádost přijme." },
            scopeLocal = "Jen u mě",
            scopeBoth = "U obou",
            scopeGroup = "Pro všechny ve skupině",
            scopeGroupDesc = "Motiv uvidí všichni ve skupině. Každý si ho pak může změnit jen u sebe.",
            reqSent = "Žádost odeslána",
            reqFailed = "Odeslání se nezdařilo. Zkontrolujte připojení.",
            reqDesc = { who, theme -> "$who chce nastavit vám oběma motiv: $theme." },
            accept = "Přijmout",
            decline = "Odmítnout",
            setDone = "Motiv nastaven",
            groupDone = "Motiv nastaven pro skupinu",
            failed = "Motiv se nepodařilo nastavit. Zkontrolujte připojení.",
            chooseImage = "Vyberte fotku na pozadí chatu",
            waiting = "Čeká na přijetí"
        )
        val UK = ChatThemeStrings(
            title = "Тема чату",
            none = "Немає",
            custom = "Власне фото",
            descDirect = "Фон цієї розмови. Можна встановити його лише у себе або попросити співрозмовника про ту саму тему.",
            descLocal = "Фон цієї розмови на телефоні й комп’ютері.",
            descGroupAdmin = "Тло цієї групи. Ви можете встановити його для всіх у групі або лише для себе.",
            scopeTitle = "Де встановити тему?",
            scopeDesc = { "Тема в обох увімкнеться, коли $it прийме запит." },
            scopeLocal = "Лише в мене",
            scopeBoth = "В обох",
            scopeGroup = "Для всіх у групі",
            scopeGroupDesc = "Цю тему побачать усі в групі. Кожен зможе потім змінити її лише для себе.",
            reqSent = "Запит надіслано",
            reqFailed = "Не вдалося надіслати. Перевірте з’єднання.",
            reqDesc = { who, theme -> "$who хоче встановити вам обом тему: $theme." },
            accept = "Прийняти",
            decline = "Відхилити",
            setDone = "Тему встановлено",
            groupDone = "Тему встановлено для групи",
            failed = "Не вдалося встановити тему. Перевірте з’єднання.",
            chooseImage = "Виберіть фото для фону чату",
            waiting = "Очікує підтвердження"
        )
        val DE = ChatThemeStrings(
            title = "Chat-Design",
            none = "Keins",
            custom = "Eigenes Foto",
            descDirect = "Der Hintergrund dieses Chats. Du kannst ihn nur für dich setzen oder die andere Person um dasselbe Design bitten.",
            descLocal = "Der Hintergrund dieses Chats auf deinem Handy und Computer.",
            descGroupAdmin = "Hintergrund dieser Gruppe. Du kannst ihn für alle in der Gruppe oder nur für dich festlegen.",
            scopeTitle = "Wo soll das Design gelten?",
            scopeDesc = { "Das Design für euch beide wird aktiv, sobald $it die Anfrage annimmt." },
            scopeLocal = "Nur für mich",
            scopeBoth = "Für uns beide",
            scopeGroup = "Für alle in der Gruppe",
            scopeGroupDesc = "Alle in der Gruppe sehen dieses Design. Jede Person kann es danach nur für sich ändern.",
            reqSent = "Anfrage gesendet",
            reqFailed = "Senden fehlgeschlagen. Prüfe deine Verbindung.",
            reqDesc = { who, theme -> "$who möchte für euch beide dieses Design setzen: $theme." },
            accept = "Annehmen",
            decline = "Ablehnen",
            setDone = "Design festgelegt",
            groupDone = "Design für die Gruppe festgelegt",
            failed = "Design konnte nicht festgelegt werden. Prüfe deine Verbindung.",
            chooseImage = "Wähle ein Foto für den Chat-Hintergrund",
            waiting = "Wartet auf Zustimmung"
        )
        val ZH = ChatThemeStrings(
            title = "聊天主題",
            none = "無",
            custom = "自己的照片",
            descDirect = "這段對話的背景。你可以只設定在自己這邊，或請對方也使用相同主題。",
            descLocal = "這段對話在手機和電腦上的背景。",
            descGroupAdmin = "這個群組的背景。你可以為群組中的所有人設定，或只為自己設定。",
            scopeTitle = "要在哪裡設定主題？",
            scopeDesc = { "$it 接受請求後，雙方的主題就會啟用。" },
            scopeLocal = "只有我",
            scopeBoth = "雙方",
            scopeGroup = "群組中的所有人",
            scopeGroupDesc = "群組中的每個人都會看到這個主題。之後每個人都只能為自己更改。",
            reqSent = "請求已送出",
            reqFailed = "無法送出，請檢查連線。",
            reqDesc = { who, theme -> "$who 想為你們雙方設定主題：$theme。" },
            accept = "接受",
            decline = "拒絕",
            setDone = "已設定主題",
            groupDone = "已為群組設定主題",
            failed = "無法設定主題。請檢查連線。",
            chooseImage = "選擇聊天背景照片",
            waiting = "等待對方接受"
        )

        fun of(chat: ChatStrings): ChatThemeStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
