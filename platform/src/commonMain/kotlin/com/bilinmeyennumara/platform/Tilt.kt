package com.bilinmeyennumara.platform

import kotlinx.coroutines.flow.Flow

/**
 * Telefonun eğimi, yerçekimi yönünden (−1..1). [x] sağ kenar aşağı inince artı, [y] üst kenar aşağı inince artı.
 * Hareketli arka plan (parallax, E5) için.
 */
data class Tilt(val x: Float, val y: Float)

/**
 * Eğim akışı. Toplanırken sensör açık, toplama bitince kapanır (pil). Sensör yoksa akış hiç değer vermeden biter.
 * Android: yerçekimi sensörü (yoksa ivmeölçer). iOS: CoreMotion.
 */
expect fun PlatformContext.tilt(): Flow<Tilt>
