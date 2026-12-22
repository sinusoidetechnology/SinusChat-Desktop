package pl.sinusoide.sinuschat.desktop.i18n

class AccountStrings(
    val title: String,
    val file: String,
    val desc: String,
    val tap: String,
    val tapHide: String,
    val updatePhone: String,
    val name: String,
    val email: String,
    val phone: String,
    val id: String,
    val password: String,
    val key: String,
    val keyChoose: String,
    val keyHint: String,
    val keyRemove: String,
    val keyTooBig: String,
    val keyEmpty: String,
    val cantRead: String,
    val show: String,
    val hide: String,
    val hidden: String,
    val copy: String
) {

    fun copyOf(what: String) = copy.format(what)

    companion object {
        val PL = AccountStrings(
            title = "Konto",
            file = "Plik",
            desc = "Dane logowania będą w czacie ukryte. Pokażą się dopiero po kliknięciu.",
            tap = "Kliknij, aby zobaczyć",
            tapHide = "Kliknij, aby ukryć",
            updatePhone = "Zaktualizuj SinusChat w telefonie, aby wysyłać konta",
            name = "Nazwa",
            email = "E-mail",
            phone = "Numer telefonu",
            id = "Identyfikator",
            password = "Hasło",
            key = "Identyfikator",
            keyChoose = "Wybierz plik",
            keyHint = "Plik klucza, np. id_ed25519 albo klucz.pem, do 64 KB",
            keyRemove = "Usuń plik",
            keyTooBig = "Ten plik jest za duży. Może mieć najwyżej 64 KB.",
            keyEmpty = "Ten plik jest pusty",
            cantRead = "Nie można odczytać pliku",
            show = "Pokaż hasło",
            hide = "Ukryj hasło",
            hidden = "Hasło ukryte",
            copy = "Kopiuj: %s"
        )

        val EN = AccountStrings(
            title = "Account",
            file = "File",
            desc = "The login details stay hidden in the chat. They show only after a click.",
            tap = "Click to view",
            tapHide = "Click to hide",
            updatePhone = "Update SinusChat on your phone to send accounts",
            name = "Username",
            email = "E-mail",
            phone = "Phone number",
            id = "ID",
            password = "Password",
            key = "Identity file",
            keyChoose = "Choose a file",
            keyHint = "A key file, e.g. id_ed25519 or key.pem, up to 64 KB",
            keyRemove = "Remove file",
            keyTooBig = "This file is too large. The limit is 64 KB.",
            keyEmpty = "This file is empty",
            cantRead = "Can't read the file",
            show = "Show password",
            hide = "Hide password",
            hidden = "Password hidden",
            copy = "Copy: %s"
        )

        val CS = AccountStrings(
            title = "Účet",
            file = "Soubor",
            desc = "Přihlašovací údaje budou v chatu skryté. Zobrazí se až po kliknutí.",
            tap = "Kliknutím zobrazíte",
            tapHide = "Kliknutím skryjete",
            updatePhone = "Pro odesílání účtů aktualizujte SinusChat v telefonu",
            name = "Jméno",
            email = "E-mail",
            phone = "Telefonní číslo",
            id = "Identifikátor",
            password = "Heslo",
            key = "Soubor s klíčem",
            keyChoose = "Vybrat soubor",
            keyHint = "Soubor s klíčem, např. id_ed25519 nebo klic.pem, do 64 KB",
            keyRemove = "Odebrat soubor",
            keyTooBig = "Tento soubor je příliš velký. Může mít nejvýše 64 KB.",
            keyEmpty = "Tento soubor je prázdný",
            cantRead = "Soubor nelze přečíst",
            show = "Zobrazit heslo",
            hide = "Skrýt heslo",
            hidden = "Heslo je skryté",
            copy = "Kopírovat: %s"
        )

        val UK = AccountStrings(
            title = "Акаунт",
            file = "Файл",
            desc = "Дані для входу будуть приховані в чаті. Вони з’являться лише після клацання.",
            tap = "Клацніть, щоб побачити",
            tapHide = "Клацніть, щоб приховати",
            updatePhone = "Оновіть SinusChat у телефоні, щоб надсилати акаунти",
            name = "Ім’я",
            email = "E-mail",
            phone = "Номер телефону",
            id = "Ідентифікатор",
            password = "Пароль",
            key = "Файл ключа",
            keyChoose = "Вибрати файл",
            keyHint = "Файл ключа, напр. id_ed25519 або key.pem, до 64 КБ",
            keyRemove = "Прибрати файл",
            keyTooBig = "Цей файл завеликий. Дозволено щонайбільше 64 КБ.",
            keyEmpty = "Цей файл порожній",
            cantRead = "Не вдається прочитати файл",
            show = "Показати пароль",
            hide = "Приховати пароль",
            hidden = "Пароль приховано",
            copy = "Копіювати: %s"
        )

        val DE = AccountStrings(
            title = "Konto",
            file = "Datei",
            desc = "Die Anmeldedaten bleiben im Chat verborgen. Sie erscheinen erst nach einem Klick.",
            tap = "Zum Ansehen klicken",
            tapHide = "Zum Verbergen klicken",
            updatePhone = "Aktualisiere SinusChat auf dem Handy, um Konten zu senden",
            name = "Name",
            email = "E-Mail",
            phone = "Telefonnummer",
            id = "Kennung",
            password = "Passwort",
            key = "Schlüsseldatei",
            keyChoose = "Datei auswählen",
            keyHint = "Eine Schlüsseldatei, z. B. id_ed25519 oder key.pem, bis 64 KB",
            keyRemove = "Datei entfernen",
            keyTooBig = "Diese Datei ist zu groß. Erlaubt sind höchstens 64 KB.",
            keyEmpty = "Diese Datei ist leer",
            cantRead = "Die Datei kann nicht gelesen werden",
            show = "Passwort anzeigen",
            hide = "Passwort verbergen",
            hidden = "Passwort verborgen",
            copy = "Kopieren: %s"
        )

        val ZH = AccountStrings(
            title = "帳號",
            file = "檔案",
            desc = "登入資料會在聊天中隱藏，按一下才會顯示。",
            tap = "按一下即可查看",
            tapHide = "按一下即可隱藏",
            updatePhone = "請更新手機上的 SinusChat，才能傳送帳號",
            name = "名稱",
            email = "電子郵件",
            phone = "電話號碼",
            id = "識別碼",
            password = "密碼",
            key = "金鑰檔案",
            keyChoose = "選擇檔案",
            keyHint = "金鑰檔案，例如 id_ed25519 或 key.pem，上限 64 KB",
            keyRemove = "移除檔案",
            keyTooBig = "這個檔案太大，上限為 64 KB。",
            keyEmpty = "這個檔案是空的",
            cantRead = "無法讀取檔案",
            show = "顯示密碼",
            hide = "隱藏密碼",
            hidden = "密碼已隱藏",
            copy = "複製：%s"
        )

        fun of(chat: ChatStrings): AccountStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
