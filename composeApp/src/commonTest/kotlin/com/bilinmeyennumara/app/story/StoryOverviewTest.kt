package com.bilinmeyennumara.app.story

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.EndingInfo
import com.bilinmeyennumara.engine.model.EpisodeInfo
import com.bilinmeyennumara.engine.model.SeasonInfo
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.save.EndingRecord
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoryOverviewTest {
    private val index =
        StoryIndex(
            Engine.STORY_FORMAT_VERSION,
            "ornek",
            listOf(
                SeasonInfo(
                    1,
                    listOf(EpisodeInfo(1, "Başlangıç"), EpisodeInfo(2, "Final")),
                    listOf(EndingInfo("a", "İyi son"), EndingInfo("b", "Kötü son"), EndingInfo("gizli", "Gizli son", hidden = true)),
                ),
                SeasonInfo(2, listOf(EpisodeInfo(1, "Dönüş"), EpisodeInfo(2, "İkinci gece"))),
            ),
        )

    @Test
    fun newPlayerSeesOnlyTheFirstEpisodesTitle() {
        val card = storyCard(index, StoryProgress())
        assertEquals(
            listOf(EpisodeRow(1, "Başlangıç", EpisodeStatus.CURRENT), EpisodeRow(2, null, EpisodeStatus.LOCKED)),
            card.seasons.first().episodes,
        )
        assertTrue(card.seasons.last().episodes.all { it.title == null })
        assertFalse(card.started)
        assertFalse(card.hasArchive)
        // Son sezonun finali yayında değil: sıradaki yeni bölüm.
        assertEquals(Upcoming.EPISODE, card.upcoming)
    }

    @Test
    fun finishedSeasonMovesTheCurrentEpisodeToTheNextSeason() {
        val progress =
            StoryProgress(
                position = Position(1, 2, 7),
                completedEpisodes = setOf(EpisodeRef(1, 1), EpisodeRef(1, 2)),
                endings = listOf(EndingRecord(1, "gizli", 0)),
                gallery = mapOf("kupur" to "eski"),
            )
        val card = storyCard(index, progress)
        assertEquals(listOf(EpisodeStatus.DONE, EpisodeStatus.DONE), card.seasons[0].episodes.map { it.status })
        assertEquals(
            listOf(EpisodeRow(1, "Dönüş", EpisodeStatus.CURRENT), EpisodeRow(2, null, EpisodeStatus.LOCKED)),
            card.seasons[1].episodes,
        )
        assertTrue(card.started)
        assertTrue(card.hasArchive)
    }

    @Test
    fun hiddenEndingIsNamelessUntilObtained() {
        val before = endingRows(index, StoryProgress())
        assertEquals(listOf("İyi son", "Kötü son", null), before.map { it.title })
        assertTrue(before.none { it.obtained })
        val after = endingRows(index, StoryProgress(endings = listOf(EndingRecord(1, "gizli", 0))))
        assertEquals(EndingRow(1, "gizli", "Gizli son", obtained = true), after.last())
    }

    @Test
    fun recordsTheContentNoLongerHasAreIgnored() {
        // Hikâye değişti: kayıttaki eski son ve eski bölüm kartta görünmez, kart bozulmaz.
        val progress = StoryProgress(endings = listOf(EndingRecord(1, "eski_son", 0)), completedEpisodes = setOf(EpisodeRef(1, 9)))
        assertEquals(3, endingRows(index, progress).size)
        assertTrue(endingRows(index, progress).none { it.obtained })
        assertEquals(listOf(2, 2), storyCard(index, progress).seasons.map { it.episodes.size })
    }

    @Test
    fun withoutContentTheCardIsEmpty() {
        val card = storyCard(null, StoryProgress())
        assertEquals(emptyList(), card.seasons)
        assertNull(card.upcoming)
        val complete = index.copy(seasons = index.seasons.take(1))
        assertEquals(Upcoming.SEASON, storyCard(complete, StoryProgress()).upcoming)
    }

    @Test
    fun galleryItemsAreTheCurrentStates() {
        val items = galleryItems(StoryProgress(gallery = mapOf("aile_fotografi" to "uc_kisi", "kupur" to "yeni")))
        assertEquals(listOf("aile_fotografi/uc_kisi", "kupur/yeni"), items.map { it.photoId })
    }

    @Test
    fun endingCardOnlyForAnObtainedEndingStillInTheContent() {
        val obtained = StoryProgress(endings = listOf(EndingRecord(1, "gizli", 0)))
        assertEquals(EndingCardState.Ready(1, "Gizli son", hidden = true), endingCardState(index, obtained, 1, "gizli"))
        assertEquals(EndingCardState.Unavailable, endingCardState(index, StoryProgress(), 1, "gizli"))
        assertEquals(EndingCardState.Unavailable, endingCardState(index, obtained, 2, "gizli"))
        assertEquals(EndingCardState.Unavailable, endingCardState(null, obtained, 1, "gizli"))
    }
}
