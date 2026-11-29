package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.game.GameAction
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.game_dev_skip_wait
import com.bilinmeyennumara.app.resources.inbox_wait_battery
import com.bilinmeyennumara.app.resources.wait_balance
import com.bilinmeyennumara.app.resources.wait_buy_keys
import com.bilinmeyennumara.app.resources.wait_free_first
import com.bilinmeyennumara.app.resources.wait_free_hint
import com.bilinmeyennumara.app.resources.wait_free_left
import com.bilinmeyennumara.app.resources.wait_skip_ad
import com.bilinmeyennumara.app.resources.wait_skip_ad_left
import com.bilinmeyennumara.app.resources.wait_skip_ad_limit
import com.bilinmeyennumara.app.resources.wait_skip_ad_loading
import com.bilinmeyennumara.app.resources.wait_skip_ad_soon
import com.bilinmeyennumara.app.resources.wait_skip_club
import com.bilinmeyennumara.app.resources.wait_skip_club_detail
import com.bilinmeyennumara.app.resources.wait_skip_club_member
import com.bilinmeyennumara.app.resources.wait_skip_keys
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.design.ChoiceCard
import com.bilinmeyennumara.app.ui.design.WaitCounter
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.engine.save.WaitCause
import com.bilinmeyennumara.platform.AdState
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Clock

/**
 * Alt panelden çıkan eylemler: akışa giden eylem ya da başka ekrana geçiş.
 * [onAnswerNotifications] bildirim izni sorusunun cevabı (E8 §5.5): true ise ekran önce telefonun izin penceresini açar.
 */
internal class PanelCallbacks(
    val onAction: (GameAction) -> Unit,
    val onOpenEvidence: () -> Unit,
    val onOpenStore: () -> Unit,
    val onOpenEndingCard: (season: Int, endingId: String) -> Unit,
    val onAnswerNotifications: (wantsNotifications: Boolean) -> Unit,
    val onOpenInbox: () -> Unit,
)

/**
 * Bekleme kartındaki atlama seçenekleri için: anahtar bakiyesi, Kulüp üyeliği, ödüllü reklamın durumu ve bugün kalan
 * reklam hakkı (F4), ekonomi kuralları (bedel, reklamın kısalttığı süre). [freeSkipsLeft] kalan ücretsiz atlama
 * (E8 §5.4); ekonomi kaydı okunamıyorsa ya da henüz okunmadıysa null (düğme gösterilmez).
 */
data class WaitOffer(
    val keys: Int = 0,
    val clubActive: Boolean = false,
    val ads: AdState = AdState.UNAVAILABLE,
    val adsLeft: Int = 0,
    val rules: EconomyRules = EconomyRules(),
    val freeSkipsLeft: Int? = null,
)

/**
 * Bekleme kartı (E7): "Selin 47 dakika sonra yazacak", geri sayım ve atlama seçenekleri (anahtar, reklam, Kulüp).
 * Beklemek her zaman ücretsiz. Bakiye yetiyorsa anahtarla atlanır, yetmiyorsa satır mağazayı açar; Kulüp üyesi hemen atlar,
 * üye değilse mağaza açılır; reklam hazırsa ve bugün hak kaldıysa izlenir (H2, F4). Geliştirme sürümünde ücretsiz atlama da var.
 */
