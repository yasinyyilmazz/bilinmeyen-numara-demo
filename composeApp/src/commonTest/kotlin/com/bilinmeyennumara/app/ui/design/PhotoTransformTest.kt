package com.bilinmeyennumara.app.ui.design

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Delil ekranında dokunuşun fotoğraftaki yeri (E6): yakınlaştırma ve kaydırma bunu bozmamalı. */
class PhotoTransformTest {
    private val frame = Size(300f, 400f)

    private fun assertNear(expected: Offset, actual: Offset) {
        assertTrue((expected - actual).getDistance() < 1e-3f, "beklenen $expected, bulunan $actual")
    }

    @Test
    fun withoutZoomTheFrameIsThePhoto() {
        assertNear(Offset(0.5f, 0.5f), PhotoTransform().toPhoto(Offset(150f, 200f), frame))
        assertNear(Offset(0.2f, 0.25f), PhotoTransform().toPhoto(Offset(60f, 100f), frame))
        // Çerçevenin dışı fotoğrafın kenarına kırpılır.
        assertNear(Offset(0f, 1f), PhotoTransform().toPhoto(Offset(-20f, 900f), frame))
    }

    @Test
    fun pinchKeepsThePointUnderTheFingers() {
        val fingers = Offset(60f, 80f)
        val zoomed = PhotoTransform().zoomed(fingers, pan = Offset.Zero, zoom = 2f, frame = frame)
        assertEquals(2f, zoomed.scale)
        assertNear(PhotoTransform().toPhoto(fingers, frame), zoomed.toPhoto(fingers, frame))
        // İki yön birbirinin tersi: işaret yakınlaştırınca fotoğrafla birlikte kayar.
        val mark = Offset(0.3f, 0.6f)
        assertNear(mark, zoomed.toPhoto(zoomed.toFrame(mark, frame), frame))
    }

    @Test
    fun scaleAndPanStayInsideThePhoto() {
        val center = Offset(150f, 200f)
        assertEquals(PhotoTransform.MAX_SCALE, PhotoTransform().zoomed(center, Offset.Zero, 10f, frame).scale)
        val back = PhotoTransform(2f, Offset(50f, 50f)).zoomed(center, Offset.Zero, 0.1f, frame)
        assertEquals(PhotoTransform(), back)
        val dragged = PhotoTransform(2f).zoomed(center, pan = Offset(10_000f, -10_000f), zoom = 1f, frame = frame)
        assertEquals(Offset(150f, -200f), dragged.offset)
    }

    @Test
    fun doubleTapZoomsInThenBack() {
        val zoomed = PhotoTransform().toggled(Offset(150f, 200f), frame)
        assertEquals(PhotoTransform.DOUBLE_TAP_SCALE, zoomed.scale)
        assertEquals(PhotoTransform(), zoomed.toggled(Offset(10f, 10f), frame))
    }

    @Test
    fun fingerToleranceShrinksWhenZoomedIn() {
        assertEquals(0.1f, PhotoTransform().tolerance(30f, frame), absoluteTolerance = 1e-6f)
        assertEquals(0.05f, PhotoTransform(2f).tolerance(30f, frame), absoluteTolerance = 1e-6f)
        assertEquals(0f, PhotoTransform().tolerance(30f, Size.Zero))
    }
}
