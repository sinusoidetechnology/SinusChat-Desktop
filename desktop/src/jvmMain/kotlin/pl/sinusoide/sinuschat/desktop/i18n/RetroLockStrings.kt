package pl.sinusoide.sinuschat.desktop.i18n

class RetroLockStrings(
    val locked: String,
    val placeholder: String,
    val welcome: String
) {
    companion object {
        val PL = RetroLockStrings(
            locked = "Zablokowano",
            placeholder = "Wpisz PIN",
            welcome = "Witaj"
        )

        val EN = RetroLockStrings(
            locked = "Locked",
            placeholder = "Enter PIN",
            welcome = "Welcome"
        )

        val CS = RetroLockStrings(
            locked = "Uzamčeno",
            placeholder = "Zadejte PIN",
            welcome = "Vítejte"
        )

        val UK = RetroLockStrings(
            locked = "Заблоковано",
            placeholder = "Введіть PIN",
            welcome = "Вітаємо"
        )

        val DE = RetroLockStrings(
            locked = "Gesperrt",
            placeholder = "PIN eingeben",
            welcome = "Willkommen"
        )

        val ZH = RetroLockStrings(
            locked = "已鎖定",
            placeholder = "輸入 PIN 碼",
            welcome = "歡迎"
        )

        fun of(chat: ChatStrings): RetroLockStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
