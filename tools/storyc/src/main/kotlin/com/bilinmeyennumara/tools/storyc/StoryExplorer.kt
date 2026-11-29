package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.play.EpisodePlayer
import com.bilinmeyennumara.engine.play.PlayEvent
import com.bilinmeyennumara.engine.play.Step
import com.bilinmeyennumara.engine.play.WaitSettings
import com.bilinmeyennumara.engine.play.WaitTimer
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.datetime.TimeZone

/**
 * Otomatik oynatma (D7): bir hikâyenin yayın bölümlerini gerçek motorla, 1. sezonun 1. bölümünden başlayarak oynatır.
 * Her seçim seçeneği, her delil cevabı (buldu/bulamadı) ve her `@gecikme` süre aşımı ayrı bir yol olarak denenir;
 * beklemelerde saat bitiş anına ileri alınır; bölüm ve sezon sonlarında sıradaki bölüme geçilir.
 *
 * Aynı karar anına aynı durumla (bayraklar, güven, şarj, Arşiv, sonlar) ikinci kez gelinmez; yol sayısı bu yüzden patlamaz.
 *
 * Bulduğu: alınabilen sonlar, hiçbir yolda gösterilmeyen satırlar (uyarı), oynatma sırasında çıkan hatalar (hata).
 */
class StoryExplorer(
    files: List<CompiledFile>,
    private val maxDecisions: Int = DEFAULT_MAX_DECISIONS,
    private val maxSteps: Int = DEFAULT_MAX_STEPS,
) {
    private val byRef = files.associateBy { EpisodeRef(it.episode.season, it.episode.episode) }
    private val storyId = files.firstOrNull()?.episode?.storyId.orEmpty()

    fun explore(): Exploration {
        val waits = WaitTimer(WaitSettings(TimeZone.UTC))
        val players = byRef.mapValues { EpisodePlayer(it.value.episode, waits) }
        val first = players[StoryProgress().nextEpisode()]
            ?: return Exploration(
                storyId,
                0,
                emptyMap(),
                emptySet(),
                listOf(note("1. sezonun 1. bölümü yayında değil; otomatik oynatma yapılmadı")),
            )
        val walk = Walk(byRef, players, maxDecisions, maxSteps)
        val complete = walk.run(Branch(first.begin(StoryProgress()), START_MILLIS))
        val unreached = if (complete) unreached(walk.visited) else listOf(note("$maxDecisions karar anında durduruldu; sonuçlar eksik"))
        return Exploration(storyId, walk.decisions, walk.endings, walk.eventKinds, walk.problems.toList() + unreached)
    }

    /** Görünür olup hiçbir yolda gösterilmeyen düğümler. */
    private fun unreached(visited: Map<EpisodeRef, Set<Int>>): List<Diagnostic> = byRef.flatMap { (ref, file) ->
        val seen = visited[ref].orEmpty()
        file.episode.nodes.withIndex()
            .filter { (index, node) -> node.isVisible() && index !in seen }
            .map { (_, node) -> Diagnostic(file.path, node.line, Diagnostic.Severity.WARNING, UNREACHED) }
    }

    private fun note(message: String) = Diagnostic(storyId, 1, Diagnostic.Severity.WARNING, message)

    companion object {
        const val DEFAULT_MAX_DECISIONS = 200_000
        const val DEFAULT_MAX_STEPS = 100_000

        /** Oynatmanın başladığı an (sabit: sonuç her çalıştırmada aynı olsun). 2027-01-15 08:00 UTC. */
        const val START_MILLIS = 1_800_000_000_000L
        const val UNREACHED = "otomatik oynatmada hiçbir yolda gösterilmedi (koşullar bu satıra izin vermiyor olabilir)"

        /** Yayın bölümlerini hikâye hikâye oynatır. */
        fun exploreAll(published: List<CompiledFile>): List<Exploration> =
            published.groupBy { it.episode.storyId }.toSortedMap().values.map { StoryExplorer(it).explore() }
    }
}

/** Bir hikâyenin otomatik oynatma sonucu. */
data class Exploration(
    val storyId: String,
    /** Denenen farklı karar anı (seçim, delil) sayısı. */
    val decisions: Int,
    /** Sezon → alınabilen sonlar. */
    val endings: Map<Int, Set<String>>,
    /** Oynatmada görülen olay türleri. */
    val eventKinds: Set<String>,
    val diagnostics: List<Diagnostic>,
) {
    fun summary(): String {
        val ends = endings.entries.joinToString("; ") { (season, ids) -> "$season. sezon sonları: ${ids.joinToString()}" }
        return "oynatma: $storyId, $decisions karar anı" + if (ends.isEmpty()) "" else "; $ends"
    }
}

