package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress

/**
 * Bitmiş bölümü yeniden oynatır (H5): durum bölümün başındakine ([StoryProgress.replayPoint]) döner, bölüm bitmemiş sayılır.
 * Sohbet geçmişi ve alınan sonlar korunur. Bölüm yeniden oynanamıyorsa ([StoryProgress.replayable] null) hata.
 */
fun StoryProgress.replayed(): StoryProgress {
    val point = replayPoint
    val ref = replayable()
    require(point != null && ref != null) { "Bölüm yeniden oynanamaz" }
    return copy(
        position = Position(ref.season, ref.episode, 0),
        flags = point.flags,
        trust = point.trust,
        battery = point.battery,
        gallery = point.gallery,
        stage = point.stage,
        choices = point.choices,
        pendingWait = null,
        choiceDeadlineEpochMillis = null,
        completedEpisodes = completedEpisodes - ref,
    )
}
