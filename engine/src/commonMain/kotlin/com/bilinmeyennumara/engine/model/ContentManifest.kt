package com.bilinmeyennumara.engine.model

import kotlinx.serialization.Serializable

/**
 * İçerik manifesti (C6): sunucudaki paketlerin listesi. Uygulama hangi bölümü hangi paketten indireceğini
 * ve indirdiği paketin bozulmadığını (SHA-256) buradan öğrenir. Paketleri tools/storyc üretir.
 *
 * Yayın ve erken erişim tarihleri G7'de (içerik yayın scripti) eklenecek.
 */
@Serializable
data class ContentManifest(
    /** Manifest biçiminin sürümü. Varsayılanı yok: JSON'a her zaman yazılmalı (bkz. CompiledEpisode.formatVersion). */
    val manifestVersion: Int,
    /** Paketlerdeki bölümlerin format sürümü. */
    val formatVersion: Int,
    val stories: List<StoryEntry>,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class StoryEntry(val storyId: String, val episodes: List<EpisodeEntry>)

@Serializable
data class EpisodeEntry(
    val season: Int,
    val episode: Int,
    val title: String,
    /** Manifestin bulunduğu klasöre göre paket yolu, ör. `gece0312/s1/b01.zip`. */
    val file: String,
    /** Paket dosyasının SHA-256 özeti (küçük harf onaltılık). */
    val sha256: String,
    /** Paket dosyasının bayt cinsinden boyutu. */
    val size: Long,
    /** Pakete giren görsel ve ses sayısı. */
    val assetCount: Int,
)
