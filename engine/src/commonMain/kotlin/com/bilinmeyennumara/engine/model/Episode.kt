package com.bilinmeyennumara.engine.model

import com.bilinmeyennumara.engine.Engine
import kotlinx.serialization.Serializable

/**
 * Derlenmiş bir bölüm: tools/storyc'nin `.numara` dosyasından ürettiği, motorun oynattığı JSON.
 *
 * Akış: oynatma `labels[ENTRY_LABEL]` (her zaman 0) sırasından başlar ve düğümler sırayla işlenir;
 * `Goto`, `Branch`, seçimler ve `Evidence` hedef etiketin sırasına atlar.
 */
@Serializable
data class CompiledEpisode(
    /**
     * Varsayılanı yok, bilerek: JSON'a her zaman yazılmalı. Varsayılan olsaydı (encodeDefaults = false)
     * alan yazılmaz ve okuyan uygulama kendi sürümünü varsayardı; sürüm kontrolü hiç çalışmazdı.
     * Yeni bölüm üretirken [Engine.STORY_FORMAT_VERSION] verilir.
     */
    val formatVersion: Int,
    val storyId: String,
    val season: Int,
    val episode: Int,
    val title: String,
    val characters: List<CharacterDef>,
    val features: Features = Features(),
    val nodes: List<Node>,
    /** Etiket adı → `nodes` içindeki sıra. "giris" her zaman 0'dır. */
    val labels: Map<String, Int>,
) {
    /** Numaranın sahibi (güven puanı ona aittir). Doğrulayıcı tam olarak bir tane olmasını garanti eder. */
    val owner: CharacterDef get() = characters.single { it.owner }

    fun indexOf(label: String): Int = labels[label] ?: throw IllegalArgumentException("Tanımsız etiket: $label")

    companion object {
        const val ENTRY_LABEL = "giris"
    }
}

/** `@karakter <Ad> [sahip] [ascii]` */
@Serializable
data class CharacterDef(val name: String, val owner: Boolean = false, val asciiOnly: Boolean = false)

/** Hikâyeye özel mekanikler (`@ozellik`). */
@Serializable
data class Features(val battery: BatteryFeature? = null)

/** `@ozellik sarj [baslangic=n]`. `start == null` → önceki bölümden devam. */
@Serializable
data class BatteryFeature(val start: Int? = null)
