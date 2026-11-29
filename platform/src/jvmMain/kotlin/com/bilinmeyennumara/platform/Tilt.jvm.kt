package com.bilinmeyennumara.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Masaüstünde eğim sensörü yok: akış değer vermeden biter (hareketli arka plan ortada kalır). */
actual fun PlatformContext.tilt(): Flow<Tilt> = emptyFlow()
