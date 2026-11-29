package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_buy
import com.bilinmeyennumara.app.resources.store_club_active
import com.bilinmeyennumara.app.resources.store_club_benefit_early
import com.bilinmeyennumara.app.resources.store_club_benefit_keys
import com.bilinmeyennumara.app.resources.store_club_benefit_skip
import com.bilinmeyennumara.app.resources.store_club_section
import com.bilinmeyennumara.app.resources.store_club_terms
import com.bilinmeyennumara.app.resources.store_keys_amount
import com.bilinmeyennumara.app.resources.store_keys_section
import com.bilinmeyennumara.app.resources.store_price_missing
import com.bilinmeyennumara.app.resources.store_purchase_failed
import com.bilinmeyennumara.app.resources.store_restore
import com.bilinmeyennumara.app.resources.store_restore_done
import com.bilinmeyennumara.app.resources.store_starter_detail
import com.bilinmeyennumara.app.resources.store_title
import com.bilinmeyennumara.app.resources.store_unavailable
import com.bilinmeyennumara.app.store.StoreCatalog
import com.bilinmeyennumara.app.store.StoreState
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.NavButton
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.components.SectionLabel
import com.bilinmeyennumara.app.ui.design.KeyCounter
import com.bilinmeyennumara.platform.PurchaseOutcome
import org.jetbrains.compose.resources.stringResource

/**
 * Mağaza (E7; satın alma F5): anahtar paketleri, Numara Kulübü ve "Satın alımları geri yükle". Fiyatı mağazadan gelmeyen
 * ürün satın alınamaz. Abonelik bilgisi (yenilenme, iptal) rapordaki mağaza kurallarına göre satın alma düğmelerinin yanında.
 */
@Composable
fun StoreScreen(
    state: StoreState,
    onBack: () -> Unit,
    onBuy: (productId: String) -> Unit,
    onRestore: () -> Unit,
    note: StoreNote? = null,
) {
    ScreenScaffold(title = stringResource(Res.string.store_title), onBack = onBack) {
        KeyCounter(count = state.keys)
        if (state.prices.isEmpty()) InfoNote(stringResource(Res.string.store_unavailable))
        note?.let { InfoNote(stringResource(if (it.failed) Res.string.store_purchase_failed else Res.string.store_restore_done)) }
        SectionLabel(stringResource(Res.string.store_keys_section))
        if (state.starterOffer) {
            val starter = StoreCatalog.starterPack
            ProductRow(
                title = stringResource(starter.title),
                detail = stringResource(Res.string.store_starter_detail, starter.keys),
                price = state.prices[starter.productId],
                onBuy = { onBuy(starter.productId) },
            )
        }
        StoreCatalog.keyPacks.forEach { pack ->
            ProductRow(
                title = stringResource(pack.title),
                detail = stringResource(Res.string.store_keys_amount, pack.keys),
                price = state.prices[pack.productId],
                onBuy = { onBuy(pack.productId) },
            )
        }
        SectionLabel(stringResource(Res.string.store_club_section))
        ClubBenefits(active = state.clubActive)
        StoreCatalog.clubPlans.forEach { plan ->
            ProductRow(
                title = stringResource(plan.title),
                detail = stringResource(plan.renewal),
                price = state.prices[plan.productId],
                onBuy = { onBuy(plan.productId) },
            )
        }
        Text(text = stringResource(Res.string.store_club_terms), style = Bn.typography.caption, color = Bn.colors.textSecondary)
        NavButton(label = stringResource(Res.string.store_restore), onClick = onRestore, emphasized = false)
    }
}

@Composable
private fun ClubBenefits(active: Boolean) {
    Column(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.accent.container)
            .padding(BnSpacing.md),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        listOf(Res.string.store_club_benefit_skip, Res.string.store_club_benefit_early, Res.string.store_club_benefit_keys).forEach {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Bn.accent.accent))
                Text(text = stringResource(it), style = Bn.typography.body, color = Bn.colors.textPrimary)
            }
        }
        if (active) Text(text = stringResource(Res.string.store_club_active), style = Bn.typography.label, color = Bn.accent.accent)
    }
}

/** Bir ürün: adı, içeriği ve fiyat düğmesi (fiyat yoksa sönük). */
@Composable
private fun ProductRow(title: String, detail: String, price: String?, onBuy: () -> Unit) {
    val shape = RoundedCornerShape(BnSpacing.cardRadius)
    val priceText = price ?: stringResource(Res.string.store_price_missing)
    val description = stringResource(Res.string.a11y_buy, title, detail, priceText)
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = BnSpacing.choiceMinHeight)
            .clip(shape)
            .background(Bn.colors.surface)
            .clickable(enabled = price != null, role = Role.Button, onClick = onBuy)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            }.padding(horizontal = BnSpacing.md, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BnSpacing.md),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = Bn.typography.label, color = Bn.colors.textPrimary)
            Text(text = detail, style = Bn.typography.caption, color = Bn.colors.textSecondary)
        }
        Text(
            text = priceText,
            style = Bn.typography.numeric,
            color = if (price != null) Bn.accent.onAccent else Bn.colors.textDisabled,
            modifier =
            Modifier
                .clip(RoundedCornerShape(BnSpacing.sm))
                .background(if (price != null) Bn.accent.accent else Bn.colors.surfaceRaised)
                .padding(horizontal = BnSpacing.md, vertical = BnSpacing.sm),
        )
    }
}

/** Satın alma ya da geri yüklemeden sonra kısa not: başarısız satın alma ya da tamamlanan geri yükleme. */
data class StoreNote(val failed: Boolean, val id: Int) {
    companion object {
        /** Sonuca göre not; vazgeçildiyse, mağaza kapalıysa ya da satın alma tamamlandıysa (bakiye zaten artar) null. */
        fun after(outcome: PurchaseOutcome, restore: Boolean, previous: StoreNote?): StoreNote? {
            val id = (previous?.id ?: 0) + 1
            return when (outcome) {
                PurchaseOutcome.FAILED -> StoreNote(failed = true, id = id)
                PurchaseOutcome.DONE -> StoreNote(failed = false, id = id).takeIf { restore }
                PurchaseOutcome.CANCELLED, PurchaseOutcome.UNAVAILABLE -> null
            }
        }
    }
}
