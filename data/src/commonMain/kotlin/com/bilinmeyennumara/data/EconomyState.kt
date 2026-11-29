package com.bilinmeyennumara.data

import com.bilinmeyennumara.engine.economy.DailyStreak
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Oyuncunun ekonomi kaydı (E8 §6.2, H1). Rapor: ekonomi oyuncu kaydına girmez, ayrı tutulur. Bütün alanlar varsayılanlı:
 * eski kayıtlar taşımasız okunur.
 *
 * @param economyVersion kayıt biçiminin sürümü. Varsayılanı yok: her zaman yazılır (PlayerSave'deki kural).
 * @param freeSkipsUsed kullanılan ücretsiz atlama sayısı (rapor: ilk 3 bekleme ücretsiz atlanır)
 * @param transactions anahtar cüzdanı (H1): her giriş ve çıkış bir işlem; bakiye bunların toplamı
 * @param adsDay reklam sayacının günü (yerel tarih, ISO); [adsWatched] o gün izlenen ödüllü reklam (F4, günde en fazla 10)
 * @param installedAtMillis ilk açılış (H5: başlangıç paketi 48 saat; kurulum hediyesi bu anda)
 * @param daily günlük ödül serisi (H3)
 * @param clubBonusWeek Kulüp bonusunun en son verildiği hafta (H4, `clubWeekOf`)
 */
@Serializable
data class EconomyState(
    val economyVersion: Int,
    val freeSkipsUsed: Int = 0,
    val transactions: List<KeyTransaction> = emptyList(),
    val adsDay: String? = null,
    val adsWatched: Int = 0,
    val installedAtMillis: Long? = null,
    val daily: DailyStreak? = null,
    val clubBonusWeek: Long? = null,
) {
    /** Anahtar bakiyesi: işlemlerin toplamı. Harcama bakiyeyi aşamaz; elle bozulmuş kayıtta bile eksi gösterilmez. */
    val keys: Int get() = transactions.sumOf { it.keys }.coerceAtLeast(0)

    /** Kalan ücretsiz atlama hakkı; elle bozulmuş değerler 0..[limit] aralığına çekilir. */
    fun freeSkipsLeft(limit: Int): Int = (limit - freeSkipsUsed).coerceIn(0, limit)

    /** [day] günü izlenen ödüllü reklam. */
    fun adsWatchedOn(day: String): Int = if (adsDay == day) adsWatched.coerceAtLeast(0) else 0

    fun hasTransaction(id: String): Boolean = transactions.any { it.id == id }

    companion object {
        const val CURRENT_VERSION = 1

        fun empty(): EconomyState = EconomyState(economyVersion = CURRENT_VERSION)
    }
}

/**
 * Cüzdanda bir giriş ya da çıkış (H1). [id] tekildir: aynı satın alma, aynı ödül iki kez yazılmaz.
 * [keys] girişte artı, harcamada eksi.
 */
@Serializable
data class KeyTransaction(val id: String, val keys: Int, val reason: KeyReason, val atMillis: Long)

@Serializable
enum class KeyReason {
    /** İlk kurulum hediyesi (rapor: 5). */
    @SerialName("kurulum")
    INSTALL_GIFT,

    @SerialName("satin_alma")
    PURCHASE,

    @SerialName("gunluk_odul")
    DAILY_REWARD,

    /** Bir sezonu bitirmek (rapor: 3). */
    @SerialName("sezon")
    SEASON_FINISHED,

    /** Gizli son bulmak (rapor: 2). */
    @SerialName("gizli_son")
    HIDDEN_ENDING,

    /** Kulüp: haftada 5 bonus anahtar. */
    @SerialName("kulup_bonusu")
    CLUB_BONUS,

    /** Bekleme atlama (harcama). */
    @SerialName("atlama")
    SKIP,

    /** Bitmiş bölümü yeniden oynama (harcama, rapor: 1). */
    @SerialName("yeniden_oynama")
    REPLAY,
}

/** Bir ekonomi değişikliğinin yeni kaydı ve sonucu; depo ikisini atomik uygular. */
data class EconomyChange<T>(val state: EconomyState, val result: T)

/** Değişmeyen kayıt ve sonuç. */
fun <T> EconomyState.unchanged(result: T): EconomyChange<T> = EconomyChange(this, result)

/** [keys] anahtar ekler. Aynı [id] daha önce yazıldıysa hiçbir şey yapmaz ve false döner (satın alma iki kez sayılmaz). */
fun EconomyState.credit(id: String, keys: Int, reason: KeyReason, atMillis: Long): EconomyChange<Boolean> {
    require(keys > 0) { "Giriş pozitif olmalı: $keys" }
    if (hasTransaction(id)) return unchanged(false)
    return EconomyChange(copy(transactions = transactions + KeyTransaction(id, keys, reason, atMillis)), true)
}

/** Bakiye yetiyorsa [keys] anahtar düşer ve true döner; yetmiyorsa kayıt değişmez. */
fun EconomyState.spend(keys: Int, reason: KeyReason, atMillis: Long): EconomyChange<Boolean> {
    require(keys > 0) { "Harcama pozitif olmalı: $keys" }
    if (this.keys < keys) return unchanged(false)
    val id = "${reason.name.lowercase()}-$atMillis-${transactions.size}"
    return EconomyChange(copy(transactions = transactions + KeyTransaction(id, -keys, reason, atMillis)), true)
}

/** Bugün [limit]'ten az reklam izlendiyse birini sayar ve true döner (F4). Gün değişince sayaç sıfırdan başlar. */
fun EconomyState.countAd(day: String, limit: Int): EconomyChange<Boolean> {
    val watched = adsWatchedOn(day)
    if (watched >= limit) return unchanged(false)
    return EconomyChange(copy(adsDay = day, adsWatched = watched + 1), true)
}

/** Kalan ücretsiz atlama hakkı varsa birini kullanır. */
fun EconomyState.useFreeSkip(limit: Int): EconomyChange<Boolean> {
    if (freeSkipsLeft(limit) <= 0) return unchanged(false)
    return EconomyChange(copy(freeSkipsUsed = freeSkipsUsed.coerceAtLeast(0) + 1), true)
}
