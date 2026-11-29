package com.bilinmeyennumara.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State

/**
 * Ekran okuyucu (Android TalkBack, iOS VoiceOver) açık mı (E9 §7); açılıp kapanınca değişir. Şimdilik yalnız delil adımında
 * kullanılır: ekran okuyucu açıkken delil kendiliğinden bulunmuş sayılır (E9 §3.5).
 */
@Composable
expect fun rememberScreenReaderOn(): State<Boolean>
