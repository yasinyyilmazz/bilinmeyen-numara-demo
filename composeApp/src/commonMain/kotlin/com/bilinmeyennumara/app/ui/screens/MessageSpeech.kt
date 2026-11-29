package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_message
import com.bilinmeyennumara.app.resources.a11y_photo_message
import com.bilinmeyennumara.app.resources.a11y_photo_message_plain
import com.bilinmeyennumara.app.resources.a11y_seconds
import com.bilinmeyennumara.app.resources.a11y_voice_message
import com.bilinmeyennumara.app.ui.design.spokenSeconds
import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.save.HistoryEntry
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * Bir sohbet satırının ekran okuyucudaki okunuşu (E9 §3.2). Balon da duyuru da buradan okur: ikisi hep aynı cümleyi söyler.
 */
internal sealed interface MessageSpeech {
    data class Text(val speaker: String, val text: String) : MessageSpeech

    /** [description] görselin betimlemesi; yoksa (taslak içerik) "Fotoğraf". */
    data class Photo(val speaker: String, val description: String?, val caption: String) : MessageSpeech

    data class Voice(val speaker: String, val seconds: Long, val transcript: String) : MessageSpeech
}

internal fun speechOf(entry: HistoryEntry, descriptions: Map<String, String>): MessageSpeech = when (entry) {
    is HistoryEntry.Choice -> MessageSpeech.Text(Engine.PLAYER_NAME, entry.text)

    is HistoryEntry.Message ->
        when (val attachment = entry.attachment) {
            null -> MessageSpeech.Text(entry.speaker, entry.text)
            is Attachment.Photo -> MessageSpeech.Photo(entry.speaker, descriptions[attachment.imageId], entry.text)
            is Attachment.Voice -> MessageSpeech.Voice(entry.speaker, spokenSeconds(voiceDurationMillis(entry.text)), entry.text)
        }
}

@Composable
internal fun MessageSpeech.text(): String = when (this) {
    is MessageSpeech.Text -> stringResource(Res.string.a11y_message, speaker, text)

    is MessageSpeech.Photo ->
        description?.let { stringResource(Res.string.a11y_photo_message, speaker, it, caption) }
            ?: stringResource(Res.string.a11y_photo_message_plain, speaker, caption)

    is MessageSpeech.Voice ->
        stringResource(Res.string.a11y_voice_message, speaker, stringResource(Res.string.a11y_seconds, seconds), transcript)
}

internal suspend fun MessageSpeech.spokenText(): String = when (this) {
    is MessageSpeech.Text -> getString(Res.string.a11y_message, speaker, text)

    is MessageSpeech.Photo ->
        description?.let { getString(Res.string.a11y_photo_message, speaker, it, caption) }
            ?: getString(Res.string.a11y_photo_message_plain, speaker, caption)

    is MessageSpeech.Voice -> getString(Res.string.a11y_voice_message, speaker, getString(Res.string.a11y_seconds, seconds), transcript)
}
