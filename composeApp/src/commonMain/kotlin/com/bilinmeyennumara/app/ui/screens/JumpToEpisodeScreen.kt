package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bilinmeyennumara.app.dev.EpisodeJump
import com.bilinmeyennumara.app.dev.JumpStory
import com.bilinmeyennumara.app.dev.jumpProgress
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.dev_jump_cancel
import com.bilinmeyennumara.app.resources.dev_jump_confirm
import com.bilinmeyennumara.app.resources.dev_jump_episode
import com.bilinmeyennumara.app.resources.dev_jump_go
import com.bilinmeyennumara.app.resources.dev_jump_none
import com.bilinmeyennumara.app.resources.dev_jump_title
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.components.SectionLabel
import org.jetbrains.compose.resources.stringResource

/**
 * Geliştiricinin "Bölüme git" ekranı (K4, yalnız geliştirme sürümünde Ayarlar'dan). Her hikâyenin yayındaki bölümleri; dokunulan
 * bölüm önce onaylanır, sonra [onJump] o hikâyenin kaydını bölümün başına alır. Atlanamayan bölüm (sonraki bir sezonun 1. bölümü)
 * listelenmez.
 */
@Composable
fun JumpToEpisodeScreen(stories: List<JumpStory>, onBack: () -> Unit, onJump: (EpisodeJump) -> Unit) {
    var confirming by remember { mutableStateOf<Pair<JumpStory, EpisodeJump>?>(null) }
    ScreenScaffold(title = stringResource(Res.string.dev_jump_title), onBack = onBack) {
        val pending = confirming
        if (pending != null) {
            val (story, jump) = pending
            InfoNote(stringResource(Res.string.dev_jump_confirm, stringResource(story.title)))
            NavButton(
                label = stringResource(Res.string.dev_jump_go),
                onClick = {
                    confirming = null
                    onJump(jump)
                },
                emphasized = true,
            )
            NavButton(label = stringResource(Res.string.dev_jump_cancel), onClick = { confirming = null }, emphasized = false)
        } else {
            stories.forEach { story ->
                SectionLabel(stringResource(story.title))
                val episodes =
                    story.seasons.flatMap { season ->
                        season.episodes.map { EpisodeJump(story.storyId, season.season, it.episode) to it.title }
                    }.filter { (jump, _) -> jumpProgress(jump.season, jump.episode) != null }
                if (episodes.isEmpty()) InfoNote(stringResource(Res.string.dev_jump_none))
                episodes.forEach { (jump, title) ->
                    NavButton(
                        label = stringResource(Res.string.dev_jump_episode, jump.season, jump.episode, title),
                        onClick = { confirming = story to jump },
                        emphasized = false,
                    )
                }
            }
        }
    }
}
