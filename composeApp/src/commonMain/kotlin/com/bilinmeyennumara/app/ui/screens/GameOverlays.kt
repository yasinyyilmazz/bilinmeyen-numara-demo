package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bilinmeyennumara.app.game.GameAction
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.app.game.GameViewModel
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_evidence_found
import com.bilinmeyennumara.app.resources.a11y_evidence_found_plain
import com.bilinmeyennumara.app.resources.memory_note
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.platform.rememberScreenReaderOn
import org.jetbrains.compose.resources.stringResource

/**
 * Oyun ekranının üstündekiler: ekran okuyucu duyuruları (E9 §8), mesaj titreşimi (F3), ekran okuyucuyla delil (E9 §3.5),
 * büyütülmüş fotoğraf
 * ve delil ekranı (E6).
 */
@Composable
internal fun GameOverlays(
    state: GameUiState,
    viewModel: GameViewModel,
    viewing: MutableState<HistoryEntry.Message?>,
    evidenceOpen: MutableState<Boolean>,
) {
    GameAnnouncer(state)
    MessageHaptics(state)
    val screenReader by rememberScreenReaderOn()
    // Ekran okuyucu açıkken delil kendiliğinden bulunmuş sayılır; açık delil ekranı kapanır.
    LaunchedEffect(state.promptId, screenReader) {
        if (screenReader && state.prompt is GamePrompt.Evidence) {
            evidenceOpen.value = false
            viewModel.evidenceFoundByScreenReader(state.promptId)
        }
    }
    viewing.value?.let { PhotoViewer(it, onClose = { viewing.value = null }) }
    val evidence = state.prompt as? GamePrompt.Evidence
    if (evidence != null && evidenceOpen.value) {
        val promptId = state.promptId
        EvidenceDialog(
            evidence = evidence,
            onAnswer = { found ->
                evidenceOpen.value = false
                viewModel.send(promptId, GameAction.AnswerEvidence(found))
            },
            onClose = { evidenceOpen.value = false },
        )
    }
}

/** Kısa süreli notlar: "Selin bunu hatırlayacak." (E8) ve ekran okuyucuyla bulunan delil (E9 §3.5). */
@Composable
internal fun GameNotes(state: GameUiState, viewModel: GameViewModel, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(BnSpacing.xs)) {
        val memory = state.memoryNote
        TransientNote(memory?.let { stringResource(Res.string.memory_note, it.name) }, memory?.id, onShown = viewModel::memoryNoteShown)
        val evidence = state.evidenceNote
        val evidenceText =
            evidence?.let { note ->
                note.description?.let { stringResource(Res.string.a11y_evidence_found, it) }
                    ?: stringResource(Res.string.a11y_evidence_found_plain)
            }
        TransientNote(evidenceText, evidence?.id, onShown = viewModel::evidenceNoteShown)
    }
}
