package com.bilinmeyennumara.platform

/** Titreşim desenleri (F3): mesaj düşünce kısa bir dokunuş (rapor), `@efekt titresim` için desen. */
enum class HapticPattern { MESSAGE, EFFECT }

/** Telefonun titreşimi (F3). Ayara uyulmasını ortak taraf sağlar; burası yalnız çalar. */
fun interface Haptics {
    fun play(pattern: HapticPattern)
}

expect fun PlatformContext.haptics(): Haptics
