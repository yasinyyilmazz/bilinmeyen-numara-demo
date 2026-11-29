package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Subject

/**
 * Bir bölümün dallanma haritası (C5): her etiket bölümü bir kutu, her geçiş bir ok.
 * Çıktı GitHub'ın kendiliğinden çizdiği bir Mermaid diyagramıdır (```mermaid bloğu).
 *
 * Kutuda: etiket adı, ilk mesajdan kısa alıntı, mesaj/bekleme/telefon anı sayısı.
 * Oklarda: seçenek metni, @eger koşulu, delil bulunması, cevap gelmezse (@gecikme).
 */
class BranchMap(private val episode: CompiledEpisode, labelLines: Map<String, Int>) {
    private val graph = FlowGraph(episode, labelLines)
    private val nodes = episode.nodes

    fun toMarkdown(sourcePath: String): String = buildString {
        appendLine("# ${episode.storyId} · sezon ${episode.season} · bölüm ${episode.episode} — ${episode.title}")
        appendLine()
        appendLine("> Bu dosya `storyc --harita` ile `$sourcePath` dosyasından üretilir; elle düzenlenmez.")
        appendLine()
        appendLine("```mermaid")
        append(toMermaid())
        appendLine("```")
    }

    fun toMermaid(): String = buildString {
        appendLine("flowchart TD")
        graph.sections.filter { !it.isEmpty }.forEach { section -> appendLine("    ${box(section)}") }
        graph.sections.filter { !it.isEmpty }.forEach { section -> edges(section).forEach { appendLine("    $it") } }
        endings().forEach { appendLine("    $it") }
    }

    private fun id(label: String) = "n_$label"

    private fun box(section: FlowGraph.Section): String {
        val range = nodes.subList(section.start, section.end)
        val firstMessage = range.filterIsInstance<Node.Message>().firstOrNull()?.text?.let { quote(it) }
        val counts =
            listOfNotNull(
                range.count { it is Node.Message }.let { "$it mesaj" },
                range.count { it is Node.Wait }.takeIf { it > 0 }?.let { "$it bekleme" },
                range.count { it is Node.PhoneMoment }.takeIf { it > 0 }?.let { "telefon anı" },
            ).joinToString(" · ")
        val lines = listOfNotNull(section.label, firstMessage, counts)
        return "${id(section.label)}[\"${lines.joinToString("<br/>") { escape(it) }}\"]"
    }

    /** İlk mesajdan kısa alıntı; uzunsa son tam kelimede kesilir. */
    private fun quote(text: String): String {
        if (text.length <= SNIPPET) return "«$text»"
        val cut = text.take(SNIPPET)
        return "«" + cut.substringBeforeLast(' ', cut).trimEnd() + "…»"
    }

    private fun edges(section: FlowGraph.Section): List<String> {
        val from = id(section.label)
        return nodes.subList(section.start, section.end).flatMap { node ->
            when (node) {
                is Node.ChoiceGroup ->
                    node.options.map { arrow(from, it.target, it.text + (it.condition?.let { c -> " (eğer ${render(c)})" } ?: "")) } +
                        listOfNotNull(node.timeout?.let { arrow(from, it.target, "cevap yok: ${duration(it.seconds)}", dotted = true) })

                is Node.Goto -> listOf(arrow(from, node.target, null))

                is Node.Branch -> listOf(arrow(from, node.target, "eğer ${render(node.condition)}", dotted = true))

                is Node.Evidence -> listOf(arrow(from, node.target, "delil: ${node.regionId}", dotted = true))

                is Node.EndEpisode -> listOf("$from --> bolum_sonu")

                is Node.EndSeason -> listOf("$from --> son_${node.endingId}")

                else -> emptyList()
            }
        }
    }

    private fun arrow(from: String, target: String, label: String?, dotted: Boolean = false): String {
        val line = if (dotted) "-.->" else "-->"
        return if (label == null) "$from $line ${id(target)}" else "$from $line|\"${escape(label)}\"| ${id(target)}"
    }

    private fun endings(): List<String> {
        val result = mutableListOf<String>()
        if (nodes.any { it is Node.EndEpisode }) result += "bolum_sonu([\"Bölüm sonu\"])"
        nodes.filterIsInstance<Node.EndSeason>().map { it.endingId }.distinct().forEach {
            result += "son_$it{{\"Son: ${escape(it)}\"}}"
        }
        return result
    }

    private fun duration(seconds: Int): String = when {
        seconds % SECONDS_PER_HOUR == 0 -> "${seconds / SECONDS_PER_HOUR}sa"
        seconds % SECONDS_PER_MINUTE == 0 -> "${seconds / SECONDS_PER_MINUTE}dk"
        else -> "${seconds}sn"
    }

    companion object {
        private const val SNIPPET = 28
        private const val SECONDS_PER_MINUTE = 60
        private const val SECONDS_PER_HOUR = 3600

        /** Mermaid metninde sorun çıkaran karakterler. */
        fun escape(text: String): String = text.replace("\"", "#quot;").replace("<", "#lt;").replace(">", "#gt;")

        /** Koşulu senaryo dilindeki hâliyle yazar: `kutuyu_acti ve guven >= 7`. */
        fun render(condition: Condition): String = when (condition) {
            is Condition.Flag -> (if (condition.negated) "!" else "") + condition.name

            is Condition.Compare -> {
                val subject = if (condition.subject == Subject.TRUST) "guven" else "sarj"
                "$subject ${condition.op.symbol} ${condition.value}"
            }

            is Condition.PreviousEnding -> "onceki_son == ${condition.endingId}"

            is Condition.And -> condition.terms.joinToString(" ve ") { render(it) }

            is Condition.Or -> condition.terms.joinToString(" veya ") { render(it) }
        }
    }
}
