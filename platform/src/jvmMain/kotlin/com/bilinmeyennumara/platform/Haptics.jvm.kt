package com.bilinmeyennumara.platform

/** Masaüstü hedefi yalnız testler için: titreşim yok. */
actual fun PlatformContext.haptics(): Haptics = Haptics { }
