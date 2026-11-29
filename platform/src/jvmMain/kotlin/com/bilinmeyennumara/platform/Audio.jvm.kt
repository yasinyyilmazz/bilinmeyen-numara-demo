package com.bilinmeyennumara.platform

/** Masaüstü hedefi yalnız testler için: ses yok. */
actual fun PlatformContext.audioPlayer(): AudioPlayer = SilentAudioPlayer
