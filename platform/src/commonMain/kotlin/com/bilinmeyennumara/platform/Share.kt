package com.bilinmeyennumara.platform

import androidx.compose.ui.graphics.ImageBitmap

/** Görseli PNG olarak kodlar (son kartı, E7). Yavaş olabilir: ana iş parçacığında çağrılmamalı. */
expect fun ImageBitmap.encodePng(): ByteArray

/**
 * Telefonun paylaşım menüsünü açar: PNG görsel ve yanında [text]. Ana iş parçacığından çağrılır.
 * Android: paylaşım seçici; görsel uygulamanın önbelleğinden FileProvider ile verilir. iOS: UIActivityViewController.
 *
 * @param fileName görselin adı, ör. `son-karti.png` (alan uygulamada bu adla görünür)
 */
expect fun PlatformContext.shareImage(png: ByteArray, fileName: String, text: String)
