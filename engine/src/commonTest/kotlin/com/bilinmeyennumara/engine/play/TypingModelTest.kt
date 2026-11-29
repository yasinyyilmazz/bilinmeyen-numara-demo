package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.Node
import kotlin.test.Test
import kotlin.test.assertEquals

class TypingModelTest {
    private val model = TypingModel()

    private fun millis(text: String, attachment: Attachment? = null, fromPlayer: Boolean = false) =
        model.millisFor(Node.Message(1, "Selin", text, attachment), fromPlayer)

    @Test
    fun textGrowsWithLengthWithinBounds() {
        assertEquals(700, millis("ok"))
        assertEquals(940, millis("orada mısın"))
        assertEquals(4_000, millis("x".repeat(200)))
    }

    @Test
    fun playerMessagesAreInstant() {
        assertEquals(0, millis("buradayım", fromPlayer = true))
    }

    @Test
    fun attachmentsHaveTheirOwnDurations() {
        assertEquals(1_500, millis("", Attachment.Photo("p")))
        assertEquals(2_200, millis("bak", Attachment.Photo("p")))
        assertEquals(4_000, millis("x".repeat(200), Attachment.Photo("p")))
        assertEquals(2_500, millis("uzun bir yazılı hâl", Attachment.Voice("v")))
    }
}
