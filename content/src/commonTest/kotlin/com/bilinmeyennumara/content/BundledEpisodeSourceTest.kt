package com.bilinmeyennumara.content

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.EndingInfo
import com.bilinmeyennumara.engine.model.EpisodeInfo
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.SeasonInfo
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.model.StoryJson
import com.bilinmeyennumara.engine.save.EpisodeRef
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BundledEpisodeSourceTest {
    private fun episode(storyId: String, season: Int, number: Int) = CompiledEpisode(
        formatVersion = Engine.STORY_FORMAT_VERSION,
        storyId = storyId,
        season = season,
        episode = number,
        title = "T",
        characters = listOf(CharacterDef("Selin", owner = true)),
        nodes = listOf(Node.Scene(1, "a"), Node.EndEpisode(2)),
        labels = mapOf("giris" to 0),
    )

    private val files =
        mapOf(
            "hikayeler/ornek/s1/b01.json" to StoryJson.encode(episode("ornek", 1, 1)),
            "hikayeler/ornek/s1/b02.json" to StoryJson.encode(episode("baska", 1, 2)),
            "hikayeler/ornek/hikaye.json" to StoryJson.encodeIndex(index("ornek")),
            "hikayeler/yanlis/hikaye.json" to StoryJson.encodeIndex(index("ornek")),
        )

    private fun index(storyId: String) =
        StoryIndex(Engine.STORY_FORMAT_VERSION, storyId, listOf(SeasonInfo(1, listOf(EpisodeInfo(1, "T")), listOf(EndingInfo("a", "Son")))))
    private val source = BundledEpisodeSource { path -> files[path]?.encodeToByteArray() }

    @Test
    fun readsTheEpisodeAtItsPath() = runTest {
        assertEquals("hikayeler/ornek/s2/b10.json", BundledEpisodeSource.pathOf("ornek", EpisodeRef(2, 10)))
        assertEquals(episode("ornek", 1, 1), source.episode("ornek", EpisodeRef(1, 1)))
    }

    @Test
    fun missingEpisodeIsNotYetPublished() = runTest {
        assertNull(source.episode("ornek", EpisodeRef(1, 3)))
    }

    @Test
    fun readsTheStoryIndex() = runTest {
        assertEquals("hikayeler/ornek/hikaye.json", BundledEpisodeSource.indexPathOf("ornek"))
        assertEquals(index("ornek"), source.index("ornek"))
        assertNull(source.index("yok"))
        assertFailsWith<IllegalStateException> { source.index("yanlis") }
    }

    @Test
    fun fileWithAnotherEpisodeIsAnError() = runTest {
        assertFailsWith<IllegalStateException> { source.episode("ornek", EpisodeRef(1, 2)) }
    }
}
