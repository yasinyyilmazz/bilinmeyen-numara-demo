package com.bilinmeyennumara.engine

/**
 * Hikâye motoru. Saf Kotlin; platforma, saate ve rastgeleliğe doğrudan erişmez.
 * Ayrıntılar: docs/proje-raporu.md, "Hikâye motoru ve dosya formatı" ve Faz 3 (D).
 */
object Engine {
    /**
     * Derlenmiş hikâye (JSON) formatının sürümü. Format değişince artırılır.
     * 2: delil düğümü bölgenin koordinatlarını taşır (E6); hikâye dizini (hikaye.json).
     * 4: hikâye dizini telefon anı odalarının kapı aralığını taşır (I2, `doors`).
     */
    const val STORY_FORMAT_VERSION: Int = 4

    /** Oyuncunun kendi mesajlarının konuşan adı (senaryo formatında ayrılmış ad: `Sen:`). */
    const val PLAYER_NAME: String = "Sen"
}
