package com.bilinmeyennumara.app.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_masked_number
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.ui.design.maskedNumberEnding
import org.jetbrains.compose.resources.stringResource

/** Maskeli numara; ekran okuyucu kare karakterleri okumaz (E9 §3.1). Mesaj kutusu da kullanır. */
@Composable
internal fun MaskedNumber(story: StoryInfo, modifier: Modifier = Modifier) {
    val masked = stringResource(story.maskedNumber)
    val spoken = maskedNumberEnding(masked)?.let { stringResource(Res.string.a11y_masked_number, it) }
    Text(
        text = masked,
        style = Bn.typography.overline,
        color = Bn.colors.textSecondary,
        // Büyük yazıda (ölçek 2,0) sohbet çubuğunda iki satıra taşmasın.
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { spoken?.let { contentDescription = it } },
    )
}
