package com.bilinmeyennumara.app.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class GameHistoryTest {
    @Test
    fun voiceDurationFollowsTheTranscriptWithinLimits() {
        assertEquals(2_000, voiceDurationMillis("dinle"))
        assertEquals(2_250, voiceDurationMillis("dinle ileri geri biri yürüyor"))
        assertEquals(30_000, voiceDurationMillis(List(200) { "kelime" }.joinToString(" ")))
        assertEquals(2_000, voiceDurationMillis(""))
    }
}
