package com.bilinmeyennumara.engine.model

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.play.EpisodePlayer
import com.bilinmeyennumara.engine.play.PlayEvent
import com.bilinmeyennumara.engine.play.WaitSettings
import com.bilinmeyennumara.engine.play.WaitTimer
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegionAndIndexTest {
    private val region = Region(x = 0.6f, y = 0.7f, width = 0.1f, height = 0.05f)

    @Test
    fun pointInsideRegionWithFingerTolerance() {
        assertTrue(region.contains(0.65f, 0.72f))
        assertFalse(region.contains(0.55f, 0.72f))
        assertTrue(region.contains(0.55f, 0.72f, tolerance = 0.06f))
        assertFalse(region.contains(0.65f, 0.9f, tolerance = 0.06f))
    }

    @Test
    fun evidenceRegionSurvivesJsonAndReachesTheEvent() {
        val episode =
            SampleEpisodes.small.copy(
                nodes = listOf(Node.Evidence(1, "kapi", "sayac", "giris", region), Node.EndEpisode(2)),
                labels = mapOf("giris" to 1),
            )
        assertEquals(episode, StoryJson.decode(StoryJson.encode(episode)))
        val player = EpisodePlayer(episode, WaitTimer(WaitSettings(TimeZone.UTC)))
        val event = player.next(player.begin(StoryProgress()), nowMillis = 0).event
        assertEquals(PlayEvent.AwaitEvidence("kapi", "sayac", region), event)
    }

    @Test
    fun storyIndexRoundTripsAndChecksTheVersion() {
        val index =
            StoryIndex(
                Engine.STORY_FORMAT_VERSION,
                "ornek",
                listOf(
                    SeasonInfo(
                        1,
                        listOf(EpisodeInfo(1, "Başlangıç"), EpisodeInfo(2, "Final")),
                        listOf(EndingInfo("a", "İyi son"), EndingInfo("gizli", "Gizli son", hidden = true)),
                    ),
                    SeasonInfo(2, listOf(EpisodeInfo(1, "Dönüş"))),
                ),
            )
        assertEquals(index, StoryJson.decodeIndex(StoryJson.encodeIndex(index)))
        assertEquals(listOf(true, false), index.seasons.map { it.complete })
        assertFailsWith<UnsupportedStoryFormatException> { StoryJson.decodeIndex(StoryJson.encodeIndex(index.copy(formatVersion = 1))) }
        assertFailsWith<InvalidStoryException> { StoryJson.decodeIndex("{bozuk") }
    }

    /** E9: görsel betimlemeleri dizinde taşınır (ekran okuyucu). */
    @Test
    fun indexWithDescriptionsRoundTrips() {
        val index =
            StoryIndex(
                Engine.STORY_FORMAT_VERSION,
                "ornek",
                listOf(SeasonInfo(1, listOf(EpisodeInfo(1, "Başlangıç")))),
                descriptions = mapOf("kapi" to "Aralık kapı, altından ışık; virgül, Türkçe: ğüşıöç", "kapi/sayac" to "Sayaç"),
            )
        assertEquals(index, StoryJson.decodeIndex(StoryJson.encodeIndex(index)))
    }

    /** İçerik biçimi 3 (E9): betimlemesiz eski dizin uygulama tarafından okunmaz. */
    @Test
    fun version2IndexIsRejected() {
        val old = """{"formatVersion":2,"storyId":"ornek","seasons":[]}"""
        assertEquals(4, Engine.STORY_FORMAT_VERSION)
        assertFailsWith<UnsupportedStoryFormatException> { StoryJson.decodeIndex(old) }
    }

    /** İçerik biçimi 4 (I2): odaların kapı aralığı dizinde gidip gelir. */
    @Test
    fun roomDoorsSurviveJson() {
        val index =
            StoryIndex(
                Engine.STORY_FORMAT_VERSION,
                "ornek",
                emptyList(),
                doors = mapOf("oda_karanlik" to Region(0.93f, 0.34f, 0.055f, 0.46f)),
            )
        assertEquals(index, StoryJson.decodeIndex(StoryJson.encodeIndex(index)))
    }
}
