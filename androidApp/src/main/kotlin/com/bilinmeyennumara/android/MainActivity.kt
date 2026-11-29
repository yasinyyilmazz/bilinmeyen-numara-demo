package com.bilinmeyennumara.android

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bilinmeyennumara.app.App
import com.bilinmeyennumara.platform.AndroidAds
import com.bilinmeyennumara.platform.CurrentActivity
import com.bilinmeyennumara.platform.LaunchRequests
import com.bilinmeyennumara.platform.NotificationExtras

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Uygulama her zaman karanlık: durum ve gezinme çubuğu simgeleri açık renkli olmalı.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Reklam, satın alma ve değerlendirme penceresi ön plandaki etkinliği ister (F4, F5, F7).
        CurrentActivity.attach(this)
        // Onay penceresi (UMP) ve ödüllü reklam: onay reklama izin verirse reklam yüklenir (F4).
        AndroidAds.start(this)
        // Bildirime dokunularak açıldıysa sohbet isteği (F1); döndürmede yeniden okunmasın.
        if (savedInstanceState == null) readStoryRequest(intent)
        // Geliştirme (debuggable) sürümünde geliştirici araçları açık; yayın sürümünde kapalı.
        val developerTools = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        setContent { App(platformContext = applicationContext, showDeveloperTools = developerTools) }
    }

    /** Uygulama açıkken bildirime dokunuldu (F1). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readStoryRequest(intent)
    }

    private fun readStoryRequest(intent: Intent?) {
        intent?.getStringExtra(NotificationExtras.STORY_ID)?.let { LaunchRequests.openStory.value = it }
    }
}
