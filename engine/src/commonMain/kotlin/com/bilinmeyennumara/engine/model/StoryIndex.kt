package com.bilinmeyennumara.engine.model

import kotlinx.serialization.Serializable

/**
 * Bir hikâyenin yayındaki sezonları, bölümleri ve sonları (hikâye kartı ve sonlar koleksiyonu, E6).
 * storyc yayın bölümlerinden ve sezon planlarının "Sonlar" tablosundan üretir: `hikayeler/<hikaye>/hikaye.json`.
 */
@Serializable
data class StoryIndex(
    val formatVersion: Int,
    val storyId: String,
    val seasons: List<SeasonInfo>,
    /**
     * Görsel betimlemeleri (E9, ekran okuyucu için; docs/varliklar.md'de `betimleme="…"`). Anahtar: fotoğraf kimliği
     * (`kapi_alti`), delil bölgesi (`foto/bölge`) ya da galeri durumu (`öğe/durum`). Yalnız yayındaki bölümlerin kullandıkları.
     */
    val descriptions: Map<String, String> = emptyMap(),
    /**
     * Telefon anı odalarının görselindeki kapı aralığı (I2; docs/varliklar.md'de `oda` satırında `kapi=x,y,genişlik,yükseklik`,
     * görselin oranı olarak). Uygulama kapı aralığındaki gölgeyi buraya çizer; odanın görseli ya da kapısı yoksa çizimle kurulan oda.
     */
    val doors: Map<String, Region> = emptyMap(),
)

/**
 * Yayındaki bir sezon. [endings] sadece sezon finali yayındaysa doludur (sürpriz bozulmasın); doluysa sezon tamamdır.
 */
@Serializable
data class SeasonInfo(val season: Int, val episodes: List<EpisodeInfo>, val endings: List<EndingInfo> = emptyList()) {
    val complete: Boolean get() = endings.isNotEmpty()
}

@Serializable
data class EpisodeInfo(val episode: Int, val title: String)

/** Bir sezon sonu: kimliği (`@son <id>`), adı ve gizli olup olmadığı. Gizli son alınana kadar koleksiyonda "???" görünür. */
@Serializable
data class EndingInfo(val id: String, val title: String, val hidden: Boolean = false)
