package com.bilinmeyennumara.app.ui.screens

/** Ana ekrandan gidilebilecek yerler. */
data class InboxNavigation(
    /** Bir numaranın sohbetini açar. */
    val onOpenChat: (String) -> Unit,
    val onOpenStore: () -> Unit,
    val onOpenDailyReward: () -> Unit,
    val onOpenEndings: () -> Unit,
    val onOpenSettings: () -> Unit,
)
