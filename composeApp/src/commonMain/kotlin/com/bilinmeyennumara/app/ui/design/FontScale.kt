package com.bilinmeyennumara.app.ui.design

/**
 * Yazı ölçeği (E9 §4): sistemin yazı boyutu × uygulamanın yazı boyutu ayarı, en fazla [MAX_FONT_SCALE]. Android'in en
 * büyük sistem boyutu 2,0'dır; 2,0 × 1,3 = 2,6 düzeni bozar, okumayı kolaylaştırmaz.
 */
fun effectiveFontScale(system: Float, app: Float): Float = (system * app).coerceAtMost(MAX_FONT_SCALE)

const val MAX_FONT_SCALE = 2f
