package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.Node

/**
 * "Yazıyor…" süresinin hesabı. Değerler Remote Config'ten (G5) güncellenebilsin diye ayrı bir ayar nesnesidir.
 *
 * Metin: [baseMillis] + karakter başına [perCharMillis], [minMillis]–[maxMillis] arasında.
 * Fotoğraf: [photoMillis] (+ altındaki yazı). Sesli mesaj: [voiceMillis] (kaydediyor…).
 * Oyuncunun kendi mesajı ("Sen") beklemeden gider.
 */
data class TypingModel(
    val baseMillis: Long = 500,
    val perCharMillis: Long = 40,
    val minMillis: Long = 700,
    val maxMillis: Long = 4_000,
    val photoMillis: Long = 1_500,
    val voiceMillis: Long = 2_500,
) {
    fun millisFor(message: Node.Message, fromPlayer: Boolean): Long {
        if (fromPlayer) return 0
        val textMillis = if (message.text.isEmpty()) {
            0
        } else {
            (baseMillis + perCharMillis * message.text.length).coerceIn(
                minMillis,
                maxMillis,
            )
        }
        return when (message.attachment) {
            is Attachment.Photo -> (photoMillis + textMillis).coerceAtMost(maxMillis)
            is Attachment.Voice -> voiceMillis
            null -> textMillis
        }
    }
}
