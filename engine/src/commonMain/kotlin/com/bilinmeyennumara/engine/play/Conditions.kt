package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import com.bilinmeyennumara.engine.save.EndingRecord
import com.bilinmeyennumara.engine.save.StoryProgress

/**
 * Koşulun oyuncunun ilerlemesine göre değeri (docs/senaryo-formati.md §6).
 *
 * - Bayrak: [StoryProgress.flags] içinde mi.
 * - `guven` / `sarj`: tam sayı karşılaştırması. Şarj özelliği olmayan hikâyede şarj 0 sayılır.
 * - `onceki_son == x`: bir önceki sezonda alınan son x mi ([season] şu anki sezon).
 */
fun Condition.isTrue(progress: StoryProgress, season: Int): Boolean = when (this) {
    is Condition.Flag -> (name in progress.flags) != negated
    is Condition.Compare -> op.compare(if (subject == Subject.TRUST) progress.trust else progress.battery ?: 0, value)
    is Condition.PreviousEnding -> progress.endingOf(season - 1) == endingId
    is Condition.And -> terms.all { it.isTrue(progress, season) }
    is Condition.Or -> terms.any { it.isTrue(progress, season) }
}

private fun Operator.compare(left: Int, right: Int): Boolean = when (this) {
    Operator.LT -> left < right
    Operator.LE -> left <= right
    Operator.GT -> left > right
    Operator.GE -> left >= right
    Operator.EQ -> left == right
    Operator.NE -> left != right
}

/** Bayrağı açar ya da kapatır. */
fun StoryProgress.withFlag(name: String, value: Boolean): StoryProgress = copy(flags = if (value) flags + name else flags - name)

/** Güveni değiştirir; 0–10 dışına çıkmaz. */
fun StoryProgress.withTrustDelta(delta: Int): StoryProgress =
    copy(trust = (trust + delta).coerceIn(StoryProgress.MIN_TRUST, StoryProgress.MAX_TRUST))

/** Sezon finalinde alınan sonu kaydeder. Bu sezonun son kaydı zaten bu sonsa tekrar yazmaz (son kartında uygulama yeniden açıldı). */
fun StoryProgress.withEnding(season: Int, endingId: String, atMillis: Long): StoryProgress =
    if (endingOf(season) == endingId) this else copy(endings = endings + EndingRecord(season, endingId, atMillis))

/** `@galeri`: Arşivdeki öğeyi yeni hâline geçirir. */
fun StoryProgress.withGalleryState(itemId: String, stateId: String): StoryProgress = copy(gallery = gallery + (itemId to stateId))

/**
 * `@sarj`: şarjı değiştirir (0–100). Şarj bu değişiklikle 0'a düşerse bölümün kalanı sabah 08.00'e ertelenir
 * (zaten 0 iken yeniden ertelenmez). Şarj özelliği olmayan hikâyede şarj 0'dan başlar.
 */
fun StoryProgress.withBatteryDelta(delta: Int, waits: WaitTimer, nowMillis: Long): StoryProgress {
    val before = battery ?: 0
    val after = (before + delta).coerceIn(StoryProgress.MIN_BATTERY, StoryProgress.MAX_BATTERY)
    val depleted = before > 0 && after == 0
    return copy(battery = after, pendingWait = if (depleted) waits.startUntilMorning(nowMillis) else pendingWait)
}

/** Bir seçeneğin etkilerini sırayla uygular. */
fun StoryProgress.applying(effects: List<Effect>): StoryProgress = effects.fold(this) { progress, effect ->
    when (effect) {
        is Effect.TrustDelta -> progress.withTrustDelta(effect.delta)
        is Effect.SetFlag -> progress.withFlag(effect.name, effect.value)
    }
}
