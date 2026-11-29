package com.bilinmeyennumara.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Çalan ya da duraklatılmış sesli mesaj (F2). [durationMillis] dosya açılana kadar 0. */
data class VoicePlayback(val uri: String, val positionMillis: Long, val durationMillis: Long, val playing: Boolean)

/**
 * Oyunun sesleri (F2): müzik ve ortam döngüsü, tek seferlik efekt, sesli mesaj. Dosya adresleri ortak taraftan gelir
 * (Compose Resources). Dosya açılamazsa o ses sessiz kalır, hata vermez. Ayarlara uyulmasını ortak taraf sağlar.
 *
 * Başka bir uygulama ses çalınca (ses odağı kaybı) her şey durur, odak dönünce sürer. Uygulama arka plana geçince
 * [pause], ön plana dönünce [resume] çağrılır. Bütün çağrılar ana iş parçacığından yapılır.
 */
interface AudioPlayer {
    /** Müzik döngüsü; null susturur. Çalan adres yeniden verilirse baştan başlamaz. */
    fun music(uri: String?)

    /** Ortam sesi döngüsü (yağmur, uğultu); null susturur. */
    fun ambience(uri: String?)

    /** Tek seferlik efekt; bir öncekini keser. */
    fun effect(uri: String)

    /** Sesli mesaj: başka bir mesaj çalıyorsa onu keser ve [uri]'yi baştan çalar; aynı mesajsa duraklatır ya da sürdürür. */
    fun toggleVoice(uri: String)

    /** Sesli mesajı durdurur (sohbetten çıkınca). */
    fun stopVoice()

    val voice: StateFlow<VoicePlayback?>

    fun pause()

    fun resume()
}

/** Ses çalmayan oynatıcı: masaüstü testleri ve henüz köprüsü yazılmamış platformlar (iOS: N2). */
object SilentAudioPlayer : AudioPlayer {
    override val voice: StateFlow<VoicePlayback?> = MutableStateFlow(null)

    override fun music(uri: String?) = Unit

    override fun ambience(uri: String?) = Unit

    override fun effect(uri: String) = Unit

    override fun toggleVoice(uri: String) = Unit

    override fun stopVoice() = Unit

    override fun pause() = Unit

    override fun resume() = Unit
}

expect fun PlatformContext.audioPlayer(): AudioPlayer
