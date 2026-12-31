package pl.sinusoide.sinuschat.desktop

import pl.sinusoide.sinuschat.desktop.i18n.ChatStrings
import pl.sinusoide.sinuschat.desktop.i18n.NotesStrings
import pl.sinusoide.sinuschat.desktop.ui.chat.avatarKey
import pl.sinusoide.sinuschat.link.ChatSummary
import kotlin.test.Test
import kotlin.test.assertEquals

class NotesChatTest {

    @Test
    fun notesNeverAskThePhoneForAPhoto() {
        assertEquals("", ChatSummary("notes", "Własne notatki", notes = true).avatarKey)
        assertEquals("notes", ChatSummary("notes", "x").avatarKey)
        assertEquals("abc", ChatSummary("abc_me", "x", peer = "abc").avatarKey)
    }

    @Test
    fun everyLanguageHasItsOwnName() {
        val names = listOf(ChatStrings.PL, ChatStrings.EN, ChatStrings.CS, ChatStrings.UK, ChatStrings.DE, ChatStrings.ZH).map { NotesStrings.of(it).title }
        assertEquals(names.size, names.toSet().size)
    }
}
