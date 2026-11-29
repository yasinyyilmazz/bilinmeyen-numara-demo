package com.bilinmeyennumara.app.ui.design

import kotlin.test.Test
import kotlin.test.assertEquals

/** Yazı ölçeği sınırı (E9 §4). */
class FontScaleTest {
    @Test
    fun fontScaleIsCappedAt2() {
        assertEquals(2f, effectiveFontScale(system = 2f, app = 1.3f))
        assertEquals(1.3f, effectiveFontScale(system = 1f, app = 1.3f))
        assertEquals(1.35f, effectiveFontScale(system = 1.5f, app = 0.9f), absoluteTolerance = 0.0001f)
    }
}
