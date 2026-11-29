package com.bilinmeyennumara.engine.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StoryJsonTest {
    @Test
    fun everyNodeTypeSurvivesRoundTrip() {
        val episode = SampleEpisodes.everyNodeType
        assertEquals(episode, StoryJson.decode(StoryJson.encode(episode)))
    }

    @Test
    fun sampleCoversEveryNodeType() {
        // Yeni bir düğüm türü eklenirse bu liste ve örnek bölüm güncellenmeli (format belgesiyle birlikte).
        val expected =
            setOf(
                "Message", "ChoiceGroup", "Goto", "Branch", "EndEpisode", "EndSeason", "Wait", "Pause", "Scene",
                "PhoneMoment", "Music", "Sound", "VisualEffect", "SetFlag", "TrustChange", "BatteryChange",
                "Evidence", "GalleryChange",
            )
        val found = SampleEpisodes.everyNodeType.nodes.map { it::class.simpleName }.toSet()
        assertEquals(expected, found)
    }

    @Test
    fun smallEpisodeEncodesToTheFixedJson() {
        assertEquals(SampleEpisodes.SMALL_JSON, StoryJson.encode(SampleEpisodes.small))
    }

    @Test
    fun fixedJsonDecodesToTheSmallEpisode() {
        assertEquals(SampleEpisodes.small, StoryJson.decode(SampleEpisodes.SMALL_JSON))
    }

    @Test
    fun formatVersionIsAlwaysWritten() {
        assertTrue(StoryJson.encode(SampleEpisodes.small).startsWith("""{"formatVersion":4,"""))
    }

    @Test
    fun otherFormatVersionIsRejected() {
        val newer = SampleEpisodes.SMALL_JSON.replace(""""formatVersion":4""", """"formatVersion":5""")
        val e = assertFailsWith<UnsupportedStoryFormatException> { StoryJson.decode(newer) }
        assertEquals(5, e.found)
        assertEquals(4, e.supported)
    }

    @Test
    fun missingFormatVersionIsRejected() {
        val missing = SampleEpisodes.SMALL_JSON.replace(""""formatVersion":4,""", "")
        assertFailsWith<InvalidStoryException> { StoryJson.decode(missing) }
    }

    @Test
    fun unknownFieldIsRejected() {
        val extra = SampleEpisodes.SMALL_JSON.replace(""""title":"Örnek",""", """"title":"Örnek","bilinmeyen":true,""")
        assertFailsWith<InvalidStoryException> { StoryJson.decode(extra) }
    }

    @Test
    fun unknownNodeTypeIsRejected() {
        val badNode = SampleEpisodes.SMALL_JSON.replace(""""type":"endEpisode"""", """"type":"uydurma"""")
        assertFailsWith<InvalidStoryException> { StoryJson.decode(badNode) }
    }
}
