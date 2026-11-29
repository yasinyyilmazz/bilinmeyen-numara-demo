package com.bilinmeyennumara.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/** Masaüstü hedefi yalnız arayüz testleri için: ekran okuyucu yok (testler değeri ekrana parametreyle verir). */
@Composable
actual fun rememberScreenReaderOn(): State<Boolean> = remember { mutableStateOf(false) }
