package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Format belgesindeki örnek dosya (docs/ornekler/ornek.numara) hatasız derlenmeli (§11). */
class ExampleFileTest {
    private val result = NumaraParser("ornek.numara").parse(repoFile("docs/ornekler/ornek.numara").readText(Charsets.UTF_8))

    @Test
    fun exampleCompilesWithoutErrors() {
        assertTrue(!result.hasErrors, result.diagnostics.joinToString("\n"))
    }

    @Test
    fun exampleUsesEveryNodeTypeAllowedOutsideAFinale() {
        val found = result.episode!!.nodes.map { it::class.simpleName }.toSet()
        // EndSeason sadece finalde kullanılabildiği için örnekte yok (format belgesi §11).
        val expected =
            setOf(
                "Message", "ChoiceGroup", "Goto", "Branch", "EndEpisode", "Wait", "Pause", "Scene", "PhoneMoment",
                "Music", "Sound", "VisualEffect", "SetFlag", "TrustChange", "BatteryChange", "Evidence", "GalleryChange",
            )
        assertEquals(expected, found)
    }

    @Test
    fun exampleHasTimeoutAndConditionalOption() {
        val choices = result.episode!!.nodes.filterIsInstance<Node.ChoiceGroup>()
        assertTrue(choices.any { it.timeout != null })
        assertTrue(choices.flatMap { it.options }.any { it.condition != null })
    }
}
