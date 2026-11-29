package com.bilinmeyennumara.app.ui.screens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.bilinmeyennumara.engine.model.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PhoneMomentTest {
    @Test
    fun cameraMovesFromFullScreenToAPhoneHeldInTheRoom() {
        val scene = phoneTransform(0f)
        assertEquals(1f, scene.scale)
        assertEquals(0f, scene.rotationDegrees, absoluteTolerance = 1e-6f)
        assertEquals(0f, scene.offsetFraction, absoluteTolerance = 1e-6f)
        assertEquals(0f, scene.cornerDp, absoluteTolerance = 1e-6f)
        val held = phoneTransform(1f)
        assertEquals(0.8f, held.scale)
        assertTrue(held.rotationDegrees < 0f && held.offsetFraction > 0f && held.cornerDp > 0f)
        // Animasyon sınırın dışına taşarsa (yaylanma) telefon ölçüsü bozulmaz.
        assertEquals(held, phoneTransform(1.2f))
        assertEquals(phoneTransform(0f), phoneTransform(-0.1f))
    }

    @Test
    fun lightFlickersAndEndsAtItsTarget() {
        val off = flickerSteps(toDark = true)
        val on = flickerSteps(toDark = false)
        assertEquals(DARK, off.last().first)
        assertEquals(1f, on.last().first)
        // Titreme: hedefe gitmeden önce en az bir kez geri döner.
        assertTrue(off.zipWithNext().any { (a, b) -> b.first > a.first })
        assertTrue(off.sumOf { it.second } in 300..800)
    }

    @Test
    fun theSameRoomAlwaysLooksTheSame() {
        assertEquals(roomLayout("oda_karanlik"), roomLayout("oda_karanlik"))
        val sides = listOf("oda_karanlik", "oda_mutfak", "oda_yatak", "koridor_ust", "a", "b").map { roomLayout(it).doorOnLeft }.toSet()
        assertEquals(setOf(true, false), sides)
        val left = RoomLayout(doorOnLeft = true)
        assertNotEquals(left.doorX, RoomLayout(doorOnLeft = false).doorX)
        assertTrue(left.doorX in 0f..1f)
    }

    @Test
    fun roomImageCropsLikeFillAndThePhantomStandsInTheDoorGap() {
        // 1080×2340 görsel, 1080×1920 ekran: üstten ve alttan eşit kırpılır.
        val crop = cropOf(1080, 2340, Size(1080f, 1920f))
        assertEquals(IntOffset(0, 210), crop.offset)
        assertEquals(IntSize(1080, 1920), crop.size)
        val door = Region(0.9f, 0.5f, 0.05f, 0.4f)
        val figure = figureIn(door, crop, Size(1080f, 1920f))
        assertEquals(972f, figure.left, absoluteTolerance = 0.5f)
        assertEquals(54f, figure.width, absoluteTolerance = 0.5f)
        // Gölge aralığın içinde kalır.
        assertTrue(figure.top >= 0.5f * 2340 - 210 && figure.bottom <= 0.9f * 2340 - 210 + 0.5f)
    }
}
