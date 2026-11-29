package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Node

/**
 * Bir bölümün akış grafiği: etiket bölümleri, her düğümden sonra gidilebilecek düğümler ve
 * girişten erişilebilen düğümler. Bölümler arasında kendiliğinden geçiş yoktur (§5).
 */
internal class FlowGraph(private val episode: CompiledEpisode, private val labelLines: Map<String, Int>) {
    /** Bir etiketin yönettiği düğüm aralığı: [start, end). Boş bölümde start == end. */
    data class Section(val label: String, val start: Int, val end: Int) {
        val isEmpty: Boolean get() = start == end
    }

    private val nodes = episode.nodes

    val sections: List<Section> =
        episode.labels.entries
            .sortedWith(compareBy({ it.value }, { labelLines[it.key] ?: 0 }))
            .let { ordered ->
                ordered.mapIndexed { i, (label, start) -> Section(label, start, ordered.getOrNull(i + 1)?.value ?: nodes.size) }
            }

    /** Girişten (0. düğüm) erişilebilen düğümler. */
    val reachable: BooleanArray by lazy {
        val reached = BooleanArray(nodes.size)
        val queue = ArrayDeque(listOfNotNull(0.takeIf { nodes.isNotEmpty() }))
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            if (reached[i]) continue
            reached[i] = true
            queue.addAll(successors(i))
        }
        reached
    }

    fun labelLine(label: String): Int = labelLines[label] ?: nodes.firstOrNull()?.line ?: 1

    private fun sectionEnd(index: Int): Int = sections.last { it.start <= index && index < it.end }.end

    private fun successors(index: Int): List<Int> {
        val node = nodes[index]
        val jumps = targetsOf(node).mapNotNull { episode.labels[it] }.filter { it < nodes.size }
        val next = (index + 1).takeIf { it < sectionEnd(index) }
        return when (node) {
            is Node.Goto, is Node.ChoiceGroup -> jumps
            is Node.EndEpisode, is Node.EndSeason -> emptyList()
            else -> jumps + listOfNotNull(next)
        }
    }

    companion object {
        /** Bir düğümün atlayabileceği etiketler. */
        fun targetsOf(node: Node): List<String> = when (node) {
            is Node.Goto -> listOf(node.target)
            is Node.Branch -> listOf(node.target)
            is Node.Evidence -> listOf(node.target)
            is Node.ChoiceGroup -> node.options.map { it.target } + listOfNotNull(node.timeout?.target)
            else -> emptyList()
        }
    }
}

/** Bir etiket bölümünü kapatan düğümler (§5). */
internal fun Node.closesSection(): Boolean =
    this is Node.ChoiceGroup || this is Node.Goto || this is Node.EndEpisode || this is Node.EndSeason
