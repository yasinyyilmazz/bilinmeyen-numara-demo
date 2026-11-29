package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Node

/**
 * Bir bölümün akışına bakan kurallar (docs/senaryo-formati.md §8, kural 3–6, 12 ve uyarı 2).
 * Ayrıştırma hatasız bittikten sonra çalışır.
 */
internal class EpisodeValidator(file: String, private val episode: CompiledEpisode, labelLines: Map<String, Int>) {
    private val sink = DiagnosticSink(file)
    private val nodes = episode.nodes
    private val graph = FlowGraph(episode, labelLines)

    fun validate(): List<Diagnostic> {
        checkTargets()
        checkSections()
        checkReachability()
        checkChoiceGroups()
        checkEntryScene()
        checkPreviousEnding()
        warnCounts()
        return sink.all
    }

    /** Kural 3: tanımsız hedef. */
    private fun checkTargets() {
        nodes.forEach { node ->
            FlowGraph.targetsOf(node).filter { it !in episode.labels }.forEach {
                sink.error(node.line, "'$it' etiketi tanımlı değil")
            }
        }
    }

    /** Kural 4: her bölüm açıkça kapanır. */
    private fun checkSections() {
        graph.sections.forEach { section ->
            val last = nodes.getOrNull(section.end - 1)
            when {
                section.isEmpty ->
                    sink.error(
                        graph.labelLine(section.label),
                        "'${section.label}' bölümü boş; en azından bir @git ya da @bolum_sonu olmalı",
                    )

                last != null && !last.closesSection() ->
                    sink.error(
                        last.line,
                        "'${section.label}' bölümü kapanmadan bitiyor; sonuna seçim, @git, @bolum_sonu ya da @son ekleyin",
                    )
            }
        }
    }

    /** Kural 5: ulaşılamayan etiket; ayrıca hiç gelinmeyen satır uyarısı. */
    private fun checkReachability() {
        val reached = graph.reachable
        graph.sections.filter { !it.isEmpty }.forEach { section ->
            if (!reached[section.start]) {
                sink.error(graph.labelLine(section.label), "'${section.label}' etiketine hiçbir yerden gidilmiyor")
            } else {
                (section.start until section.end).firstOrNull { !reached[it] }?.let {
                    sink.warning(nodes[it].line, "bu satıra hiçbir zaman gelinmez (öncesinde bölüm kapanmış)")
                }
            }
        }
    }

    /** Kural 6: seçim grubu boyutu ve görünürlük. */
    private fun checkChoiceGroups() {
        nodes.filterIsInstance<Node.ChoiceGroup>().forEach { group ->
            if (group.options.size !in MIN_OPTIONS..MAX_OPTIONS) {
                sink.error(group.line, "seçim grubunda ${group.options.size} seçenek var; 2 ya da 3 olmalı")
            }
            if (group.options.all { it.condition != null }) {
                sink.error(group.line, "seçim grubundaki bütün seçenekler koşullu; en az biri her durumda görünmeli")
            }
        }
    }

    /** Kural 12: girişte @sahne. */
    private fun checkEntryScene() {
        val entry = graph.sections.first { it.label == CompiledEpisode.ENTRY_LABEL }
        if ((entry.start until entry.end).none { nodes[it] is Node.Scene }) {
            sink.error(nodes.firstOrNull()?.line ?: 1, "giriş bölümünde @sahne yok; bölüm bir sahneyle başlamalı")
        }
    }

    /** §6: onceki_son sadece 2. ve sonraki sezonların ilk bölümünde. */
    private fun checkPreviousEnding() {
        if (episode.season >= 2 && episode.episode == 1) return
        nodes
            .filter { node -> node.conditions().any { it.mentionsPreviousEnding() } }
            .forEach { sink.error(it.line, "'onceki_son' sadece 2. ve sonraki sezonların ilk bölümünde kullanılabilir") }
    }

    /** Uyarı 2: bölüm ölçüleri. */
    private fun warnCounts() {
        val firstLine = nodes.firstOrNull()?.line ?: 1
        val messages = nodes.count { it is Node.Message }
        val choices = nodes.count { it is Node.ChoiceGroup }
        val waits = nodes.count { it is Node.Wait }
        if (messages !in MIN_MESSAGES..MAX_MESSAGES) sink.warning(firstLine, "bölümde $messages mesaj var (60–120 önerilir)")
        if (choices !in MIN_CHOICES..MAX_CHOICES) sink.warning(firstLine, "bölümde $choices seçim grubu var (3–5 önerilir)")
        if (waits == 0) sink.warning(firstLine, "bölümde hiç @bekle yok")
        if (waits > MAX_WAITS) sink.warning(firstLine, "bölümde $waits @bekle var (en fazla 3 önerilir)")
        if (nodes.none { it is Node.PhoneMoment }) sink.warning(firstLine, "bölümde hiç @telefon_ani yok")
    }

    private companion object {
        const val MIN_OPTIONS = 2
        const val MAX_OPTIONS = 3
        const val MIN_MESSAGES = 60
        const val MAX_MESSAGES = 120
        const val MIN_CHOICES = 3
        const val MAX_CHOICES = 5
        const val MAX_WAITS = 3
    }
}

/** Bir düğümün içerdiği koşullar (@eger ve seçenek koşulları). */
internal fun Node.conditions(): List<Condition> = when (this) {
    is Node.Branch -> listOf(condition)
    is Node.ChoiceGroup -> options.mapNotNull { it.condition }
    else -> emptyList()
}

internal fun Condition.mentionsPreviousEnding(): Boolean = previousEndings().isNotEmpty()

/** Koşulda geçen `onceki_son == x` sonları. */
internal fun Condition.previousEndings(): List<String> = when (this) {
    is Condition.PreviousEnding -> listOf(endingId)
    is Condition.And -> terms.flatMap { it.previousEndings() }
    is Condition.Or -> terms.flatMap { it.previousEndings() }
    else -> emptyList()
}

/** Koşulda sorgulanan bayrak adları. */
internal fun Condition.flagNames(): Set<String> = when (this) {
    is Condition.Flag -> setOf(name)
    is Condition.And -> terms.flatMap { it.flagNames() }.toSet()
    is Condition.Or -> terms.flatMap { it.flagNames() }.toSet()
    else -> emptySet()
}
