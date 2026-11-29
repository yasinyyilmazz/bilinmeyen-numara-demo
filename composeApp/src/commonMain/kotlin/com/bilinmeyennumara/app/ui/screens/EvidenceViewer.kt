package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_close
import com.bilinmeyennumara.app.resources.a11y_photo
import com.bilinmeyennumara.app.resources.evidence_hint_look
import com.bilinmeyennumara.app.resources.evidence_hint_mark
import com.bilinmeyennumara.app.resources.evidence_show
import com.bilinmeyennumara.app.resources.evidence_title
import com.bilinmeyennumara.app.resources.game_evidence_found
import com.bilinmeyennumara.app.resources.game_evidence_missed
import com.bilinmeyennumara.app.resources.photo_zoom_hint
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.PhotoRef
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.design.ChoiceCard
import com.bilinmeyennumara.app.ui.design.PHOTO_ASPECT
import com.bilinmeyennumara.app.ui.design.ZoomablePhoto
import org.jetbrains.compose.resources.stringResource

/**
 * Delil (E6): oyuncu fotoğrafı yakınlaştırıp kaydırır, gördüğü ayrıntının üstüne dokunup işaretler ve karaktere gösterir.
 * İşaret bölgenin içindeyse (parmak payıyla) bulunmuş sayılır; tek deneme. Bölgenin koordinatı yoksa (taslak içerik)
 * "Bir şey buldum / Göremedim" ile cevaplanır. Kapatınca soru açık kalır; oyuncu yeniden bakabilir.
 */
@Composable
internal fun EvidenceViewer(evidence: GamePrompt.Evidence, onAnswer: (found: Boolean) -> Unit, onClose: () -> Unit) {
    var mark by remember(evidence) { mutableStateOf<Offset?>(null) }
    var tolerance by remember(evidence) { mutableFloatStateOf(0f) }
    // Açan dokunuşun ikincisi alttaki "Göremedim"e gelmesin.
    val settled by rememberSettled(evidence)
    val answer: (Boolean) -> Unit = { found -> if (settled) onAnswer(found) }
    val region = evidence.region
    ViewerLayout(
        title = stringResource(Res.string.evidence_title),
        hint = stringResource(if (region != null) Res.string.evidence_hint_mark else Res.string.evidence_hint_look),
        onClose = onClose,
        photo = { modifier ->
            ZoomablePhoto(
                photo = PhotoRef(evidence.photoId),
                highlight = region,
                mark = mark,
                onMark =
                if (region != null) {
                    { point, finger ->
                        mark = point
                        tolerance = finger
                    }
                } else {
                    null
                },
                modifier = modifier,
            )
        },
    ) {
        val marked = mark
        if (region == null) {
            ChoiceCard(text = stringResource(Res.string.game_evidence_found), onClick = { answer(true) })
        } else {
            // Kart baştan yerinde (işaretlenene kadar sönük): işaretleyince fotoğraf kaymasın.
            ChoiceCard(
                text = stringResource(Res.string.evidence_show),
                enabled = marked != null,
                onClick = { if (marked != null) answer(region.contains(marked.x, marked.y, tolerance)) },
            )
        }
        ChoiceCard(text = stringResource(Res.string.game_evidence_missed), onClick = { answer(false) })
    }
}

/** Delil tam ekran; geri tuşu kapatır (soru açık kalır). */
@Composable
internal fun EvidenceDialog(evidence: GamePrompt.Evidence, onAnswer: (found: Boolean) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        EvidenceViewer(evidence, onAnswer, onClose)
    }
}

/** Fotoğrafı tam ekran, yakınlaştırılabilir gösterir (sohbetteki fotoğraf, Arşiv). Geri tuşu ya da "Kapat" kapatır. */
@Composable
internal fun PhotoDialog(photoId: String, caption: String?, onClose: () -> Unit, folder: String = ImageFolder.IMAGE) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ViewerLayout(
            title = caption ?: stringResource(Res.string.a11y_photo),
            hint = stringResource(Res.string.photo_zoom_hint),
            onClose = onClose,
            photo = { modifier -> ZoomablePhoto(photo = PhotoRef(photoId, folder), modifier = modifier) },
        )
    }
}

/** Görüntüleyici iskeleti: üstte başlık ve "Kapat", ipucu, ortada fotoğraf (oranı korunarak), altta eylemler. */
@Composable
private fun ViewerLayout(
    title: String,
    hint: String,
    onClose: () -> Unit,
    photo: @Composable (Modifier) -> Unit,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Bn.colors.background).safeDrawingPadding().padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, style = Bn.typography.title, color = Bn.colors.textPrimary, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(Res.string.a11y_close),
                style = Bn.typography.label,
                color = Bn.colors.textSecondary,
                modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onClose)
                    .padding(horizontal = BnSpacing.sm, vertical = 12.dp),
            )
        }
        Text(text = hint, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            photo(Modifier.aspectRatio(PHOTO_ASPECT))
        }
        actions()
    }
}