/** Oynatılacak bir yol: ilerleme ve o anki saat. */
private data class Branch(val progress: StoryProgress, val now: Long) {
    val ref: EpisodeRef get() = progress.position?.let { EpisodeRef(it.season, it.episode) } ?: error("Konum yok")
}

/** Bir karar anının kimliği: oyuncunun geçmişi ve saat dışında akışı etkileyen her şey. */
private data class DecisionKey(
    val position: Any?,
    val flags: Set<String>,
    val trust: Int,
    val battery: Int?,
    val gallery: Map<String, String>,
    val endings: Map<Int, String>,
)

private fun StoryProgress.decisionKey() =
    DecisionKey(position, flags, trust, battery, gallery, endings.associate { it.season to it.endingId })

/** Akışı değiştiren ama oyuncuya görünmeyen düğümler; kalanlar bir olay üretir. */
private fun Node.isVisible(): Boolean = this !is Node.Goto && this !is Node.Branch && this !is Node.SetFlag && this !is Node.TrustChange

private class Walk(
    private val byRef: Map<EpisodeRef, CompiledFile>,
    private val players: Map<EpisodeRef, EpisodePlayer>,
    private val maxDecisions: Int,
    private val maxSteps: Int,
) {
    val visited = mutableMapOf<EpisodeRef, MutableSet<Int>>()
    val endings = sortedMapOf<Int, MutableSet<String>>()
    val eventKinds = sortedSetOf<String>()
    val problems = linkedSetOf<Diagnostic>()
    private val seen = mutableSetOf<DecisionKey>()
    private val pending = ArrayDeque<Branch>()

    val decisions: Int get() = seen.size

    /** Bütün yolları oynatır; karar sınırına takılırsa false döner. */
    fun run(start: Branch): Boolean {
        pending += start
        while (pending.isNotEmpty() && seen.size < maxDecisions) follow(pending.removeLast())
        return pending.isEmpty()
    }

    /** Bir yolu bir karar anına ya da hikâyenin sonuna kadar oynatır. */
    private fun follow(start: Branch) {
        var current: Branch? = start
        var steps = 0
        while (current != null) {
            val branch = current
            current =
                try {
                    check(++steps <= maxSteps) { "sonsuz döngü: akış $maxSteps adımda bir karar anına ya da sona gelmedi" }
                    advance(branch)
                } catch (e: IllegalStateException) {
                    problem(branch, e)
                } catch (e: IllegalArgumentException) {
                    problem(branch, e)
                }
        }
    }

    /** Bir adım oynatır. Akış sürüyorsa devamını döner; karar anında (yollar kuyruğa eklenir) ya da hikâye bitince null. */
    private fun advance(branch: Branch): Branch? {
        val ref = branch.ref
        val player = players.getValue(ref)
        val step = player.next(branch.progress, branch.now)
        record(ref, step)
        val after = step.progress.copy(history = emptyList())
        return when (val event = step.event) {
            is PlayEvent.Waiting -> Branch(after, event.untilEpochMillis)

            is PlayEvent.AwaitChoice -> decide(after) {
                event.options.map { Branch(player.choose(after, it.index, branch.now), branch.now) } +
                    listOfNotNull(event.deadlineEpochMillis?.let { Branch(after, it) })
            }

            is PlayEvent.AwaitEvidence -> decide(after) { listOf(true, false).map { Branch(player.answerEvidence(after, it), branch.now) } }

            is PlayEvent.SeasonEnded -> {
                endings.getOrPut(ref.season) { sortedSetOf() } += event.endingId
                nextEpisode(after, branch.now)
            }

            PlayEvent.EpisodeEnded -> nextEpisode(after, branch.now)

            else -> Branch(after, branch.now)
        }
    }

    private fun record(ref: EpisodeRef, step: Step) {
        eventKinds += step.event::class.simpleName.orEmpty()
        step.nodeIndex?.let { visited.getOrPut(ref) { mutableSetOf() } += it }
    }

    /** Karar anı: daha önce aynı durumla gelinmediyse bütün cevapları kuyruğa ekler. Akış burada durur. */
    private fun decide(progress: StoryProgress, options: () -> List<Branch>): Branch? {
        if (seen.add(progress.decisionKey())) pending += options()
        return null
    }

    private fun nextEpisode(progress: StoryProgress, now: Long): Branch? = players[progress.nextEpisode()]?.let {
        Branch(it.begin(progress), now)
    }

    private fun problem(branch: Branch, e: RuntimeException): Branch? {
        val file = byRef[branch.ref]
        val line = branch.progress.position?.let { file?.episode?.nodes?.getOrNull(it.nodeIndex)?.line } ?: 1
        problems += Diagnostic(file?.path.orEmpty(), line, Diagnostic.Severity.ERROR, "otomatik oynatmada hata: ${e.message}")
        return null
    }
}
