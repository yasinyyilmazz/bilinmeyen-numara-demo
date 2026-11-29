package com.bilinmeyennumara.platform

/** iOS ses köprüsü (AVAudioPlayer) N2'de yazılır; o zamana kadar sessiz. */
actual fun PlatformContext.audioPlayer(): AudioPlayer = SilentAudioPlayer
