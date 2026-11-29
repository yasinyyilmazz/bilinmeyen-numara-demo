package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.Node

/** Derlenmiş bir bölüm ve kaynak dosyası. Taslaklar ([draft]) yayına çıkmaz; bazı kurallar onlar için uyarıdır. */
data class CompiledFile(val path: String, val episode: CompiledEpisode, val draft: Boolean, val labelLines: Map<String, Int> = emptyMap())

/**
 * Bölümler arası kurallar (docs/senaryo-formati.md §8, kural 10 ve uyarı 3–4):
 * sezon finali ve sonlar, sonların devam notları, `onceki_son`'un önceki sezonun sonlarından birini göstermesi,
 * hiç açılmamış bayrakların sorgulanması, varlık listesi.
 *
 * @param planFor hikâye ve sezon için sezon planı (yoksa null)
 * @param registry docs/varliklar.md (yoksa null)
 */
class StoryValidator(private val planFor: (storyId: String, season: Int) -> SeasonPlan?, private val registry: AssetRegistry?) {
    fun validate(files: List<CompiledFile>): List<Diagnostic> {
        val diagnostics = mutableListOf<Diagnostic>()
        if (registry == null && files.any { !it.draft }) {
            diagnostics +=
                Diagnostic("docs/varliklar.md", 1, Diagnostic.Severity.WARNING, "varlık listesi bulunamadı; varlıklar denetlenmedi")
        }
        files.groupBy { it.episode.storyId }.values.forEach { story ->
            val ordered = story.sortedWith(compareBy({ it.episode.season }, { it.episode.episode }, { it.draft }))
            val flagsSoFar = mutableSetOf<String>()
            ordered.forEach { file ->
                val sink = DiagnosticSink(file.path)
                checkFinale(file, sink)
                checkPreviousEndings(file, sink)
                val ownFlags = flagsSetIn(file.episode)
                checkFlags(file, flagsSoFar + ownFlags, sink)
                if (!file.draft) flagsSoFar += ownFlags
                checkAssets(file, sink)
                diagnostics += sink.all
            }
        }
        return diagnostics
    }

    // ---- Kural 10: sezon finali ve sonlar ----

    private fun checkFinale(file: CompiledFile, sink: DiagnosticSink) {
        val episode = file.episode
        val endings = episode.nodes.filterIsInstance<Node.EndSeason>()
        val plan = planFor(episode.storyId, episode.season)
        if (plan == null) {
            endings.firstOrNull()?.let {
                sink.warning(it.line, "sezon planı (sezon-${episode.season}.md) bulunamadı; final kuralları denetlenmedi")
            }
            return
        }
        val isFinale = episode.episode == plan.episodeCount
        if (!isFinale) {
            endings.forEach {
                sink.error(it.line, "@son sadece sezon finalinde (bölüm ${plan.episodeCount}) kullanılabilir")
            }
            return
        }
        episode.nodes.filterIsInstance<Node.EndEpisode>().forEach {
            sink.error(it.line, "sezon finalinde @bolum_sonu kullanılmaz; her yol bir @son ile bitmeli")
        }
        val distinct = endings.map { it.endingId }.toSet()
        if (distinct.size < MIN_ENDINGS) {
            sink.error(episode.nodes.firstOrNull()?.line ?: 1, "sezon finalinde en az iki farklı @son olmalı (şu an ${distinct.size})")
        }
        endings.distinctBy { it.endingId }.forEach { end ->
            val note = plan.continuationNotes[end.endingId]
            if (note.isNullOrBlank()) {
                sink.error(end.line, "sezon planında '${end.endingId}' sonu için 2. sezon devam notu yok")
            }
        }
    }

    // ---- onceki_son: yanlış yazılmış son adı açılışı sessizce atlatmasın (D5) ----

