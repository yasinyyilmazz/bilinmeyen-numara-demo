package com.bilinmeyennumara.app.notifications

import com.bilinmeyennumara.app.game.waitSettings
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.notification_body
import com.bilinmeyennumara.app.resources.notification_channel
import com.bilinmeyennumara.app.story.StoryCatalog
import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.data.AppSettings
import com.bilinmeyennumara.data.SaveRepository
import com.bilinmeyennumara.data.SettingsRepository
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.platform.NotificationScheduler
import com.bilinmeyennumara.platform.ScheduledNotification
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock

/**
 * Bildirim planını güncel tutar (F1): uygulama açıkken kayıt ya da ayarlar değişince planı baştan hazırlayıp
 * zamanlayıcıya verir. Uygulama kapalıyken zamanlayıcı (Android AlarmManager) planı tek başına yürütür.
 */
class NotificationCoordinator(
    private val saves: SaveRepository,
    private val settings: SettingsRepository,
    private val episodes: EpisodeSource,
    private val catalog: StoryCatalog,
    private val scheduler: NotificationScheduler,
    private val clock: Clock,
) {
    @OptIn(FlowPreview::class)
    suspend fun run() {
        combine(saves.save, settings.settings) { save, current -> save to current }
            .debounce(DEBOUNCE_MILLIS)
            // Okunamayan kayıtta plan yapılmaz (mesaj kutusu hatayı gösterir); eski plan yerinde kalır.
            .catch { }
            .collect { (save, current) -> replan(save, current) }
    }

    internal suspend fun replan(save: PlayerSave, current: AppSettings) {
        val zone = TimeZone.currentSystemDefault()
        val now = clock.now()
        val texts = save.stories.mapNotNull { (id, progress) -> textFor(id, progress)?.let { id to it } }.toMap()
        val today = now.toLocalDateTime(zone).date.toString()
        val planned =
            planNotifications(
                save,
                now.toEpochMilliseconds(),
                texts,
                NotificationContext(current.notifications, current.waitSettings(zone), scheduler.shownOn(today)),
            )
        val channel = getString(Res.string.notification_channel)
        scheduler.replaceAll(planned.map { ScheduledNotification(it.storyId, it.atEpochMillis, it.text.title, it.text.body, channel) })
    }

    /** Yalnız beklemesi süren hikâyeler için; numaranın sahibi bölümden okunur (okunamazsa bildirim yok). */
    private suspend fun textFor(storyId: String, progress: StoryProgress): NotificationText? {
        val story = catalog.find(storyId)?.takeIf { progress.pendingWait != null }
        val ref = progress.position?.let { EpisodeRef(it.season, it.episode) }
        val owner = if (story != null && ref != null) ownerOf(storyId, ref) else null
        return if (story != null && owner != null) {
            NotificationText(getString(story.title), getString(Res.string.notification_body, owner))
        } else {
            null
        }
    }

    @Suppress("SwallowedException") // Okunamayan bölüm: bildirim yok, oyun ekranı hatayı ayrıca gösterir.
    private suspend fun ownerOf(storyId: String, ref: EpisodeRef): String? = try {
        episodes.episode(storyId, ref)?.owner?.name
    } catch (e: IllegalStateException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 500L
    }
}
