package com.bilinmeyennumara.app.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.data.KeyWallet
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.engine.save.UnsupportedSaveVersionException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock

sealed interface InboxUiState {
    data object Loading : InboxUiState

    data class Ready(val entries: List<InboxEntry>, val keys: Int, val nowMillis: Long) : InboxUiState

    /** Kayıt uygulamanın daha yeni bir sürümüyle yazılmış (uygulama eski sürüme dönmüş). Kayda dokunulmadı. */
    data object NeedsUpdate : InboxUiState

    /** Kayıt okunamadı. Kayda dokunulmadı. */
    data object Unreadable : InboxUiState
}

/**
 * Mesaj kutusu (E2): gerçek oyuncu kaydından her numaranın durumu, son mesajı ve bekleme sayacı; anahtar bakiyesi.
 * Geri sayımlar için saniyede bir yenilenir.
 */
class InboxViewModel(saves: SaveRepository, catalog: StoryCatalog, wallet: KeyWallet, clock: Clock) : ViewModel() {
    val state: StateFlow<InboxUiState> =
        combine(saves.save, wallet.balance, ticks(clock)) { save, keys, now ->
            val entries = catalog.all().map { inboxEntry(it.id, save.progress(it.id), now) }
            InboxUiState.Ready(entries, keys, now) as InboxUiState
        }.catch { e ->
            emit(if (e is UnsupportedSaveVersionException) InboxUiState.NeedsUpdate else InboxUiState.Unreadable)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), InboxUiState.Loading)

    private companion object {
        /** Ekran döndürmede akış yeniden başlamasın. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** Şu anki zaman, [periodMillis]'te bir (geri sayımlar için). */
fun ticks(clock: Clock, periodMillis: Long = 1_000): Flow<Long> = flow {
    while (true) {
        emit(clock.now().toEpochMilliseconds())
        delay(periodMillis)
    }
}
