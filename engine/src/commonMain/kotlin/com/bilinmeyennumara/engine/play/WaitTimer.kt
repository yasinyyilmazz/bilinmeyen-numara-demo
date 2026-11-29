package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.WaitDuration
import com.bilinmeyennumara.engine.save.PendingWait
import com.bilinmeyennumara.engine.save.SkipMethod
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.WaitCause
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Gece sessiz saatleri (rapor, "Bekleme kuralları"): bu aralıkta bildirim gönderilmez.
 * [start] dahil, [end] hariçtir; aralık gece yarısını aşabilir (23:00–09:00).
 */
data class QuietHours(val start: LocalTime, val end: LocalTime) {
    init {
        require(start != end) { "Sessiz saatlerin başlangıcı ve bitişi aynı olamaz" }
    }

    operator fun contains(time: LocalTime): Boolean = if (start < end) time >= start && time < end else time >= start || time < end

    companion object {
        /** Varsayılan: 23.00–09.00. */
        val DEFAULT = QuietHours(LocalTime(23, 0), LocalTime(9, 0))
    }
}

/**
 * Bekleme ayarları. Oyuncunun ayarlarından ve telefondan gelir (E7, F1); motor saat dilimini kendisi okumaz.
 * @param quietHours null ise sessiz saat kapalıdır
 * @param realTimeMode "Gerçek saat modu": `@bekle 03:12` gerçekten 03.12'ye kadar sürer ve bildirimi sessiz saate takılmaz
 */
data class WaitSettings(val timeZone: TimeZone, val quietHours: QuietHours? = QuietHours.DEFAULT, val realTimeMode: Boolean = false)

/**
 * Gerçek zamanlı beklemeler (D4). Saf ve deterministiktir: şu anki zaman her çağrıda dışarıdan verilir.
 *
 * - Bitiş anı başlangıçta mutlak zaman olarak hesaplanır ve kayda yazılır; uygulama kapalıyken de geçerlidir.
 * - Sessiz saatler beklemeyi uzatmaz, sadece bildirimi sabaha kaydırır ([notificationAt]). Tek bekleme 4 saati geçmez.
 * - Atlama ve kısaltma burada uygulanır; hangi yolun kullanılabileceğine ve bedeline ekonomi karar verir (H2).
 */
class WaitTimer(private val settings: WaitSettings) {
    /** `@bekle` düğümüne gelindiğinde beklemeyi başlatır. */
    fun start(node: Node.Wait, nowMillis: Long): PendingWait = when (val duration = node.duration) {
        is WaitDuration.Relative ->
            PendingWait(nowMillis + duration.seconds.seconds.inWholeMilliseconds, node.notification, nowMillis)

        is WaitDuration.ClockTime -> {
            val at = nextOccurrence(LocalTime(duration.hour, duration.minute), nowMillis)
            if (settings.realTimeMode) {
                PendingWait(at, node.notification, nowMillis, exactTime = true)
            } else {
                PendingWait(minOf(at, nowMillis + MAX_WAIT_MILLIS), node.notification, nowMillis)
            }
        }
    }

    /** Şarj bitti (`@sarj`): bölümün kalanı bir sonraki sabah 08.00'e ertelenir. 4 saat sınırı bu beklemeye uygulanmaz. */
    fun startUntilMorning(nowMillis: Long): PendingWait =
        PendingWait(nextOccurrence(BATTERY_MORNING, nowMillis), notification = "", nowMillis, cause = WaitCause.BATTERY)

    fun isOver(wait: PendingWait, nowMillis: Long): Boolean = wait.isOver(nowMillis)

    /** Bekleme sürerken arayüze verilecek olay. */
    fun event(wait: PendingWait, nowMillis: Long): PlayEvent.Waiting =
        PlayEvent.Waiting(wait.untilEpochMillis, remainingMillis(wait, nowMillis), wait.notification, wait.cause)

    /** Kalan süre. Telefonun saati geri alındıysa beklemenin toplam süresinden fazla gösterilmez. */
    fun remainingMillis(wait: PendingWait, nowMillis: Long): Long = wait.remainingMillis(nowMillis)

    /**
     * Bekleme bitince gönderilecek bildirimin zamanı. Bitiş sessiz saate denk gelirse sessiz saatin bittiği ana kaydırılır.
     * Gerçek saat modundaki saate bağlı bekleme kaydırılmaz.
     */
    fun notificationAt(wait: PendingWait): Long {
        val quiet = settings.quietHours?.takeUnless { wait.exactTime } ?: return wait.untilEpochMillis
        val local = Instant.fromEpochMilliseconds(wait.untilEpochMillis).toLocalDateTime(settings.timeZone).time
        return if (local in quiet) nextOccurrence(quiet.end, wait.untilEpochMillis) else wait.untilEpochMillis
    }

    /** Beklemeyi hemen bitirir (ücretsiz atlama, anahtar, Kulüp). */
    fun skip(progress: StoryProgress, method: SkipMethod, nowMillis: Long): StoryProgress {
        val wait = runningWait(progress, nowMillis)
        return progress.copy(pendingWait = wait.copy(untilEpochMillis = nowMillis, skippedBy = method))
    }

    /** Beklemeyi [byMillis] kadar kısaltır (ödüllü reklam). Kalan süre daha azsa bekleme biter. */
    fun shorten(progress: StoryProgress, byMillis: Long, method: SkipMethod, nowMillis: Long): StoryProgress {
        require(byMillis > 0) { "Kısaltma süresi pozitif olmalı: $byMillis" }
        val wait = runningWait(progress, nowMillis)
        val until = maxOf(nowMillis, wait.untilEpochMillis - byMillis)
        return progress.copy(pendingWait = wait.copy(untilEpochMillis = until, skippedBy = method))
    }

    private fun runningWait(progress: StoryProgress, nowMillis: Long): PendingWait {
        val wait = progress.pendingWait ?: error("Süren bir bekleme yok")
        check(!isOver(wait, nowMillis)) { "Bekleme zaten bitmiş" }
        return wait
    }

    /** [time]'ın [afterMillis]'ten sonraki ilk yerel karşılığı (bugün geçtiyse yarın). */
    private fun nextOccurrence(time: LocalTime, afterMillis: Long): Long {
        val zone = settings.timeZone
        val after = Instant.fromEpochMilliseconds(afterMillis)
        val today = after.toLocalDateTime(zone).date
        val todayAt = LocalDateTime(today, time).toInstant(zone)
        val at = if (todayAt > after) todayAt else LocalDateTime(today.plus(1, DateTimeUnit.DAY), time).toInstant(zone)
        return at.toEpochMilliseconds()
    }

    private companion object {
        /** Rapor: tek bekleme 4 saati geçmez. */
        val MAX_WAIT_MILLIS = 4.hours.inWholeMilliseconds

        /** senaryo-formati.md: şarj 0'a düşerse bölümün kalanı bir sonraki sabah 08.00'e ertelenir. */
        val BATTERY_MORNING = LocalTime(8, 0)
    }
}