@Composable
internal fun WaitPanel(
    prompt: GamePrompt.Wait,
    developerTools: Boolean,
    offer: WaitOffer,
    callbacks: PanelCallbacks,
    clock: Clock = koinInject(),
) {
    var now by remember { mutableLongStateOf(clock.now().toEpochMilliseconds()) }
    LaunchedEffect(prompt) {
        while (true) {
            now = clock.now().toEpochMilliseconds()
            delay(TICK_MILLIS)
        }
    }
    val remaining = (prompt.untilEpochMillis - now).coerceIn(0, prompt.totalMillis)
    val label = if (prompt.cause == WaitCause.BATTERY) stringResource(Res.string.inbox_wait_battery) else prompt.notification
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(BnSpacing.cardRadius)).background(Bn.colors.card).padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        WaitCounter(label = label, remainingMillis = remaining, totalMillis = prompt.totalMillis)
        FreeSkipButton(left = offer.freeSkipsLeft, limit = offer.rules.freeSkips, onClick = { callbacks.onAction(GameAction.FreeSkip) })
        Text(text = stringResource(Res.string.wait_free_hint), style = Bn.typography.caption, color = Bn.colors.textSecondary)
        val cost = offer.rules.skipKeys(remaining)
        val canPay = offer.keys >= cost
        SkipOption(
            title = stringResource(Res.string.wait_skip_keys, cost),
            detail = stringResource(Res.string.wait_balance, offer.keys),
            action = stringResource(Res.string.wait_buy_keys).takeUnless { canPay },
            enabled = true,
            onClick = if (canPay) ({ callbacks.onAction(GameAction.KeySkip) }) else callbacks.onOpenStore,
        )
        AdOption(offer, onWatch = { callbacks.onAction(GameAction.AdShorten) })
        SkipOption(
            title = stringResource(Res.string.wait_skip_club),
            detail = stringResource(if (offer.clubActive) Res.string.wait_skip_club_member else Res.string.wait_skip_club_detail),
            enabled = true,
            onClick = if (offer.clubActive) ({ callbacks.onAction(GameAction.ClubSkip) }) else callbacks.onOpenStore,
        )
    }
    if (developerTools) {
        ChoiceCard(text = stringResource(Res.string.game_dev_skip_wait), onClick = {
            callbacks.onAction(GameAction.SkipWait)
        })
    }
}

/**
 * Ücretsiz atlama (E8 §5.4): hak kaldıkça kartın en üstünde, vurgu renginde. Hiç kullanılmadıysa "ilki bedava", sonra
 * kalan hak. Hak yoksa ya da ekonomi kaydı okunamıyorsa ([left] null) hiç görünmez.
 */
@Composable
private fun FreeSkipButton(left: Int?, limit: Int, onClick: () -> Unit) {
    if (left == null || left <= 0) return
    val text = if (left >= limit) stringResource(Res.string.wait_free_first) else stringResource(Res.string.wait_free_left, left)
    ChoiceCard(text = text, onClick = onClick, selected = true)
}

/**
 * Reklam satırı (F4): hazırsa ve bugün hak kaldıysa açık; değilse neden kapalı olduğunu söyler (yakında, hazırlanıyor,
 * bugünlük hak bitti).
 */
@Composable
private fun AdOption(offer: WaitOffer, onWatch: () -> Unit) {
    val minutes = offer.rules.adShortening.inWholeMinutes.toInt()
    val detail =
        when {
            offer.ads == AdState.UNAVAILABLE -> stringResource(Res.string.wait_skip_ad_soon, minutes)
            offer.adsLeft <= 0 -> stringResource(Res.string.wait_skip_ad_limit)
            offer.ads == AdState.LOADING -> stringResource(Res.string.wait_skip_ad_loading, minutes)
            else -> stringResource(Res.string.wait_skip_ad_left, minutes, offer.adsLeft)
        }
    SkipOption(
        title = stringResource(Res.string.wait_skip_ad),
        detail = detail,
        enabled = offer.ads == AdState.READY && offer.adsLeft > 0,
        onClick = onWatch,
    )
}

/** Atlama seçeneği satırı: ne yapar, ayrıntı (bedel, bakiye) ve varsa sağda eylem ("Anahtar al"). */
@Composable
private fun SkipOption(title: String, detail: String, enabled: Boolean, onClick: () -> Unit, action: String? = null) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = BnSpacing.minTouch)
            .clip(RoundedCornerShape(BnSpacing.sm))
            .background(Bn.colors.surfaceRaised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = BnSpacing.md, vertical = BnSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = Bn.typography.label, color = if (enabled) Bn.colors.textPrimary else Bn.colors.textDisabled)
            Text(text = detail, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        }
        action?.let { Text(text = it, style = Bn.typography.label, color = Bn.accent.accent) }
    }
}

private const val TICK_MILLIS = 1_000L
