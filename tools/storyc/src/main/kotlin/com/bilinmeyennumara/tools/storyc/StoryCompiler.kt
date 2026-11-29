package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.ContentManifest
import com.bilinmeyennumara.engine.model.EndingInfo
import com.bilinmeyennumara.engine.model.EpisodeInfo
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Region
import com.bilinmeyennumara.engine.model.SeasonInfo
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.model.StoryJson
import java.io.File

/** Bir klasörün derleme özeti. Paketleme istendiyse ve hatasızsa [manifest] doludur. [published]: hatasız yayın bölümleri. */
data class CompileSummary(
    val compiled: Int,
    val drafts: Int,
    val diagnostics: List<Diagnostic>,
    val manifest: ContentManifest? = null,
    val published: List<CompiledFile> = emptyList(),
) {
    val errorCount: Int get() = diagnostics.count { it.severity == Diagnostic.Severity.ERROR }
    val warningCount: Int get() = diagnostics.count { it.severity == Diagnostic.Severity.WARNING }
}

/**
 * `stories/` klasörünü derler ve doğrular:
 * 1. her `.numara` dosyası ayrıştırılır (C3) ve bölüm içi kurallarla doğrulanır (C4, [EpisodeValidator]);
 * 2. hatasız bölümler hikâye bazında birlikte doğrulanır (C4, [StoryValidator]: final, sonlar, bayraklar, varlıklar);
 * 3. hiç hatası olmayan yayın dosyaları `<çıktı>/<hikaye>/s<sezon>/b<nn>.json` olarak yazılır.
 *
 * `bNN.numara` biçiminde olmayan dosyalar (ör. `b01-ornek.numara`) taslaktır: denetlenir ama JSON üretilmez.
 *
 * @param registryFile docs/varliklar.md (yoksa varlıklar denetlenmez, uyarı verilir)
 * @param mapsRoot verilirse hatasız her bölümün dallanma haritası `<mapsRoot>/<hikaye>/s<n>/<dosya>.md` olarak yazılır (C5)
 * @param packaging verilirse hatasız yayın bölümleri paketlenir ve manifest yazılır (C6)
 */
