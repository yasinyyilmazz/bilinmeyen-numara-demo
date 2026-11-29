package com.bilinmeyennumara.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.effects.LocalEffects
import kotlinx.coroutines.delay

/**
 * Kısa süreli not: "Selin bunu hatırlayacak." (E8 §5.3) ya da ekran okuyucuyla bulunan delilin notu (E9 §3.5).
 * [NOTE_VISIBLE_MILLIS] görünür, sonra solar ("Efektleri azalt" açıksa solmadan kaybolur). Her yeni not ([id]) yeniden
 * gösterilir. Bitince [onShown] çağrılır ve not durumdan silinir: ekran yeniden çizilince (döndürme, başka ekrandan dönüş)
 * bir daha çıkmaz. Ekran okuyucu bir kez, sözü kesmeden okur.
 */
@Composable
internal fun TransientNote(text: String?, id: Int?, onShown: (id: Int) -> Unit, modifier: Modifier = Modifier) {
    val reduce = LocalEffects.current.reduce
    val shown by rememberUpdatedState(onShown)
    var visible by remember(id) { mutableStateOf(id != null) }
    LaunchedEffect(id) {
        if (id != null) {
            delay(NOTE_VISIBLE_MILLIS)
            visible = false
            // Solma bitince sil: metin solarken boşalmasın.
            delay(FADE_OUT_MILLIS.toLong())
            shown(id)
        }
    }
    AnimatedVisibility(
        visible = visible && text != null,
        modifier = modifier,
        enter = if (reduce) EnterTransition.None else fadeIn(),
        exit = if (reduce) ExitTransition.None else fadeOut(tween(FADE_OUT_MILLIS)),
    ) {
        Text(
            text = text.orEmpty(),
            style = Bn.typography.caption,
            color = Bn.accent.accent,
            modifier =
            Modifier
                .clip(RoundedCornerShape(BnSpacing.sm))
                .background(Bn.colors.card)
                .padding(horizontal = BnSpacing.sm, vertical = BnSpacing.xs)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Notun ekranda kalma süresi. */
internal const val NOTE_VISIBLE_MILLIS = 4_000L

/** Notun solma süresi. */
internal const val FADE_OUT_MILLIS = 300
