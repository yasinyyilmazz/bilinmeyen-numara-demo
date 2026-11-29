package com.bilinmeyennumara.platform

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

actual fun PlatformContext.haptics(): Haptics {
    val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
    return Haptics { pattern -> if (vibrator?.hasVibrator() == true) vibrator.vibrate(effectOf(pattern)) }
}

private fun effectOf(pattern: HapticPattern): VibrationEffect = when (pattern) {
    HapticPattern.MESSAGE -> VibrationEffect.createOneShot(MESSAGE_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE)
    HapticPattern.EFFECT -> VibrationEffect.createWaveform(EFFECT_TIMINGS, NO_REPEAT)
}

private const val MESSAGE_MILLIS = 25L
private const val NO_REPEAT = -1

/** Bekle, titre, bekle…: gerilimli üç vuruş. */
private val EFFECT_TIMINGS = longArrayOf(0, 80, 60, 140, 60, 220)
