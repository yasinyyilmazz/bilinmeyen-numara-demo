package com.bilinmeyennumara.engine.model

import kotlinx.serialization.Serializable

/**
 * Fotoğraftaki bir alan (delil bölgesi), fotoğrafın oranı olarak: sol üst köşe ([x], [y]) ve boyut. Değerler 0..1.
 * docs/varliklar.md'de `bolge` satırının not sütununda `alan=x,y,genişlik,yükseklik` olarak yazılır.
 */
@Serializable
data class Region(val x: Float, val y: Float, val width: Float, val height: Float) {
    /** ([px], [py]) noktası alanın içinde mi; [tolerance] alanı her yönde büyütür (parmak payı). */
    fun contains(px: Float, py: Float, tolerance: Float = 0f): Boolean =
        px >= x - tolerance && px <= x + width + tolerance && py >= y - tolerance && py <= y + height + tolerance
}
