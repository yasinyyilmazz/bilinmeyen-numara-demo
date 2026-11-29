package com.bilinmeyennumara.app.story

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Hikâye kartı (E6): içerik dizini ve kayıttaki ilerleme. Yüklenirken null. */
class StoryCardViewModel(storyId: String, saves: SaveRepository, episodes: EpisodeSource) : ViewModel() {
    val state: StateFlow<StoryCard?> =
        combine(indexOf(episodes, storyId), progressOf(saves, storyId), ::storyCard)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
}

/** Sonlar koleksiyonu (E6): katalogdaki her hikâyenin sonları. Yüklenirken null. */
class EndingsViewModel(catalog: StoryCatalog, saves: SaveRepository, episodes: EpisodeSource) : ViewModel() {
    private val stories = catalog.all()

    val state: StateFlow<List<StoryEndings>?> =
        combine(
            flow { emit(stories.map { story -> story to episodes.indexOrNull(story.id) }) },
            saves.save.map { save -> stories.associate { it.id to save.progress(it.id) } }.catch { emit(emptyMap()) },
        ) { indexes, progress ->
            indexes.map { (story, index) -> StoryEndings(story, endingRows(index, progress[story.id] ?: StoryProgress())) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
}

/** Arşiv (E6): hikâyedeki galeri öğelerinin şu anki hâlleri. Yüklenirken null. */
class ArchiveViewModel(storyId: String, saves: SaveRepository, episodes: EpisodeSource) : ViewModel() {
    /** Öğeler ve betimlemeleri (E9 §6, hikâye dizininden `öğe/durum`). */
    val state: StateFlow<List<GalleryItem>?> =
        combine(indexOf(episodes, storyId), progressOf(saves, storyId)) { index, progress ->
            val descriptions = index?.descriptions.orEmpty()
            galleryItems(progress).map { it.copy(description = descriptions[it.photoId]) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)
}

/** Son kartı (E7): içerikteki adı ve oyuncunun bu sonu alıp almadığı. */
class EndingCardViewModel(storyId: String, season: Int, endingId: String, saves: SaveRepository, episodes: EpisodeSource) : ViewModel() {
    val state: StateFlow<EndingCardState> =
        combine(indexOf(episodes, storyId), progressOf(saves, storyId)) { index, progress ->
            endingCardState(index, progress, season, endingId)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), EndingCardState.Loading)
}

private fun indexOf(episodes: EpisodeSource, storyId: String): Flow<StoryIndex?> = flow { emit(episodes.indexOrNull(storyId)) }

/** Kayıt okunamazsa (mesaj kutusu bunu ayrıca gösterir) bu ekranlar boş ilerlemeyle açılır; kayda dokunulmaz. */
private fun progressOf(saves: SaveRepository, storyId: String): Flow<StoryProgress> =
    saves.save.map { it.progress(storyId) }.catch { emit(StoryProgress()) }

/**
 * Dizin okunamazsa (bozuk ya da uygulamanın daha yeni bir sürümünü isteyen içerik) kart ve koleksiyon içeriksiz görünür;
 * oyun ekranı aynı içerik hatasını oyuncuya ayrıca gösterir.
 */
@Suppress("SwallowedException")
internal suspend fun EpisodeSource.indexOrNull(storyId: String): StoryIndex? = try {
    index(storyId)
} catch (e: IllegalStateException) {
    null
} catch (e: IllegalArgumentException) {
    null
}

/** Ekran döndürmede akış yeniden başlamasın. */
private const val STOP_TIMEOUT_MILLIS = 5_000L
