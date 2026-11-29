package com.bilinmeyennumara.app.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bilinmeyennumara.data.SaveUnreadableException
import com.bilinmeyennumara.engine.model.UnsupportedStoryFormatException
import com.bilinmeyennumara.engine.save.UnsupportedSaveVersionException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Oyun ekranı (E3): bir numaranın sohbetini oynatır ([GameSession]). Ekran döndürülse de oynatma sürer;
 * ekrandan çıkılınca durur, kayıt bıraktığı yerden devam eder.
 */
class GameViewModel(storyId: String, services: GameServices) : ViewModel() {
    private val analytics = services.analytics
    private val mutableState = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = mutableState.asStateFlow()

    // Dokunuşlar kaybolmasın; önceki sorulara ait olanları oturum yok sayar.
    private val actions = Channel<GameInput>(Channel.BUFFERED)

    init {
        val session = GameSession(storyId, services, actions) { change -> mutableState.update(change) }
        viewModelScope.launch {
            try {
                session.run()
            } catch (e: UnsupportedSaveVersionException) {
                fail(GameFailure.NEEDS_UPDATE, e)
            } catch (e: UnsupportedStoryFormatException) {
                fail(GameFailure.NEEDS_UPDATE, e)
            } catch (e: SaveUnreadableException) {
                fail(GameFailure.BROKEN, e)
            } catch (e: IllegalStateException) {
                fail(GameFailure.BROKEN, e)
            } catch (e: IllegalArgumentException) {
                fail(GameFailure.BROKEN, e)
            }
        }
    }

    /** [promptId]: düğmenin çizildiği andaki soru ([GameUiState.promptId]). */
    fun send(promptId: Int, action: GameAction) {
        actions.trySend(GameInput(promptId, action))
    }

    /**
     * Ekran okuyucu açıkken delil kendiliğinden "bulundu" sayılır (E9 §3.5, insan kararı) ve bölgenin betimlemesi
     * notla duyurulur. Aynı soru için bir kez: yeniden çizim ya da ekran okuyucunun açılıp kapanması ikinci cevap göndermez.
     */
    fun evidenceFoundByScreenReader(promptId: Int) {
        val current = state.value
        val evidence = current.prompt as? GamePrompt.Evidence ?: return
        if (current.promptId != promptId || promptId == evidenceAnsweredFor) return
        evidenceAnsweredFor = promptId
        send(promptId, GameAction.AnswerEvidence(found = true))
        val description = current.descriptions["${evidence.photoId}/${evidence.regionId}"]
        mutableState.update { it.copy(evidenceNote = EvidenceNote(description, (it.evidenceNote?.id ?: 0) + 1)) }
    }

    /** Delil notu gösterildi: durumdan silinir (bkz. [memoryNoteShown]). */
    fun evidenceNoteShown(id: Int) {
        mutableState.update { if (it.evidenceNote?.id == id) it.copy(evidenceNote = null) else it }
    }

    private var evidenceAnsweredFor = -1

    /**
     * "X bunu hatırlayacak" etiketi gösterildi (E8 §5.3): durumdan silinir ki ekran döndürülünce ya da başka ekrandan
     * dönülünce yeniden çıkmasın. Arada yeni bir etiket geldiyse ([id] farklı) o korunur.
     */
    fun memoryNoteShown(id: Int) {
        mutableState.update { if (it.memoryNote?.id == id) it.copy(memoryNote = null) else it }
    }

    /** Hata ekranda gösterilir; ayrıntı çökme raporlarına F6'da gidecek. */
    private fun fail(failure: GameFailure, cause: Throwable) {
        lastError = cause
        // Oyunu durduran ama uygulamayı çökertmeyen hata: Crashlytics'e kritik olmayan olarak (F6).
        analytics.nonFatal(cause)
        mutableState.update { it.copy(loading = false, typing = null, prompt = null, failure = failure) }
    }

    /** Son hata (testler için). */
    internal var lastError: Throwable? = null
        private set
}
