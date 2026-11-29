package com.bilinmeyennumara.content

import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.model.StoryJson
import com.bilinmeyennumara.engine.save.EpisodeRef

/**
 * Oynanacak bölümlerin kaynağı (E3). Şimdilik uygulamaya gömülü bölümler ([BundledEpisodeSource]);
 * sunucudan indirilen paketler ve manifest G aşamasında aynı arayüzle eklenecek.
 */
interface EpisodeSource {
    /** Bölüm yoksa (henüz yayında değil) null. Bozuk ya da bu uygulamanın okuyamadığı bölümde hata verir. */
    suspend fun episode(storyId: String, ref: EpisodeRef): CompiledEpisode?

    /**
     * Hikâyenin dizini (sezonlar, bölümler, sonlar; hikâye kartı ve sonlar koleksiyonu). Hikâyeden yayında bölüm yoksa null.
     * Bozuk ya da bu uygulamanın okuyamadığı dizinde hata verir.
     */
    suspend fun index(storyId: String): StoryIndex?
}

/**
 * Uygulamaya gömülü bölümler: `hikayeler/<hikaye>/s<sezon>/b<nn>.json` (storyc çıktısı, StoryJson biçimi).
 * @param read yoldaki dosyanın baytları; dosya yoksa null. Uygulama Compose Resources okuyucusunu verir.
 */
class BundledEpisodeSource(private val read: suspend (path: String) -> ByteArray?) : EpisodeSource {
    override suspend fun episode(storyId: String, ref: EpisodeRef): CompiledEpisode? {
        val bytes = read(pathOf(storyId, ref)) ?: return null
        val episode = StoryJson.decode(bytes.decodeToString())
        check(episode.storyId == storyId && episode.season == ref.season && episode.episode == ref.episode) {
            "${pathOf(storyId, ref)} başka bir bölüm içeriyor: ${episode.storyId} s${episode.season}b${episode.episode}"
        }
        return episode
    }

    override suspend fun index(storyId: String): StoryIndex? {
        val index = read(indexPathOf(storyId))?.let { StoryJson.decodeIndex(it.decodeToString()) } ?: return null
        check(index.storyId == storyId) { "${indexPathOf(storyId)} başka bir hikâyenin dizini: ${index.storyId}" }
        return index
    }

    companion object {
        fun indexPathOf(storyId: String): String = "hikayeler/$storyId/hikaye.json"

        fun pathOf(storyId: String, ref: EpisodeRef): String =
            "hikayeler/$storyId/s${ref.season}/b${ref.episode.toString().padStart(2, '0')}.json"
    }
}
