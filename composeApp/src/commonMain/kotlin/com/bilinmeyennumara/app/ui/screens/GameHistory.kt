package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_close
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.rememberStoryImage
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.design.BubbleSide
import com.bilinmeyennumara.app.ui.design.PhotoGlyph
import com.bilinmeyennumara.app.ui.design.PhotoMessage
import com.bilinmeyennumara.app.ui.design.TextMessage
import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.save.HistoryEntry
import org.jetbrains.compose.resources.stringResource

/** Sohbet geçmişindeki bir satır: karakterin mesajı, oyuncunun mesajı ya da seçimi. */
@Composable
internal fun HistoryItem(
    entry: HistoryEntry,
    showSpeaker: Boolean,
    onOpenPhoto: (HistoryEntry.Message) -> Unit,
    descriptions: Map<String, String> = emptyMap(),
) {
    // Ekran okuyucu her satırı tek odak olarak okur (E9 §3.2): "Selin: orada mısın".
    val spoken = speechOf(entry, descriptions).text()
    when (entry) {
        is HistoryEntry.Choice ->
            TextMessage(
                text = entry.text,
                side = BubbleSide.OUTGOING,
                modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
            )

        is HistoryEntry.Message -> MessageItem(entry, showSpeaker, onOpenPhoto, spoken)
    }
}

@Composable
private fun MessageItem(entry: HistoryEntry.Message, showSpeaker: Boolean, onOpenPhoto: (HistoryEntry.Message) -> Unit, spoken: String) {
    val fromPlayer = entry.speaker == Engine.PLAYER_NAME
    val speaker = entry.speaker.takeIf { showSpeaker && !fromPlayer }
    val side = if (fromPlayer) BubbleSide.OUTGOING else BubbleSide.INCOMING
    val single = Modifier.clearAndSetSemantics { contentDescription = spoken }
    when (entry.attachment) {
        null -> TextMessage(text = entry.text, side = side, speaker = speaker, modifier = single)

        is Attachment.Photo -> {
            val open = { onOpenPhoto(entry) }
            val photo =
                Modifier.clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Image
                    onClick {
                        open()
                        true
                    }
                }
            val image = rememberStoryImage(ImageFolder.IMAGE, (entry.attachment as Attachment.Photo).imageId)
            PhotoMessage(
                caption = entry.text.ifEmpty { null },
                onOpen = open,
                speaker = speaker,
                modifier = photo,
                image = image?.let { BitmapPainter(it) },
            )
        }

        is Attachment.Voice ->
            VoiceItem(
                audioId = (entry.attachment as Attachment.Voice).audioId,
                transcript = entry.text,
                speaker = speaker,
                description = spoken,
            )
    }
}

/** Sohbetteki fotoğrafı tam ekran, yakınlaştırılabilir gösterir (E6). */
@Composable
internal fun PhotoViewer(entry: HistoryEntry.Message, onClose: () -> Unit) {
    val photo = entry.attachment as? Attachment.Photo ?: return
    PhotoDialog(photoId = photo.imageId, caption = entry.text.ifEmpty { null }, onClose = onClose)
}
