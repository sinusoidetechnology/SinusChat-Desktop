package pl.sinusoide.sinuschat.desktop.i18n

class SoundStrings(
    val sectionRing: String,
    val sectionNotif: String,
    val ringBit: String,
    val ringBitMelody: String,
    val ringPulse: String,
    val notifWave: String,
    val notifDrop: String,
    val default: String,
    val ringNote: String,
    val volumeRing: String,
    val volumeNotif: String,
    val volumeNote: String,
    val mute: String,
    val unmute: String,
    val close: String,
    val percent: (Int) -> String
) {
    companion object {
        val PL = SoundStrings(
            sectionRing = "Dzwonek połączeń",
            sectionNotif = "Dźwięk powiadomień",
            ringBit = "Bit",
            ringBitMelody = "Bit z melodią",
            ringPulse = "Puls",
            notifWave = "Fala",
            notifDrop = "Kropla",
            default = "Domyślny",
            ringNote = "Kliknij, żeby wybrać i odsłuchać. Dzwonek gra przy połączeniach w SinusChat na tym komputerze, także gdy okno jest schowane.",
            volumeRing = "Głośność dzwonka",
            volumeNotif = "Głośność powiadomień",
            volumeNote = "Suwaki zmieniają głośność względem głośności komputera: 100% to tyle, ile ustawiono w systemie. Cisza nocna i wyciszenie z zasobnika są respektowane.",
            mute = "Wycisz",
            unmute = "Przywróć dźwięk",
            close = "Zamknij",
            percent = { "$it%" }
        )

        val EN = SoundStrings(
            sectionRing = "Call ringtone",
            sectionNotif = "Notification sound",
            ringBit = "Beat",
            ringBitMelody = "Beat with melody",
            ringPulse = "Pulse",
            notifWave = "Wave",
            notifDrop = "Drop",
            default = "Default",
            ringNote = "Click to choose and preview. The ringtone plays for SinusChat calls on this computer, also when the window is hidden.",
            volumeRing = "Ringtone volume",
            volumeNotif = "Notification volume",
            volumeNote = "The sliders set the volume relative to your computer's volume: 100% is as loud as the system is set. Quiet hours and muting from the tray are respected.",
            mute = "Mute",
            unmute = "Unmute",
            close = "Close",
            percent = { "$it%" }
        )

        val CS = SoundStrings(
            sectionRing = "Vyzváněcí tón hovorů",
            sectionNotif = "Zvuk oznámení",
            ringBit = "Beat",
            ringBitMelody = "Beat s melodií",
            ringPulse = "Puls",
            notifWave = "Vlna",
            notifDrop = "Kapka",
            default = "Výchozí",
            ringNote = "Kliknutím vyberete a přehrajete. Vyzváněcí tón hraje při hovorech v SinusChat na tomto počítači, i když je okno skryté.",
            volumeRing = "Hlasitost vyzvánění",
            volumeNotif = "Hlasitost oznámení",
            volumeNote = "Posuvníky mění hlasitost vzhledem k hlasitosti počítače: 100 % je tolik, kolik je nastaveno v systému. Noční klid a ztlumení z oznamovací oblasti jsou respektovány.",
            mute = "Ztlumit",
            unmute = "Zapnout zvuk",
            close = "Zavřít",
            percent = { "$it %" }
        )

        val UK = SoundStrings(
            sectionRing = "Мелодія дзвінків",
            sectionNotif = "Звук сповіщень",
            ringBit = "Біт",
            ringBitMelody = "Біт із мелодією",
            ringPulse = "Пульс",
            notifWave = "Хвиля",
            notifDrop = "Крапля",
            default = "За замовчуванням",
            ringNote = "Натисніть, щоб вибрати й прослухати. Мелодія грає під час дзвінків у SinusChat на цьому комп’ютері, навіть коли вікно приховане.",
            volumeRing = "Гучність мелодії дзвінків",
            volumeNotif = "Гучність сповіщень",
            volumeNote = "Повзунки змінюють гучність відносно гучності комп’ютера: 100% — це стільки, скільки встановлено в системі. Нічна тиша та вимкнення звуку з трею враховуються.",
            mute = "Вимкнути звук",
            unmute = "Увімкнути звук",
            close = "Закрити",
            percent = { "$it%" }
        )

        val DE = SoundStrings(
            sectionRing = "Klingelton für Anrufe",
            sectionNotif = "Benachrichtigungston",
            ringBit = "Beat",
            ringBitMelody = "Beat mit Melodie",
            ringPulse = "Puls",
            notifWave = "Welle",
            notifDrop = "Tropfen",
            default = "Standard",
            ringNote = "Klicke, um auszuwählen und anzuhören. Der Klingelton spielt bei SinusChat-Anrufen auf diesem Computer, auch wenn das Fenster ausgeblendet ist.",
            volumeRing = "Klingeltonlautstärke",
            volumeNotif = "Benachrichtigungslautstärke",
            volumeNote = "Die Regler ändern die Lautstärke im Verhältnis zur Lautstärke des Computers: 100 % ist so laut, wie im System eingestellt. Ruhezeiten und Stummschalten über den Infobereich werden beachtet.",
            mute = "Stummschalten",
            unmute = "Ton einschalten",
            close = "Schließen",
            percent = { "$it %" }
        )

        val ZH = SoundStrings(
            sectionRing = "來電鈴聲",
            sectionNotif = "通知音效",
            ringBit = "節拍",
            ringBitMelody = "節拍與旋律",
            ringPulse = "脈衝",
            notifWave = "波浪",
            notifDrop = "水滴",
            default = "預設",
            ringNote = "按一下即可選擇並試聽。這台電腦上的 SinusChat 來電時會播放鈴聲，視窗隱藏時也一樣。",
            volumeRing = "鈴聲音量",
            volumeNotif = "通知音量",
            volumeNote = "滑桿會依電腦音量調整相對音量：100% 即為系統設定的音量。會遵循夜間勿擾時段和系統匣中的靜音設定。",
            mute = "靜音",
            unmute = "取消靜音",
            close = "關閉",
            percent = { "$it%" }
        )

        fun of(chat: ChatStrings): SoundStrings = when (chat) {
            ChatStrings.PL -> PL
            ChatStrings.CS -> CS
            ChatStrings.UK -> UK
            ChatStrings.DE -> DE
            ChatStrings.ZH -> ZH
            else -> EN
        }
    }
}
