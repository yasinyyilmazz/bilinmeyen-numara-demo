package com.bilinmeyennumara.app.ui.design

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center

/**
 * Yakınlaştırılmış fotoğrafın ölçeği ve kaydırması (piksel). Ölçek çerçevenin ortasından uygulanır (graphicsLayer);
 * fotoğraf çerçeveden hiç çekilmez: kaydırma kenarlara kadardır.
 */
internal data class PhotoTransform(val scale: Float = MIN_SCALE, val offset: Offset = Offset.Zero) {
    /** Çerçevedeki [point] fotoğrafın neresi (oran, 0..1). */
    fun toPhoto(point: Offset, frame: Size): Offset {
        if (frame.isEmpty()) return Offset.Zero
        val content = frame.center + (point - frame.center - offset) / scale
        return Offset((content.x / frame.width).coerceIn(0f, 1f), (content.y / frame.height).coerceIn(0f, 1f))
    }

    /** Fotoğraftaki [photoPoint] (oran) çerçevenin neresinde görünüyor. */
    fun toFrame(photoPoint: Offset, frame: Size): Offset {
        val content = Offset(photoPoint.x * frame.width, photoPoint.y * frame.height)
        return frame.center + (content - frame.center) * scale + offset
    }

    /** İki parmak hareketi: [centroid] altındaki nokta parmakların altında kalır ve [pan] kadar kayar. */
    fun zoomed(centroid: Offset, pan: Offset, zoom: Float, frame: Size): PhotoTransform {
        val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
        val content = frame.center + (centroid - frame.center - offset) / scale
        val moved = centroid + pan - frame.center - (content - frame.center) * newScale
        return PhotoTransform(newScale, moved.clamped(newScale, frame))
    }

    /** Çift dokunuş: yakınlaştırılmışsa geri döner, değilse dokunulan yere yaklaşır. */
    fun toggled(at: Offset, frame: Size): PhotoTransform = if (scale > MIN_SCALE + EPSILON) {
        PhotoTransform()
    } else {
        PhotoTransform().zoomed(at, Offset.Zero, DOUBLE_TAP_SCALE, frame)
    }

    /** Parmak payı, fotoğrafın oranı olarak: yakınlaştırınca aynı parmak fotoğrafta daha küçük bir yeri kaplar. */
    fun tolerance(fingerPx: Float, frame: Size): Float = if (frame.isEmpty()) 0f else fingerPx / (frame.minDimension * scale)

    private fun Offset.clamped(scale: Float, frame: Size): Offset {
        val maxX = (scale - 1f) * frame.width / 2f
        val maxY = (scale - 1f) * frame.height / 2f
        return Offset(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY, maxY))
    }

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 4f
        const val DOUBLE_TAP_SCALE = 2.5f
        private const val EPSILON = 0.01f
    }
}
