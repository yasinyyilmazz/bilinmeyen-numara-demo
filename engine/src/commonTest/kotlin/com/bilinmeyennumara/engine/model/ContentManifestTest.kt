package com.bilinmeyennumara.engine.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ContentManifestTest {
    private val manifest =
        ContentManifest(
            manifestVersion = 1,
            formatVersion = 1,
            stories =
            listOf(
                StoryEntry(
                    "gece0312",
                    listOf(EpisodeEntry(1, 1, "Ayak sesleri", "gece0312/s1/b01.zip", "ab12", 2048L, 5)),
                ),
            ),
        )

    @Test
    fun manifestSurvivesRoundTrip() {
        assertEquals(manifest, StoryJson.decodeManifest(StoryJson.encodeManifest(manifest)))
    }

    @Test
    fun manifestVersionIsAlwaysWritten() {
        assertTrue(StoryJson.encodeManifest(manifest).startsWith("""{"manifestVersion":1,"""))
    }

    @Test
    fun unknownManifestVersionIsRejected() {
        val newer = StoryJson.encodeManifest(manifest.copy(manifestVersion = 2))
        assertFailsWith<UnsupportedStoryFormatException> { StoryJson.decodeManifest(newer) }
    }

    @Test
    fun brokenManifestIsRejected() {
        assertFailsWith<InvalidStoryException> { StoryJson.decodeManifest("""{"manifestVersion":1}""") }
    }
}
