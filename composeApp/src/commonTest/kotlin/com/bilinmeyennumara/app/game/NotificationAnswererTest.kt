package com.bilinmeyennumara.app.game

import com.bilinmeyennumara.platform.NotificationPermission
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Bildirim izni cevabı (E8 §5.5, gözden geçirme bulgusu): çift dokunuş yanlış cevap kaydetmemeli. */
class NotificationAnswererTest {
    /** İzin penceresi: [answer] tamamlanana kadar açık kalır. */
    private class OpenDialog : NotificationPermission {
        val answer = CompletableDeferred<Boolean>()
        var requests = 0

        override suspend fun request(): Boolean {
            requests++
            return answer.await()
        }
    }

    @Test
    fun secondYesWhileTheDialogIsOpenIsIgnored() = runTest {
        val dialog = OpenDialog()
        val sent = mutableListOf<Pair<Int, Boolean>>()
        val answerer = NotificationAnswerer(this, dialog) { id, enabled -> sent += id to enabled }
        answerer.answer(promptId = 7, wantsNotifications = true)
        runCurrent()
        answerer.answer(promptId = 7, wantsNotifications = true)
        runCurrent()
        assertEquals(1, dialog.requests)
        assertEquals(emptyList(), sent)
        dialog.answer.complete(true)
        runCurrent()
        assertEquals(listOf(7 to true), sent)
    }

    @Test
    fun notNowIsSentAtOnceWithoutTheDialog() = runTest {
        val dialog = OpenDialog()
        val sent = mutableListOf<Pair<Int, Boolean>>()
        NotificationAnswerer(this, dialog) { id, enabled -> sent += id to enabled }.answer(promptId = 3, wantsNotifications = false)
        assertEquals(listOf(3 to false), sent)
        assertEquals(0, dialog.requests)
    }
}
