package com.bilinmeyennumara.app.ui.screens

import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.engine.play.VisibleOption
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Stage
import com.bilinmeyennumara.engine.save.WaitCause
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ekran okuyucu duyuruları (E9 §3.2–§3.4): neyin, ne zaman kendiliğinden söyleneceği. */
class AnnouncerTest {
    private val ref = EpisodeRef(1, 1)
    private val selin = HistoryEntry.Message(ref, 0, "Selin", "orada mısın")
    private val player = HistoryEntry.Message(ref, 0, "Sen", "buradayım")
    private val loaded = GameUiState(loading = false, history = listOf(selin))

    /** İnceleme odağı 1: sohbet yeniden açılınca geçmiş okunmaz; yalnız sonradan gelen karakter mesajı. */
    @Test
    fun historyIsNotAnnouncedOnlyNewMessages() {
        assertEquals(emptyList(), announcementsFor(previous = null, current = loaded))
        assertEquals(emptyList(), announcementsFor(previous = GameUiState(), current = loaded))
        val next = HistoryEntry.Message(ref, 1, "Selin", "kapının altında bir gölge var")
        assertEquals(listOf(Announcement.NewMessage(next)), announcementsFor(loaded, loaded.copy(history = loaded.history + next)))
    }

    /** F3: karakterin yeni mesajında kısa titreşim; ilk yüklemede ve oyuncunun mesajında yok. */
    @Test
    fun onlyNewCharacterMessagesVibrate() {
        val next = HistoryEntry.Message(ref, 1, "Selin", "kapının altında bir gölge var")
        assertTrue(messageArrived(loaded, loaded.copy(history = loaded.history + next)))
        assertFalse(messageArrived(null, loaded))
        assertFalse(messageArrived(loaded, loaded.copy(history = loaded.history + player)))
        assertFalse(messageArrived(loaded, loaded.copy(battery = 3)))
    }

    @Test
    fun playerMessagesAreNotAnnounced() {
        val choice = HistoryEntry.Choice(ref, 1, "giris#1", 0, "Kimsin?")
        assertEquals(emptyList(), announcementsFor(loaded, loaded.copy(history = loaded.history + player)))
        assertEquals(emptyList(), announcementsFor(loaded, loaded.copy(history = loaded.history + choice)))
    }

    @Test
    fun choicePromptAnnouncesOptionCount() {
        val choice = GamePrompt.Choice(listOf(VisibleOption(0, "Kimsin?"), VisibleOption(1, "Yazma.")), deadlineEpochMillis = null)
        assertEquals(listOf(Announcement.Prompt(choice)), announcementsFor(loaded, loaded.copy(prompt = choice, promptId = 1)))
        // Aynı soru (kimlik değişmedi): yeniden duyurulmaz.
        val shown = loaded.copy(prompt = choice, promptId = 1)
        assertEquals(emptyList(), announcementsFor(shown, shown.copy(battery = 3)))
    }

    @Test
    fun waitPromptAnnouncesMinutes() {
        val wait = GamePrompt.Wait(untilEpochMillis = 300_000, totalMillis = 300_000, notification = "Selin yazacak", WaitCause.SCRIPT)
        assertEquals(listOf(Announcement.Prompt(wait)), announcementsFor(loaded, loaded.copy(prompt = wait, promptId = 2)))
    }

    @Test
    fun evidenceIsAnnouncedByItsOwnNoteNotHere() {
        val evidence = GamePrompt.Evidence("kapi", "iz")
        assertEquals(emptyList(), announcementsFor(loaded, loaded.copy(prompt = evidence, promptId = 3)))
    }

    @Test
    fun phoneMomentAndLightAreAnnounced() {
        val room = loaded.copy(stage = Stage(phoneRoomId = "oda"))
        assertEquals(listOf(Announcement.PhoneMoment), announcementsFor(loaded, room))
        val dark = room.copy(stage = room.stage.copy(lightOff = true))
        assertEquals(listOf(Announcement.LightOff), announcementsFor(room, dark))
        assertEquals(listOf(Announcement.LightOn), announcementsFor(dark, room))
    }

    @Test
    fun episodeEndIsAnnounced() {
        val end = GamePrompt.EpisodeEnd(endingId = null, hasNext = false)
        assertEquals(listOf(Announcement.Prompt(end)), announcementsFor(loaded, loaded.copy(prompt = end, promptId = 4)))
    }
}
