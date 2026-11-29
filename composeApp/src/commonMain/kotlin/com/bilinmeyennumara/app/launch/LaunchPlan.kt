package com.bilinmeyennumara.app.launch

import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.PlayerSave

/*
 * İlk açılış (E8, docs/tasarim/e8-ilk-acilis.md §4). Karar saf bir fonksiyondur: oyuncu kaydı, ayarlar ve içerikten
 * hangi ekranın açılacağını hesaplar. "Karşılama bitti" diye ayrı bir alan tutulmaz; durum kayıttan çıkar.
 */

/** Karşılamanın açacağı hikâye: listede 1. sezon 1. bölümü yayında olan ilk hikâye ve o bölüm. */
data class FirstStory(val id: String, val firstEpisode: CompiledEpisode)

/** Gelen bildirim kartının alt satırı: ilk mesajın metni ya da ekinin türü. */
sealed interface NotificationPreview {
    data class Text(val text: String) : NotificationPreview

    data object Photo : NotificationPreview

    data object Voice : NotificationPreview
}

/** Açılışta varılacak ekran. */
sealed interface LaunchDestination {
    data object Inbox : LaunchDestination

    /** Gelen bildirim sahnesi; dokununca [storyId] sohbeti açılır. */
    data class Intro(val storyId: String, val preview: NotificationPreview) : LaunchDestination

    /** Doğrudan sohbet (mesaj kutusu altında). */
    data class Chat(val storyId: String) : LaunchDestination
}

/** @param showWarning önce ışık hassasiyeti uyarısı gösterilir */
data class LaunchPlan(val showWarning: Boolean, val destination: LaunchDestination)

private val FIRST_EPISODE = EpisodeRef(1, 1)

/**
 * Açılış kararı (§4 tablosu).
 * @param save oyuncu kaydı; okunamadıysa null (mesaj kutusu kendi hata gösterimini yapar)
 * @param warningShown ışık hassasiyeti uyarısı daha önce gösterildi
 * @param firstStory karşılamanın hikâyesi; yayında bölüm yoksa null
 * @param requestedStory bildirime dokunularak açıldıysa o hikâye (F1)
 */
fun planLaunch(save: PlayerSave?, warningShown: Boolean, firstStory: FirstStory?, requestedStory: String? = null): LaunchPlan {
    val destination =
        if (save != null && requestedStory != null) {
            // Bildirime dokunuldu (F1): doğrudan o sohbet (mesaj kutusu altında); karşılama sahnesi yok.
            LaunchDestination.Chat(requestedStory)
        } else if (save == null || firstStory == null || !save.welcomeRunning(firstStory.id)) {
            LaunchDestination.Inbox
        } else if (save.progress(firstStory.id).position == null) {
            firstStory.firstEpisode.notificationPreview()
                ?.let { LaunchDestination.Intro(firstStory.id, it) }
                ?: LaunchDestination.Chat(firstStory.id)
        } else {
            LaunchDestination.Chat(firstStory.id)
        }
    return LaunchPlan(showWarning = !warningShown, destination = destination)
}

/** Karşılama sürüyor: ilk hikâyenin 1. bölümü bitmemiş ve başka hiçbir hikâyeye başlanmamış. */
private fun PlayerSave.welcomeRunning(firstStoryId: String): Boolean = FIRST_EPISODE !in progress(firstStoryId).completedEpisodes &&
    stories.none { (id, progress) -> id != firstStoryId && progress.position != null }

/** Bölümün ilk mesajı bildirimde nasıl görünür: fotoğraf, ses ya da metin. Bölümde mesaj yoksa null. */
fun CompiledEpisode.notificationPreview(): NotificationPreview? {
    val first = nodes.filterIsInstance<Node.Message>().firstOrNull() ?: return null
    return when (first.attachment) {
        is Attachment.Photo -> NotificationPreview.Photo
        is Attachment.Voice -> NotificationPreview.Voice
        null -> NotificationPreview.Text(first.text)
    }
}

/**
 * [storyIds] sırasındaki ilk hikâye ki 1. sezon 1. bölümü yayında olsun; yayında olmayanlar atlanır. Sıradaki ilk
 * yayındaki bölüm okunamıyorsa (bozuk ya da daha yeni biçim; UnsupportedStoryFormatException da IllegalStateException)
 * karşılama yoktur, açılış mesaj kutusudur (§4): başka bir hikâyeyle karşılama başlatılmaz; sohbet açılırsa hatayı kendisi
 * gösterir (E3).
 */
suspend fun findFirstStory(storyIds: List<String>, episodes: EpisodeSource): FirstStory? {
    for (id in storyIds) {
        val published = firstEpisodeOf(id, episodes) ?: continue
        return published.getOrNull()?.let { FirstStory(id, it) }
    }
    return null
}

/** 1. sezon 1. bölüm: yayında değilse null; okunamıyorsa başarısız sonuç. */
private suspend fun firstEpisodeOf(storyId: String, episodes: EpisodeSource): Result<CompiledEpisode>? = try {
    episodes.episode(storyId, FIRST_EPISODE)?.let { Result.success(it) }
} catch (e: IllegalStateException) {
    Result.failure(e)
} catch (e: IllegalArgumentException) {
    Result.failure(e)
}
