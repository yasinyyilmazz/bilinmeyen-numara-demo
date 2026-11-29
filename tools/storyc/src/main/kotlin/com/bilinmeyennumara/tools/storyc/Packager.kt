package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.ContentManifest
import com.bilinmeyennumara.engine.model.EpisodeEntry
import com.bilinmeyennumara.engine.model.StoryEntry
import com.bilinmeyennumara.engine.model.StoryJson
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Paketleme sonucu. Hata varsa [manifest] null'dır ve manifest dosyası yazılmaz. */
data class PackResult(val manifest: ContentManifest?, val diagnostics: List<Diagnostic>)

/**
 * Yayın bölümlerini paketler (C6). Her bölüm için `<hikaye>/s<n>/b<nn>.zip`:
 * - `bolum.json` — derlenmiş bölüm
 * - `varliklar/<tür>/<dosya>` — bölümün kullandığı görsel ve sesler
 *
 * Varlık dosyaları `<assetsRoot>/<hikaye>/<tür>/<kimlik>.<uzantı>` (ortak olanlar `<assetsRoot>/_ortak/...`)
 * altında aranır; `foto/bölge` ve `öğe/durum` gibi kimliklerde `/` yerine `__` kullanılır.
 * Paketler aynı girdiden her zaman bayt bayt aynı üretilir (sıralı girdiler, sabit zaman damgası).
 *
 * @param allowMissingAssets geliştirme için: eksik varlık hata değil uyarı olur, paket varlıksız üretilir
 */
class Packager(private val assetsRoot: File?, private val allowMissingAssets: Boolean = false) {
    fun pack(files: List<CompiledFile>, outputRoot: File): PackResult {
        val diagnostics = mutableListOf<Diagnostic>()
        val entries =
            files
                .filter { !it.draft }
                .sortedWith(compareBy({ it.episode.storyId }, { it.episode.season }, { it.episode.episode }))
                .mapNotNull { file -> packOne(file, outputRoot, diagnostics) }
        val hasErrors = diagnostics.any { it.severity == Diagnostic.Severity.ERROR }
        if (hasErrors) return PackResult(null, diagnostics)
        val manifest =
            ContentManifest(
                manifestVersion = ContentManifest.CURRENT_VERSION,
                formatVersion = Engine.STORY_FORMAT_VERSION,
                stories = entries.groupBy { it.first }.map { (story, list) -> StoryEntry(story, list.map { it.second }) },
            )
        outputRoot.mkdirs()
        File(outputRoot, MANIFEST_NAME).writeText(StoryJson.encodeManifest(manifest), Charsets.UTF_8)
        return PackResult(manifest, diagnostics)
    }

    private fun packOne(file: CompiledFile, outputRoot: File, diagnostics: MutableList<Diagnostic>): Pair<String, EpisodeEntry>? {
        val episode = file.episode
        val sink = DiagnosticSink(file.path)
        val assets = resolveAssets(episode, sink)
        diagnostics += sink.all
        if (sink.hasErrors) return null
        val bytes = zip(episode, assets)
        val relative = StoryCompiler.expectedPath(episode).replace(".numara", ".zip")
        File(outputRoot, relative).apply { parentFile.mkdirs() }.writeBytes(bytes)
        val entry = EpisodeEntry(episode.season, episode.episode, episode.title, relative, sha256(bytes), bytes.size.toLong(), assets.size)
        return episode.storyId to entry
    }

    /** Pakete girecek varlıklar: zip içindeki yol → kaynak dosya. */
    private fun resolveAssets(episode: CompiledEpisode, sink: DiagnosticSink): Map<String, File> {
        val result = sortedMapOf<String, File>()
        AssetRegistry
            .referencesOf(episode)
            .filter { it.type in FILE_EXTENSIONS }
            .distinctBy { it.type to it.id }
            .forEach { ref ->
                val name = ref.id.replace("/", "__")
                val candidates = findCandidates(episode.storyId, ref.type, name)
                when {
                    candidates.size == 1 -> result["varliklar/${ref.type}/${candidates.single().name}"] = candidates.single()

                    candidates.size > 1 ->
                        sink.error(ref.line, "${ref.type} '${ref.id}' için birden fazla dosya var: ${candidates.joinToString { it.name }}")

                    allowMissingAssets -> sink.warning(ref.line, "varlık dosyası yok, paket onsuz üretildi: ${ref.type} '${ref.id}'")

                    else -> sink.error(
                        ref.line,
                        "varlık dosyası bulunamadı: ${ref.type} '${ref.id}' (${expectedLocation(episode, ref.type, name)})",
                    )
                }
            }
        return result
    }

    private fun findCandidates(storyId: String, type: String, name: String): List<File> {
        val root = assetsRoot ?: return emptyList()
        val allowed = FILE_EXTENSIONS.getValue(type)
        return listOf(storyId, SHARED)
            .map { File(root, "$it/$type") }
            .flatMap { dir -> allowed.map { File(dir, "$name.$it") } }
            .filter { it.isFile }
    }

    private fun expectedLocation(episode: CompiledEpisode, type: String, name: String): String =
        "${assetsRoot?.path ?: "<varlık klasörü>"}/${episode.storyId}/$type/$name.{${FILE_EXTENSIONS.getValue(type).joinToString(",")}}"

    private fun zip(episode: CompiledEpisode, assets: Map<String, File>): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            fun put(path: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(path).apply { time = FIXED_TIME })
                zip.write(data)
                zip.closeEntry()
            }
            put(EPISODE_ENTRY, StoryJson.encode(episode).toByteArray(Charsets.UTF_8))
            assets.forEach { (path, file) -> put(path, file.readBytes()) }
        }
        return buffer.toByteArray()
    }

    companion object {
        const val MANIFEST_NAME = "manifest.json"
        const val EPISODE_ENTRY = "bolum.json"
        private const val SHARED = "_ortak"

        /** 1 Ocak 1980: zip'in yazabildiği en eski tarih; paketler her derlemede aynı baytları üretsin. */
        private const val FIXED_TIME = 315_532_800_000L

        private val IMAGE = listOf("webp", "png", "jpg")
        private val AUDIO = listOf("ogg", "m4a", "mp3", "wav")

        /** Dosyası olan varlık türleri ve izin verilen uzantılar. `bolge` bir dosya değil, fotoğraf üzerindeki bir alandır. */
        val FILE_EXTENSIONS: Map<String, List<String>> =
            mapOf(
                "gorsel" to IMAGE,
                "oda" to IMAGE,
                "galeri" to IMAGE,
                "ses" to AUDIO,
                "muzik" to AUDIO,
                "ortam" to AUDIO,
                "efekt" to AUDIO,
            )

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /** Uygulamanın indirdiği bir paketin manifestle uyuşup uyuşmadığı (boyut ve SHA-256). */
        fun verify(bytes: ByteArray, entry: EpisodeEntry): Boolean = bytes.size.toLong() == entry.size && sha256(bytes) == entry.sha256
    }
}
