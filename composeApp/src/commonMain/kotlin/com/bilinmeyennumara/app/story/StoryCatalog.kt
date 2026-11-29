package com.bilinmeyennumara.app.story

import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.story_ayla1998_number
import com.bilinmeyennumara.app.resources.story_ayla1998_tagline
import com.bilinmeyennumara.app.resources.story_ayla1998_title
import com.bilinmeyennumara.app.resources.story_gece0312_number
import com.bilinmeyennumara.app.resources.story_gece0312_tagline
import com.bilinmeyennumara.app.resources.story_gece0312_title
import com.bilinmeyennumara.app.resources.story_kayipsinyal_number
import com.bilinmeyennumara.app.resources.story_kayipsinyal_tagline
import com.bilinmeyennumara.app.resources.story_kayipsinyal_title
import com.bilinmeyennumara.app.resources.story_testhikaye_number
import com.bilinmeyennumara.app.resources.story_testhikaye_tagline
import com.bilinmeyennumara.app.resources.story_testhikaye_title
import com.bilinmeyennumara.app.theme.StoryAccent
import com.bilinmeyennumara.app.theme.StoryAccents
import org.jetbrains.compose.resources.StringResource

/** Mesaj kutusunda görünen bir hikâye (numara). Kimlik, stories/ klasör adıyla aynıdır. */
data class StoryInfo(
    val id: String,
    val title: StringResource,
    val tagline: StringResource,
    val maskedNumber: StringResource,
    val accent: StoryAccent,
)

/**
 * Uygulamadaki hikâyelerin listesi.
 * Şimdilik sabit; Faz 6'da (G7) sunucudaki manifest'ten gelecek, arayüz değişmeyecek.
 */
interface StoryCatalog {
    fun all(): List<StoryInfo>

    fun find(id: String): StoryInfo? = all().firstOrNull { it.id == id }
}

/** @param includeTestStory geliştirme sürümünde true: bütün komutları kullanan test hikâyesi (D7) en sonda görünür. */
class BuiltInStoryCatalog(includeTestStory: Boolean = false) : StoryCatalog {
    private val launch =
        listOf(
            StoryInfo(
                id = "gece0312",
                title = Res.string.story_gece0312_title,
                tagline = Res.string.story_gece0312_tagline,
                maskedNumber = Res.string.story_gece0312_number,
                accent = StoryAccents.Gece0312,
            ),
            StoryInfo(
                id = "kayipsinyal",
                title = Res.string.story_kayipsinyal_title,
                tagline = Res.string.story_kayipsinyal_tagline,
                maskedNumber = Res.string.story_kayipsinyal_number,
                accent = StoryAccents.KayipSinyal,
            ),
            StoryInfo(
                id = "ayla1998",
                title = Res.string.story_ayla1998_title,
                tagline = Res.string.story_ayla1998_tagline,
                maskedNumber = Res.string.story_ayla1998_number,
                accent = StoryAccents.Ayla1998,
            ),
        )

    private val stories =
        if (includeTestStory) {
            launch +
                StoryInfo(
                    id = TEST_STORY_ID,
                    title = Res.string.story_testhikaye_title,
                    tagline = Res.string.story_testhikaye_tagline,
                    maskedNumber = Res.string.story_testhikaye_number,
                    accent = StoryAccents.Developer,
                )
        } else {
            launch
        }

    override fun all(): List<StoryInfo> = stories

    companion object {
        const val TEST_STORY_ID = "testhikaye"
    }
}
