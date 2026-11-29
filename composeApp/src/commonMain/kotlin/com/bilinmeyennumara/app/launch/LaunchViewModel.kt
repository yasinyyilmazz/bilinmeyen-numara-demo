package com.bilinmeyennumara.app.launch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.platform.LaunchRequests
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Açılış ekranının durumu: karar verilene kadar boş (siyah), sonra uyarı ya da varılacak ekran. */
sealed interface LaunchUiState {
    data object Loading : LaunchUiState

    /** Işık hassasiyeti uyarısı; cevaplanınca [next]'e gidilir. */
    data class Warning(val next: LaunchDestination) : LaunchUiState

    data class Go(val destination: LaunchDestination) : LaunchUiState
}

/**
 * Açılış (E8 §3–§4): kayıt, ayarlar ve içerikten hangi ekranın açılacağına karar verir ([planLaunch]). Karar verilmeden
 * hiçbir ekran çizilmez; mesaj kutusu bir an bile görünmez.
 */
class LaunchViewModel(
    private val catalog: StoryCatalog,
    private val saves: SaveRepository,
    private val settings: SettingsRepository,
    private val episodes: EpisodeSource,
    private val analytics: GameAnalytics = GameAnalytics.None,
) : ViewModel() {
    private val mutableState = MutableStateFlow<LaunchUiState>(LaunchUiState.Loading)
    val state: StateFlow<LaunchUiState> = mutableState.asStateFlow()

    private var answering = false

    init {
        viewModelScope.launch {
            val noticeShown = settings.settings.first().photosensitivityNoticeShown
            val requested = LaunchRequests.consumeStory()?.takeIf { id -> catalog.find(id) != null }
            requested?.let { analytics.log(GameEvent.NotificationOpened(it)) }
            val plan = planLaunch(readSave(), noticeShown, findFirstStory(catalog.all().map { it.id }, episodes), requested)
            mutableState.value = if (plan.showWarning) LaunchUiState.Warning(plan.destination) else LaunchUiState.Go(plan.destination)
        }
    }

    /**
     * Uyarının cevabı (§5.1): "Efektleri azalt" ayarı açar, "Devam et" ayarı değiştirmez. Uyarının gösterildiği yazılmadan
     * ilerlenmez; ikinci dokunuş yok sayılır.
     */
    fun answerWarning(reduceEffects: Boolean) {
        val warning = mutableState.value as? LaunchUiState.Warning ?: return
        if (answering) return
        answering = true
        viewModelScope.launch {
            settings.update { it.copy(reduceEffects = it.reduceEffects || reduceEffects, photosensitivityNoticeShown = true) }
            mutableState.value = LaunchUiState.Go(warning.next)
        }
    }

    /**
     * Okunamayan kayıtta null: açılış mesaj kutusuna gider, o da hatayı gösterir (E2). Kayda dokunulmaz. Bozuk dosya,
     * yeni sürüm ya da beklenmedik bir okuma hatası (disk) olsun, açılış hiçbir zaman çökmez (mesaj kutusu da her hatayı
     * aynı şekilde yakalar).
     */
    private suspend fun readSave(): PlayerSave? = saves.save.map<PlayerSave, PlayerSave?> { it }.catch { emit(null) }.first()
}
