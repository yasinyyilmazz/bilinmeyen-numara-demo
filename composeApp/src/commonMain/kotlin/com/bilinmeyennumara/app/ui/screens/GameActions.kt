package com.bilinmeyennumara.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.bilinmeyennumara.app.analytics.GameAnalytics
import com.bilinmeyennumara.app.analytics.GameEvent
import com.bilinmeyennumara.app.game.GameAction
import com.bilinmeyennumara.app.game.GameViewModel
import com.bilinmeyennumara.app.game.NotificationAnswerer
import com.bilinmeyennumara.app.game.Today
import com.bilinmeyennumara.app.review.ReviewPolicy
import com.bilinmeyennumara.app.store.Purchases
import com.bilinmeyennumara.data.EconomyRepository
import com.bilinmeyennumara.data.EconomyState
import com.bilinmeyennumara.data.KeyWallet
import com.bilinmeyennumara.engine.economy.EconomyRules
import com.bilinmeyennumara.platform.RewardedAds
import com.bilinmeyennumara.platform.rememberNotificationPermission
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Panelden gelen eylemi akışa gönderir. Reklamla kısaltma (F4) önce reklamı gösterir; eylem ancak oyuncu ödülü kazanınca
 * gider (reklam kapatılırsa ya da gösterilemezse hiçbir şey olmaz). Eylem o anki sorunun kimliğiyle gider.
 */
@Composable
internal fun rememberActionSender(
    viewModel: GameViewModel,
    ads: RewardedAds = koinInject(),
    analytics: GameAnalytics = koinInject(),
): (promptId: Int, GameAction) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(viewModel, ads, scope) {
        { promptId: Int, action: GameAction ->
            if (action == GameAction.AdShorten) {
                scope.launch {
                    val rewarded = ads.show()
                    analytics.log(GameEvent.AdWatched(rewarded))
                    if (rewarded) viewModel.send(promptId, action)
                }
            } else {
                viewModel.send(promptId, action)
            }
        }
    }
}

/** Bildirim izni sorusunun cevabı (E8 §5.5); çift dokunuş ve pencere davranışı [NotificationAnswerer]'da. */
@Composable
internal fun rememberNotificationAnswer(viewModel: GameViewModel): (promptId: Int, wantsNotifications: Boolean) -> Unit {
    val permission = rememberNotificationPermission()
    val scope = rememberCoroutineScope()
    val answerer =
        remember(viewModel, permission, scope) {
            NotificationAnswerer(scope, permission) { id, enabled -> viewModel.send(id, GameAction.AnswerNotification(enabled)) }
        }
    return answerer::answer
}

/**
 * Bekleme kartının atlama seçenekleri (H2): cüzdan (H1), Kulüp (F5), reklamın durumu ve bugün kalan reklam hakkı (F4),
 * ücretsiz atlama hakları (E8). Ekonomi kaydı okunamıyorsa ücretsiz atlama ve reklam gösterilmez.
 */
@Composable
internal fun rememberWaitOffer(): WaitOffer {
    val keys by koinInject<KeyWallet>().balance.collectAsState(0)
    val club by koinInject<Purchases>().clubActive.collectAsState(false)
    val ads by koinInject<RewardedAds>().state.collectAsState()
    val rules = koinInject<EconomyRules>()
    val economy = koinInject<EconomyRepository>()
    val today = koinInject<Today>()
    val counts =
        remember(economy, rules, today) {
            economy.state
                .map<EconomyState, Pair<Int, Int>?> {
                    it.freeSkipsLeft(rules.freeSkips) to (rules.adsPerDay - it.adsWatchedOn(today.date().toString())).coerceAtLeast(0)
                }.catch { emit(null) }
        }
    val left by counts.collectAsState(null)
    return WaitOffer(keys = keys, clubActive = club, ads = ads, adsLeft = left?.second ?: 0, rules = rules, freeSkipsLeft = left?.first)
}

/** Bekleme kartı göründü: değerlendirme penceresi 10 dakika istenmez (F7). */
@Composable
internal fun WaitSeen(waiting: Boolean, policy: ReviewPolicy = koinInject()) {
    LaunchedEffect(waiting) { if (waiting) policy.negativeMoment() }
}
