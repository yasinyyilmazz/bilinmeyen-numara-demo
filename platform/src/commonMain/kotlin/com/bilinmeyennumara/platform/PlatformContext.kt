package com.bilinmeyennumara.platform

/**
 * Platformun uygulama bağlamı: Android'de `Context`, iOS'ta [PlatformContext]'in tek örneği (iosMain: IosPlatformContext).
 * Uygulama kabuğu (androidApp, iosApp) verir; ortak kod platform API'sine buradan ulaşır.
 * Android'deki `Context` soyut olduğu için burada da soyuttur.
 */
expect abstract class PlatformContext

/**
 * Uygulamanın kalıcı dosyalarının klasörü (oyuncu kaydı burada). Önbellek gibi sistemce silinmez;
 * Android'de otomatik yedeklemeye de girmez (manifest: allowBackup=false). Bulut yedeği G4'te.
 */
expect fun PlatformContext.filesDirectory(): String
