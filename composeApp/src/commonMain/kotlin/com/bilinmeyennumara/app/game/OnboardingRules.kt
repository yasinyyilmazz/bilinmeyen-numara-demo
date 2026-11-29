package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.coroutines.flow.first

/**
 * "İlk 10 dakika"nın oyun oturumundaki kuralları (E8): bildirim izni sorusu (§5.5). Oturum soruyu sorar ve cevabı
 * bekler; ne zaman sorulacağına burası karar verir. Ücretsiz atlama hakları (§5.4) [GameEconomy]'de.
 */
class OnboardingRules(private val episodes: EpisodeSource, private val settings: SettingsRepository) {
    /**
     * Bölüm sonunda bildirim izni sorulacaksa numara sahibinin adı, sorulmayacaksa null. Oyuncunun bitirdiği ilk bölümün
     * sonunda bir kez sorulur; cevaplanmadan uygulama kapanırsa bölüm sonu yeniden açılınca yine sorulur.
     * @param current oturumda oynanan bölüm; bitmiş bölüm yeniden açıldıysa null (bölüm içerikten okunur)
     */
    suspend fun notificationQuestion(storyId: String, progress: StoryProgress, current: CompiledEpisode?): String? {
        val ref = progress.position?.let { EpisodeRef(it.season, it.episode) }
        if (ref == null || settings.settings.first().notificationPromptShown) return null
        val ended = current?.takeIf { it.season == ref.season && it.episode == ref.episode } ?: episodes.episode(storyId, ref)
        return ended?.owner?.name
    }

    /** Cevap ayarlara yazılır; soru bir daha sorulmaz. */
    suspend fun saveNotificationAnswer(enabled: Boolean) {
        settings.update { it.copy(notifications = enabled, notificationPromptShown = true) }
    }
}