    private fun checkPreviousEndings(file: CompiledFile, sink: DiagnosticSink) {
        val episode = file.episode
        val used = episode.nodes.flatMap { node -> node.conditions().flatMap { it.previousEndings() }.map { node.line to it } }
        if (used.isEmpty() || episode.season < 2) return
        val previous = planFor(episode.storyId, episode.season - 1)
        if (previous == null) {
            sink.warning(used.first().first, "önceki sezonun planı (sezon-${episode.season - 1}.md) bulunamadı; onceki_son denetlenmedi")
            return
        }
        used.filter { (_, id) -> id !in previous.continuationNotes }.forEach { (line, id) ->
            val known = previous.continuationNotes.keys.joinToString()
            sink.error(line, "'$id' ${episode.season - 1}. sezonun sonlarından biri değil (sonlar: $known)")
        }
    }

    // ---- Uyarı 3: açılmamış bayrak ----

    private fun flagsSetIn(episode: CompiledEpisode): Set<String> {
        val fromNodes = episode.nodes.filterIsInstance<Node.SetFlag>().filter { it.value }.map { it.name }
        val fromOptions =
            episode.nodes
                .filterIsInstance<Node.ChoiceGroup>()
                .flatMap { group -> group.options.flatMap { it.effects } }
                .filterIsInstance<Effect.SetFlag>()
                .filter { it.value }
                .map { it.name }
        return (fromNodes + fromOptions).toSet()
    }

    private fun checkFlags(file: CompiledFile, known: Set<String>, sink: DiagnosticSink) {
        file.episode.nodes.forEach { node ->
            node.conditions().flatMap { it.flagNames() }.toSet().filter { it !in known }.forEach {
                sink.warning(node.line, "'$it' bayrağı bu bölüme kadar hiç açılmıyor (yazım hatası olabilir)")
            }
        }
    }

    // ---- Uyarı 4 → hata: varlık listesi ----

    private fun checkAssets(file: CompiledFile, sink: DiagnosticSink) {
        val reg = registry ?: return
        AssetRegistry
            .referencesOf(file.episode)
            .filter { !reg.contains(file.episode.storyId, it.type, it.id) }
            .distinctBy { it.type to it.id }
            .forEach { ref ->
                val message = "varlık listesinde yok: ${ref.type} '${ref.id}' (docs/varliklar.md'ye ekleyin)"
                // Taslaklar için uyarı; yayına çıkacak bölüm için hata.
                if (file.draft) sink.warning(ref.line, message) else sink.error(ref.line, message)
            }
        // Delil ekranı (E6) dokunulan yerin bölgede olup olmadığını koordinattan anlar.
        file.episode.nodes
            .filterIsInstance<Node.Evidence>()
            .filter { reg.contains(file.episode.storyId, "bolge", "${it.photoId}/${it.regionId}") }
            .filter { reg.region(file.episode.storyId, "${it.photoId}/${it.regionId}") == null }
            .forEach { node ->
                val message =
                    "delil bölgesinin koordinatı yok: '${node.photoId}/${node.regionId}' " +
                        "(varliklar.md not sütununa alan=x,y,genişlik,yükseklik)"
                if (file.draft) sink.warning(node.line, message) else sink.error(node.line, message)
            }
        checkDescriptions(file, reg, sink)
    }

    /**
     * Ekran okuyucu (E9 §6): okunan her görselin, bölgenin ve galeri durumunun betimlemesi olmalı; yayında eksikse hata,
     * taslakta uyarı. Çok uzun betimleme her zaman hata.
     */
    private fun checkDescriptions(file: CompiledFile, reg: AssetRegistry, sink: DiagnosticSink) {
        AssetRegistry
            .describedReferencesOf(file.episode)
            .filter { reg.contains(file.episode.storyId, it.type, it.id) }
            .distinctBy { it.type to it.id }
            .forEach { ref ->
                val description = reg.description(file.episode.storyId, ref.type, ref.id)
                when {
                    description == null -> {
                        val message = "betimleme yok: ${ref.type} '${ref.id}' (varliklar.md not sütununa betimleme=\"…\")"
                        if (file.draft) sink.warning(ref.line, message) else sink.error(ref.line, message)
                    }

                    description.length > AssetRegistry.MAX_DESCRIPTION -> {
                        val limit = AssetRegistry.MAX_DESCRIPTION
                        sink.error(ref.line, "betimleme çok uzun: ${ref.type} '${ref.id}' (${description.length} > $limit)")
                    }
                }
            }
    }

    private companion object {
        const val MIN_ENDINGS = 2
    }
}