class StoryCompiler(
    private val sourceRoot: File,
    private val outputRoot: File,
    private val registryFile: File? = File(sourceRoot.absoluteFile.parentFile, "docs/varliklar.md"),
    private val mapsRoot: File? = null,
    private val packaging: PackagingOptions? = null,
) {
    fun compileAll(): CompileSummary {
        val diagnostics = mutableListOf<Diagnostic>()
        val candidates = mutableListOf<CompiledFile>()
        numaraFiles().forEach { file ->
            val relative = file.relativeTo(sourceRoot).invariantSeparatorsPath
            val draft = !PUBLISHED_NAME.matches(file.name)
            val fileDiagnostics = checkFile(file, relative, draft)
            diagnostics += fileDiagnostics.diagnostics
            fileDiagnostics.episode?.let { candidates += CompiledFile(relative, it, draft, fileDiagnostics.labelLines) }
        }
        val registry = registryFile?.takeIf { it.isFile }?.let { AssetRegistry.parse(it.readText(Charsets.UTF_8)) }
        diagnostics += StoryValidator(::planFor, registry).validate(candidates)

        val failed = diagnostics.filter { it.severity == Diagnostic.Severity.ERROR }.map { it.file }.toSet()
        val published =
            candidates
                .filter { !it.draft && it.path !in failed }
                .map { it.copy(episode = it.episode.withRegions(registry)) }
        published.forEach { write(it.episode) }
        writeIndex(published, registry)
        mapsRoot?.let { root -> candidates.filter { it.path !in failed }.forEach { writeMap(root, it) } }
        val packed = packaging?.let { Packager(it.assetsRoot, it.allowMissingAssets).pack(published, it.outputRoot) }
        diagnostics += packed?.diagnostics.orEmpty()
        return CompileSummary(published.size, candidates.count { it.draft }, diagnostics, packed?.manifest, published)
    }

    private fun numaraFiles(): List<File> = sourceRoot
        .walkTopDown()
        .filter { it.isFile && it.extension == "numara" }
        .sortedBy { it.path }
        .toList()

    /** Ayrıştırma + bölüm içi doğrulama + (yayın dosyası ise) yol kontrolü. Hata varsa bölüm null döner. */
    private fun checkFile(file: File, relative: String, draft: Boolean): ParseResult {
        val parsed = NumaraParser(relative).parse(file.readText(Charsets.UTF_8))
        val episode = parsed.episode ?: return parsed
        val more =
            EpisodeValidator(relative, episode, parsed.labelLines).validate() +
                if (draft) emptyList() else pathDiagnostics(relative, episode)
        val all = parsed.diagnostics + more
        val ok = all.none { it.severity == Diagnostic.Severity.ERROR }
        return ParseResult(episode.takeIf { ok }, all, parsed.labelLines)
    }

    private val plans = mutableMapOf<Pair<String, Int>, SeasonPlan?>()

    private fun planFor(storyId: String, season: Int): SeasonPlan? = plans.getOrPut(storyId to season) {
        File(sourceRoot, "$storyId/sezon-$season.md").takeIf { it.isFile }?.let { SeasonPlan.parse(it.readText(Charsets.UTF_8)) }
    }

    private fun writeMap(root: File, file: CompiledFile) {
        val target = File(root, file.path.removeSuffix(".numara") + ".md")
        target.parentFile.mkdirs()
        target.writeText(BranchMap(file.episode, file.labelLines).toMarkdown("stories/${file.path}"), Charsets.UTF_8)
    }

    /**
     * Her hikâyenin dizini (`<çıktı>/<hikaye>/hikaye.json`; hikâye kartı ve sonlar koleksiyonu, E6): yayındaki sezonlar ve
     * bölümler; finali yayında olan sezonun planındaki sonlar (gizliler sonda). Finali çıkmamış sezonun sonları yazılmaz.
     */
    private fun writeIndex(published: List<CompiledFile>, registry: AssetRegistry?) {
        published.map { it.episode }.groupBy { it.storyId }.forEach { (storyId, episodes) ->
            val seasons =
                episodes.groupBy { it.season }.toSortedMap().map { (season, inSeason) ->
                    val finale = planFor(storyId, season)?.takeIf { plan -> inSeason.any { it.episode == plan.episodeCount } }
                    SeasonInfo(
                        season,
                        inSeason.sortedBy { it.episode }.map { EpisodeInfo(it.episode, it.title) },
                        finale?.endings.orEmpty().sortedBy { it.hidden }.map { EndingInfo(it.id, it.title, it.hidden) },
                    )
                }
            val target = File(outputRoot, "$storyId/$INDEX_FILE")
            target.parentFile.mkdirs()
            val descriptions = registry?.let { reg -> descriptionsOf(storyId, episodes, reg) }.orEmpty()
            val doors = registry?.let { reg -> doorsOf(storyId, episodes, reg) }.orEmpty()
            target.writeText(
                StoryJson.encodeIndex(StoryIndex(Engine.STORY_FORMAT_VERSION, storyId, seasons, descriptions, doors)),
                Charsets.UTF_8,
            )
        }
    }

    private fun write(episode: CompiledEpisode) {
        val target = File(outputRoot, expectedPath(episode).replace(".numara", ".json"))
        target.parentFile.mkdirs()
        target.writeText(StoryJson.encode(episode), Charsets.UTF_8)
    }

    companion object {
        private val PUBLISHED_NAME = Regex("b\\d{2}\\.numara")

        /** Hikâye dizininin dosya adı (çıktı klasöründe, hikâye klasörünün içinde). */
        const val INDEX_FILE = "hikaye.json"

        /** Bir bölümün `stories/` altındaki beklenen yolu: `<hikaye>/s<sezon>/b<nn>.numara`. */
        fun expectedPath(episode: CompiledEpisode): String =
            "${episode.storyId}/s${episode.season}/b${episode.episode.toString().padStart(2, '0')}.numara"

        /** Kural 1: yayınlanacak dosyanın yolu başlıkla uyuşmalı. */
        fun pathDiagnostics(relativePath: String, episode: CompiledEpisode): List<Diagnostic> {
            val expected = expectedPath(episode)
            if (relativePath == expected) return emptyList()
            val message = "dosya yolu başlıkla uyuşmuyor; @hikaye/@sezon/@bolum'e göre beklenen: $expected"
            return listOf(Diagnostic(relativePath, 1, Diagnostic.Severity.ERROR, message))
        }
    }
}

/** Paketleme seçenekleri (C6). */
data class PackagingOptions(val outputRoot: File, val assetsRoot: File?, val allowMissingAssets: Boolean = false)

/** Yayındaki bölümlerin ekran okuyucuda okunan varlıklarının betimlemeleri (E9): kimlik → betimleme, kimliğe göre sıralı. */
private fun descriptionsOf(storyId: String, episodes: List<CompiledEpisode>, registry: AssetRegistry): Map<String, String> = episodes
    .flatMap { AssetRegistry.describedReferencesOf(it) }
    .mapNotNull { ref -> registry.description(storyId, ref.type, ref.id)?.let { ref.id to it } }
    .sortedBy { it.first }
    .toMap()

/** Yayındaki bölümlerin telefon anı odalarından kapı aralığı tanımlı olanlar (I2). */
private fun doorsOf(storyId: String, episodes: List<CompiledEpisode>, registry: AssetRegistry): Map<String, Region> = episodes
    .flatMap { AssetRegistry.referencesOf(it) }
    .filter { it.type == "oda" }
    .mapNotNull { ref -> registry.door(storyId, ref.id)?.let { ref.id to it } }
    .sortedBy { it.first }
    .toMap()

/** Delil düğümlerine varlık listesindeki bölge koordinatlarını ekler (liste yoksa bölüm olduğu gibi kalır). */
private fun CompiledEpisode.withRegions(registry: AssetRegistry?): CompiledEpisode = if (registry == null) {
    this
} else {
    copy(
        nodes = nodes.map { node ->
            if (node is Node.Evidence) node.copy(region = registry.region(storyId, "${node.photoId}/${node.regionId}")) else node
        },
    )
}
