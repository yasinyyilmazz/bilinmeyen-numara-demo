package com.bilinmeyennumara.app.dev

import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.coroutines.flow.MutableStateFlow

/** Geliştiricinin "Bölüme git"i (K4): [storyId] hikâyesinin [season]. sezon [episode]. bölümü. */
data class EpisodeJump(val storyId: String, val season: Int, val episode: Int)

/**
 * Geliştirme sürümünü adb'den açarken verilen istek (K4): hızlı modu açmak/kapatmak ([quick]; null: dokunma) ve bir bölüme
 * atlayıp o sohbeti açmak ([jump]). Örnek (`-S`: uygulama yeniden başlar):
 * ```
 * adb shell am start -S -n com.bilinmeyennumara.app/com.bilinmeyennumara.android.MainActivity
 *     --ez hizli_test true --es bolume_git kayipsinyal:1:3
 * ```
 */
data class DevLaunch(val quick: Boolean?, val jump: EpisodeJump?) {
    companion object {
        const val EXTRA_QUICK = "hizli_test"
        const val EXTRA_JUMP = "bolume_git"

        /**
         * Niyetin (intent) ek alanlarından istek. Yayın sürümünde ([debuggable] false) hiçbir şey okunmaz. `hikaye:sezon:bölüm`
         * biçimine uymayan atlama yok sayılır (uygulama çökmez); istenen bir şey kalmadıysa null.
         */
        fun fromExtras(debuggable: Boolean, quick: Boolean?, jump: String?): DevLaunch? {
            if (!debuggable) return null
            val parsed = jump?.let(::parseJump)
            return if (quick == null && parsed == null) null else DevLaunch(quick, parsed)
        }

        private fun parseJump(text: String): EpisodeJump? {
            val parts = text.trim().split(':')
            if (parts.size != JUMP_PARTS) return null
            val storyId = parts[0].takeIf { it.isNotBlank() }
            val season = parts[1].toIntOrNull()?.takeIf { it > 0 }
            val episode = parts[2].toIntOrNull()?.takeIf { it > 0 }
            return if (storyId == null || season == null || episode == null) null else EpisodeJump(storyId, season, episode)
        }

        private const val JUMP_PARTS = 3
    }
}

/** Platform kabuğundan (Android: MainActivity) gezinmeye bekleyen geliştirici isteği; uygulanınca temizlenir. */
object DevLaunchRequests {
    val pending = MutableStateFlow<DevLaunch?>(null)

    /** Bekleyen isteği alır ve temizler; yoksa null. */
    fun consume(): DevLaunch? = pending.value.also { pending.value = null }
}

/**
 * [season]. sezon [episode]. bölümün başına alınmış kayıt (K4). 1. sezon 1. bölüm: boş kayıt, hikâye baştan. Sonraki bölüm:
 * önceki bölüm bitmiş, gerisi varsayılan (geçmiş, bayraklar, güven, şarj); sohbet açılınca önceki bölümün sonu kartı çıkar,
 * "Sıradaki bölüm" bu bölümü başlatır. Önceki bölümlerin bayrakları taşınmaz: bayrağa bağlı satırlar varsayılan dallarından akar.
 * Sonraki bir sezonun 1. bölümü desteklenmez (önceki sezonun son kaydı gerekir): null.
 */
fun jumpProgress(season: Int, episode: Int): StoryProgress? = when {
    season == 1 && episode == 1 -> StoryProgress()

    season < 1 || episode <= 1 -> null

    else ->
        StoryProgress(
            position = Position(season, episode - 1, 0),
            completedEpisodes = (1 until episode).map { EpisodeRef(season, it) }.toSet(),
        )
}
