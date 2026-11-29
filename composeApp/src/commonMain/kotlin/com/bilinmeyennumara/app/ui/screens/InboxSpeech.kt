package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import com.bilinmeyennumara.app.inbox.InboxEntry
import com.bilinmeyennumara.app.inbox.InboxStatus
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_masked_number
import com.bilinmeyennumara.app.resources.a11y_unread
import com.bilinmeyennumara.app.resources.a11y_wait
import com.bilinmeyennumara.app.resources.inbox_status_episode_done
import com.bilinmeyennumara.app.resources.inbox_status_season_done
import com.bilinmeyennumara.app.resources.inbox_status_wrote
import com.bilinmeyennumara.app.resources.inbox_wait_battery
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.ui.design.maskedNumberEnding
import com.bilinmeyennumara.app.ui.design.spokenRemaining
import com.bilinmeyennumara.app.ui.design.text
import com.bilinmeyennumara.engine.save.WaitCause
import org.jetbrains.compose.resources.stringResource

/** Numara kartının okunuşu: "Gece 03.12. Gizli numara, 47 ile bitiyor. 1 okunmamış mesaj. Üst kattaki daire boş…". */
@Composable
internal fun conversationSpeech(story: StoryInfo, entry: InboxEntry): String {
    val masked = stringResource(story.maskedNumber)
    val parts =
        listOfNotNull(
            stringResource(story.title),
            maskedNumberEnding(masked)?.let { stringResource(Res.string.a11y_masked_number, it) },
            entry.unread.takeIf { it > 0 }?.let { stringResource(Res.string.a11y_unread, it) },
            statusSpeech(story, entry),
        )
    return parts.joinToString(". ")
}

@Composable
private fun statusSpeech(story: StoryInfo, entry: InboxEntry): String? = when (val status = entry.status) {
    is InboxStatus.Waiting -> {
        val label = if (status.cause == WaitCause.BATTERY) stringResource(Res.string.inbox_wait_battery) else status.notification
        stringResource(Res.string.a11y_wait, label, spokenRemaining(status.remainingMillis).text())
    }

    InboxStatus.New -> stringResource(story.tagline)

    InboxStatus.Wrote -> stringResource(Res.string.inbox_status_wrote)

    InboxStatus.EpisodeFinished -> stringResource(Res.string.inbox_status_episode_done)

    is InboxStatus.SeasonFinished -> stringResource(Res.string.inbox_status_season_done)

    InboxStatus.Ongoing -> entry.preview?.label()
}
