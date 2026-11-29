package com.bilinmeyennumara.engine.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Derlenmiş bölümdeki tek bir adım. Her mesaj, komut ve seçim grubu bir düğümdür.
 * Düğümler bölümde düz bir liste olarak durur; etiketler bu listedeki bir sıraya işaret eder.
 * `line`, kaynak `.numara` dosyasındaki satırdır (hata mesajları ve geliştirici ekranı için).
 *
 * Her düğüm docs/senaryo-formati.md'deki bir satır türünü ya da komutu birebir karşılar.
 */
@Serializable
sealed interface Node {
    val line: Int

    // ---------- Mesajlar ve seçimler ----------

    /** `Ad: metin`. `speaker` bir karakter adı ya da "Sen". */
    @Serializable
    @SerialName("message")
    data class Message(override val line: Int, val speaker: String, val text: String, val attachment: Attachment? = null) : Node

    /** Art arda `?` satırları. `id` = "<etiket>#<sıra>" (seçim istatistikleri için). */
    @Serializable
    @SerialName("choice")
    data class ChoiceGroup(override val line: Int, val id: String, val options: List<ChoiceOption>, val timeout: Timeout? = null) : Node

    // ---------- Akış ----------

    @Serializable
    @SerialName("goto")
    data class Goto(override val line: Int, val target: String) : Node

    /** `@eger <koşul> -> <etiket>`: doğruysa atlar, değilse sıradaki düğüme geçer. */
    @Serializable
    @SerialName("branch")
    data class Branch(override val line: Int, val condition: Condition, val target: String) : Node

    @Serializable
    @SerialName("endEpisode")
    data class EndEpisode(override val line: Int) : Node

    /** `@son <id>`: sezon finali, alınan son kaydedilir. */
    @Serializable
    @SerialName("endSeason")
    data class EndSeason(override val line: Int, val endingId: String) : Node

    // ---------- Zaman ----------

    @Serializable
    @SerialName("wait")
    data class Wait(override val line: Int, val duration: WaitDuration, val notification: String) : Node

    /** `@duraklat`: bildirimsiz kısa sessizlik (en fazla 10 sn). */
    @Serializable
    @SerialName("pause")
    data class Pause(override val line: Int, val seconds: Int) : Node

    // ---------- Sahne, ses, efekt ----------

    @Serializable
    @SerialName("scene")
    data class Scene(override val line: Int, val imageId: String, val musicId: String? = null, val ambienceId: String? = null) : Node

    @Serializable
    @SerialName("phoneMoment")
    data class PhoneMoment(override val line: Int, val roomId: String) : Node

    /** `@muzik <id>`; `musicId == null` → `@muzik dur`. */
    @Serializable
    @SerialName("music")
    data class Music(override val line: Int, val musicId: String?) : Node

    @Serializable
    @SerialName("sound")
    data class Sound(override val line: Int, val soundId: String) : Node

    @Serializable
    @SerialName("effect")
    data class VisualEffect(override val line: Int, val effect: EffectKind) : Node

    // ---------- Oyun durumu ----------

    @Serializable
    @SerialName("setFlag")
    data class SetFlag(override val line: Int, val name: String, val value: Boolean) : Node

    @Serializable
    @SerialName("trust")
    data class TrustChange(override val line: Int, val delta: Int) : Node

    @Serializable
    @SerialName("battery")
    data class BatteryChange(override val line: Int, val delta: Int) : Node

    // ---------- Hikâyeye özel mekanikler ----------

    /** `@delil`: doğru bölgeye dokunulursa `target`'a, değilse sıradaki düğüme. */
    @Serializable
    @SerialName("evidence")
    data class Evidence(
        override val line: Int,
        val photoId: String,
        val regionId: String,
        val target: String,
        /** Bölgenin fotoğraftaki yeri (docs/varliklar.md'den storyc ekler); tanımlı değilse null. */
        val region: Region? = null,
    ) : Node

    @Serializable
    @SerialName("gallery")
    data class GalleryChange(override val line: Int, val itemId: String, val stateId: String) : Node
}

@Serializable
sealed interface Attachment {
    @Serializable
    @SerialName("photo")
    data class Photo(val imageId: String) : Attachment

    /** Sesli mesaj; yazılı hâli Message.text'tir (zorunlu). */
    @Serializable
    @SerialName("voice")
    data class Voice(val audioId: String) : Attachment
}

@Serializable
data class ChoiceOption(val text: String, val target: String, val effects: List<Effect> = emptyList(), val condition: Condition? = null)

/** `@gecikme <süre> -> <etiket>`: oyuncu bu sürede seçmezse `target`'a gidilir. */
@Serializable
data class Timeout(val seconds: Int, val target: String)

@Serializable
sealed interface WaitDuration {
    /** `@bekle 5dk` */
    @Serializable
    @SerialName("relative")
    data class Relative(val seconds: Int) : WaitDuration

    /** `@bekle 21:00` — bir sonraki o saate kadar. */
    @Serializable
    @SerialName("clock")
    data class ClockTime(val hour: Int, val minute: Int) : WaitDuration
}

@Serializable
enum class EffectKind {
    @SerialName("titresim")
    VIBRATION,

    @SerialName("glitch")
    GLITCH,

    @SerialName("sallanti")
    SHAKE,

    @SerialName("isik_soner")
    LIGHT_OFF,

    @SerialName("isik_yanar")
    LIGHT_ON,
}
