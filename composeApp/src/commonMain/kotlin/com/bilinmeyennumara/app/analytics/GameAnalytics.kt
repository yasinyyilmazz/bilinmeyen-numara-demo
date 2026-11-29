package com.bilinmeyennumara.app.analytics

import com.bilinmeyennumara.engine.save.SkipMethod
import com.bilinmeyennumara.platform.Analytics
import com.bilinmeyennumara.platform.CrashReporter

/**
 * Ölçülen olaylar (F6, rapor: "Ölçüm → Kaydedilecek analitik olayları"). Parametrelerde kişisel veri yok: yalnız hikâye,
 * bölüm, seçim ve son kimlikleri, yöntem ve sayılar. Adlar Firebase kurallarına uygun (küçük harf, alt çizgi, ≤ 40).
 */
sealed interface GameEvent {
    val name: String
    val params: Map<String, Any>

    data class StoryStart(val storyId: String) : GameEvent {
        override val name = "story_start"
        override val params: Map<String, Any> = mapOf(STORY to storyId)
    }

    data class EpisodeComplete(val storyId: String, val season: Int, val episode: Int) : GameEvent {
        override val name = "episode_complete"
        override val params: Map<String, Any> = mapOf(STORY to storyId, SEASON to season, EPISODE to episode)
    }

    data class ChoiceMade(val storyId: String, val season: Int, val episode: Int, val choiceId: String, val option: Int) : GameEvent {
        override val name = "choice_made"
        override val params: Map<String, Any> =
            mapOf(STORY to storyId, SEASON to season, EPISODE to episode, "choice_id" to choiceId, "option" to option)
    }

    data class EndingUnlocked(val storyId: String, val season: Int, val endingId: String, val hidden: Boolean) : GameEvent {
        override val name = "ending_unlocked"
        override val params: Map<String, Any> = mapOf(STORY to storyId, SEASON to season, "ending_id" to endingId, "hidden" to hidden)
    }

    data class WaitStarted(val storyId: String, val minutes: Long) : GameEvent {
        override val name = "wait_started"
        override val params: Map<String, Any> = mapOf(STORY to storyId, "minutes" to minutes)
    }

    data class WaitSkipped(val storyId: String, val method: SkipMethod) : GameEvent {
        override val name = "wait_skipped"
        override val params: Map<String, Any> = mapOf(STORY to storyId, "method" to method.name.lowercase())
    }

    data class AdWatched(val rewarded: Boolean) : GameEvent {
        override val name = "ad_watched"
        override val params: Map<String, Any> = mapOf("rewarded" to rewarded)
    }

    data class Purchase(val productId: String) : GameEvent {
        override val name = "purchase"
        override val params: Map<String, Any> = mapOf(PRODUCT to productId)
    }

    data class SubscriptionStart(val productId: String) : GameEvent {
        override val name = "subscription_start"
        override val params: Map<String, Any> = mapOf(PRODUCT to productId)
    }

    data class NotificationPermission(val granted: Boolean) : GameEvent {
        override val name = "notification_permission"
        override val params: Map<String, Any> = mapOf("granted" to granted)
    }

    data class NotificationOpened(val storyId: String) : GameEvent {
        override val name = "notification_opened"
        override val params: Map<String, Any> = mapOf(STORY to storyId)
    }

    data class KeysBalance(val keys: Int) : GameEvent {
        override val name = "keys_balance"
        override val params: Map<String, Any> = mapOf("keys" to keys)
    }

    private companion object {
        const val STORY = "story_id"
        const val SEASON = "season"
        const val EPISODE = "episode"
        const val PRODUCT = "product_id"
    }
}

/** Olayları platformun analitiğine, kritik olmayan hataları çökme raporuna verir (F6). */
class GameAnalytics(private val analytics: Analytics, private val crashes: CrashReporter) {
    fun log(event: GameEvent) = analytics.log(event.name, event.params)

    /** Oyunu durdurmayan hata (bozuk kayıt, okunamayan bölüm): Crashlytics'e "kritik olmayan" olarak. */
    fun nonFatal(error: Throwable) = crashes.record(error)

    companion object {
        /** Hiçbir yere gitmeyen ölçüm (testler, önizleme). */
        val None = GameAnalytics({ _, _ -> }, { })
    }
}
