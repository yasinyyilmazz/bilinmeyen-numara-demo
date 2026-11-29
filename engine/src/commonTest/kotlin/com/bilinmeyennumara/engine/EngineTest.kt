package com.bilinmeyennumara.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class EngineTest {
    @Test
    fun formatVersionStartsAtOne() {
        assertEquals(4, Engine.STORY_FORMAT_VERSION)
    }
}
