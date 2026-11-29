package com.bilinmeyennumara.app.inbox

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Mesaj kutusundaki bir numaranın durumu (E2). Kayıttan ve şu anki zamandan hesaplanır; ekrandan bağımsızdır. */
sealed interface InboxStatus {
    /** Hiç başlanmadı: numaranın ilk mesajı bekliyor. */
    data object New : InboxStatus

    /** Bekleme bitti, karakter yazdı; oyuncu henüz bakmadı. */
    data object Wrote : InboxStatus

    /** Sohbet sürüyor. */
    data object Ongoing : InboxStatus

    /** Gerçek zamanlı bekleme sürüyor. */
    data class Waiting(val remainingMillis: Long, val totalMillis: Long, val notification: String, val cause: WaitCause) : InboxStatus

    /** Bölüm bitti; sıradaki bölüm bekleniyor. */
    data object EpisodeFinished : InboxStatus

    /** Sezon [endingId] sonuyla bitti; yeni sezon bekleniyor. */
    data class SeasonFinished(val season: Int, val endingId: String) : InboxStatus
}

enum class AttachmentKind { PHOTO, VOICE }

/** Son mesajın önizlemesi. [speaker] null ise mesaj oyuncunundur (kendi mesajı ya da seçimi). */
data class InboxPreview(val speaker: String?, val text: String, val attachment: AttachmentKind?) {
    val fromPlayer: Boolean get() = speaker == null
}

data class InboxEntry(val storyId: String, val status: InboxStatus, val preview: InboxPreview?, val lastActivityMillis: Long?) {
    /** Okunmamış mesaj: yeni numara ya da bekleme bittikten sonra yazan karakter. */
    val unread: Int get() = if (status == InboxStatus.New || status == InboxStatus.Wrote) 1 else 0
}

/** Bir hikâyenin mesaj kutusu satırı. */
fun inboxEntry(storyId: String, progress: StoryProgress, nowMillis: Long): InboxEntry {
    val last = progress.history.lastOrNull()
    return InboxEntry(storyId, statusOf(progress, nowMillis), last?.toPreview(), last?.atEpochMillis)
}

private fun statusOf(progress: StoryProgress, nowMillis: Long): InboxStatus {
    val position = progress.position ?: return InboxStatus.New
    val wait = progress.pendingWait
    val finished = EpisodeRef(position.season, position.episode) in progress.completedEpisodes
    val ending = progress.endingOf(position.season)
    return when {
        wait != null && !wait.isOver(nowMillis) ->
            InboxStatus.Waiting(wait.remainingMillis(nowMillis), wait.totalMillis, wait.notification, wait.cause)

        wait != null -> InboxStatus.Wrote

        finished && ending != null -> InboxStatus.SeasonFinished(position.season, ending)

        finished -> InboxStatus.EpisodeFinished

        else -> InboxStatus.Ongoing
    }
}

private fun HistoryEntry.toPreview(): InboxPreview = when (this) {
    is HistoryEntry.Message -> InboxPreview(speaker.takeUnless { it == Engine.PLAYER_NAME }, text, attachment?.kind())
    is HistoryEntry.Choice -> InboxPreview(speaker = null, text = text, attachment = null)
}

private fun Attachment.kind(): AttachmentKind = when (this) {
    is Attachment.Photo -> AttachmentKind.PHOTO
    is Attachment.Voice -> AttachmentKind.VOICE
}

/** Son etkinliğin zamanı: bugünse saat, dünse "dün", daha eskiyse gün ve ay. */
sealed interface InboxTime {
    data class Today(val hour: Int, val minute: Int) : InboxTime {
        override fun toString(): String = "$hour:${minute.toString().padStart(2, '0')}"
    }

    data object Yesterday : InboxTime

    data class Earlier(val day: Int, val month: Int) : InboxTime {
        override fun toString(): String = "${day.toString().padStart(2, '0')}.${month.toString().padStart(2, '0')}"
    }
}

fun inboxTime(atMillis: Long, nowMillis: Long, zone: TimeZone): InboxTime {
    val at = Instant.fromEpochMilliseconds(atMillis).toLocalDateTime(zone)
    val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date
    return when (at.date) {
        today -> InboxTime.Today(at.hour, at.minute)
        today.minus(1, DateTimeUnit.DAY) -> InboxTime.Yesterday
        else -> InboxTime.Earlier(at.day, at.month.number)
    }
}
