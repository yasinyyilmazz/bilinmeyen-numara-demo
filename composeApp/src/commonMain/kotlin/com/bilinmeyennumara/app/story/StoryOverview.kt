package com.bilinmeyennumara.app.story

import com.bilinmeyennumara.engine.model.SeasonInfo
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.StoryProgress

/*
 * Hikâye kartı, sonlar koleksiyonu ve Arşiv (E6) için içerik dizini (StoryIndex) ile oyuncu kaydının birleşimi.
 * Hepsi içerikten gelir: hikâye değişince (yeni bölüm, yeni son, son adı) kayıt bozulmaz; içerikte artık olmayan
 * bir son ya da bölüm kayıtta kalsa da görünmez.
 */

/** Hikâye kartındaki bir bölüm. [title] bölüm açılmadıysa null: sıradaki bölümlerin adları görünmez. */
data class EpisodeRow(val episode: Int, val title: String?, val status: EpisodeStatus)

enum class EpisodeStatus {
    DONE,

    /** Oyuncunun şu an oynadığı ya da sıradaki bölüm. */
    CURRENT,
    LOCKED,
}

/** Bir sezon sonu. [title] gizli son alınmadıysa null ("???"). */
data class EndingRow(val season: Int, val id: String, val title: String?, val obtained: Boolean)

data class SeasonRow(val season: Int, val episodes: List<EpisodeRow>, val endings: List<EndingRow>)

/** İçerikte sıradaki: sezonun yeni bölümü mü, yeni sezon mu. */
enum class Upcoming { EPISODE, SEASON }

/** Hikâye kartının eylemleri. [onOpenEnding] alınmış bir sonun kartını (E7) açar. */
data class StoryCardActions(
    val onBack: () -> Unit,
    val onPlay: () -> Unit,
    val onArchive: () -> Unit,
    val onOpenEnding: (season: Int, endingId: String) -> Unit,
)

/** Hikâye kartı (E6). [upcoming] hikâyeden yayında bölüm yoksa null. */
data class StoryCard(val seasons: List<SeasonRow>, val upcoming: Upcoming?, val started: Boolean, val hasArchive: Boolean)

/** Arşivdeki bir öğe ve şu anki hâli (`@galeri öğe durum`); görselin kimliği `öğe/durum` (docs/varliklar.md, `galeri`). */
data class GalleryItem(val itemId: String, val state: String, val description: String? = null) {
    val photoId: String get() = "$itemId/$state"
}

/** Sonlar koleksiyonunda bir hikâye. */
data class StoryEndings(val story: StoryInfo, val endings: List<EndingRow>) {
    val obtained: Int get() = endings.count { it.obtained }
}

fun storyCard(index: StoryIndex?, progress: StoryProgress): StoryCard {
    val seasons = index?.seasons.orEmpty()
    val current = currentEpisode(progress)
    return StoryCard(
        seasons =
        seasons.map { season ->
            val episodes =
                season.episodes.map { info ->
                    val ref = EpisodeRef(season.season, info.episode)
                    val status =
                        when {
                            ref in progress.completedEpisodes -> EpisodeStatus.DONE
                            ref == current -> EpisodeStatus.CURRENT
                            else -> EpisodeStatus.LOCKED
                        }
                    EpisodeRow(info.episode, info.title.takeIf { status != EpisodeStatus.LOCKED }, status)
                }
            SeasonRow(season.season, episodes, endingRows(season, progress))
        },
        upcoming = seasons.lastOrNull()?.let { if (it.complete) Upcoming.SEASON else Upcoming.EPISODE },
        started = progress.position != null,
        hasArchive = progress.gallery.isNotEmpty(),
    )
}

/** Hikâyenin bütün sonları, finali yayında olan sezonlardan. */
fun endingRows(index: StoryIndex?, progress: StoryProgress): List<EndingRow> = index?.seasons.orEmpty().flatMap { endingRows(it, progress) }

fun galleryItems(progress: StoryProgress): List<GalleryItem> = progress.gallery.map { (item, state) -> GalleryItem(item, state) }

private fun endingRows(season: SeasonInfo, progress: StoryProgress): List<EndingRow> = season.endings.map { ending ->
    val obtained = progress.endings.any { it.season == season.season && it.endingId == ending.id }
    EndingRow(season.season, ending.id, ending.title.takeIf { obtained || !ending.hidden }, obtained)
}

/** Oyuncunun oynadığı ya da sıradaki bölüm (hiç başlamadıysa ilk bölüm). */
private fun currentEpisode(progress: StoryProgress): EpisodeRef = progress.nextEpisode()

/** Son kartı (E7). */
sealed interface EndingCardState {
    data object Loading : EndingCardState

    /** Oyuncu bu sonu henüz almadı ya da son artık içerikte yok (hikâye değişti). */
    data object Unavailable : EndingCardState

    data class Ready(val season: Int, val title: String, val hidden: Boolean) : EndingCardState
}

/** Sadece alınmış ve içerikte hâlâ olan bir sonun kartı gösterilir. */
fun endingCardState(index: StoryIndex?, progress: StoryProgress, season: Int, endingId: String): EndingCardState {
    val ending = index?.seasons?.firstOrNull { it.season == season }?.endings?.firstOrNull { it.id == endingId }
    val obtained = progress.endings.any { it.season == season && it.endingId == endingId }
    return if (ending != null && obtained) EndingCardState.Ready(season, ending.title, ending.hidden) else EndingCardState.Unavailable
}
