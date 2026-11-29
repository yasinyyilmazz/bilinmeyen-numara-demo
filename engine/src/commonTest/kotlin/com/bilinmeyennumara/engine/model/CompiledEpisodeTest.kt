package com.bilinmeyennumara.engine.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CompiledEpisodeTest {
    private val episode = SampleEpisodes.everyNodeType

    @Test
    fun ownerIsTheCharacterMarkedSahip() {
        assertEquals("Deniz", episode.owner.name)
    }

    @Test
    fun entryLabelPointsToFirstNode() {
        assertEquals(0, episode.indexOf(CompiledEpisode.ENTRY_LABEL))
    }

    @Test
    fun labelsResolveToNodeIndexes() {
        assertEquals(4, episode.indexOf("kimsin"))
        assertEquals(Node.EndSeason(line = 95, endingId = "a"), episode.nodes[episode.indexOf("final")])
    }

    @Test
    fun unknownLabelFailsLoudly() {
        assertFailsWith<IllegalArgumentException> { episode.indexOf("yok") }
    }

    @Test
    fun asciiOnlyCharacterIsMarked() {
        assertEquals(true, episode.characters.single { it.name == "Ayla" }.asciiOnly)
    }
}
