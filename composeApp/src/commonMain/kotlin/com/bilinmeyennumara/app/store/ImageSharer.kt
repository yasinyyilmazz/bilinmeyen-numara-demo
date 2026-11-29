package com.bilinmeyennumara.app.store

/** Telefonun paylaşım menüsü (son kartı, E7). Uygulama platform/ shareImage'ı verir; testler sahtesini. Ana iş parçacığından. */
fun interface ImageSharer {
    fun share(png: ByteArray, fileName: String, text: String)
}
