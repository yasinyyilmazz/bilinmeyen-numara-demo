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
import com.bilinmeyennumara.app.dev.DevLaunch
import com.bilinmeyennumara.app.dev.DevLaunchRequests
import com.bilinmeyennumara.platform.AndroidAds
import com.bilinmeyennumara.platform.CurrentActivity
import com.bilinmeyennumara.platform.LaunchRequests
import com.bilinmeyennumara.platform.NotificationExtras

class MainActivity : ComponentActivity() {
    /** Geliştirme (debuggable) sürümünde geliştirici araçları açık; yayın sürümünde kapalı. */
    private val developerTools by lazy { applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }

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
        // Bildirime dokunularak açıldıysa sohbet isteği (F1), adb ile açıldıysa geliştirici isteği (K4); döndürmede yeniden okunmasın.
        if (savedInstanceState == null) {
            readStoryRequest(intent)
            readDevLaunch(intent)
        }
        setContent { App(platformContext = applicationContext, showDeveloperTools = developerTools) }
    }

    /** Uygulama açıkken bildirime dokunuldu (F1). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readStoryRequest(intent)
        readDevLaunch(intent)
    }

    private fun readStoryRequest(intent: Intent?) {
        intent?.getStringExtra(NotificationExtras.STORY_ID)?.let { LaunchRequests.openStory.value = it }
    }

    /** adb ile hızlı test modu ve bölüme git (K4, `--ez hizli_test true --es bolume_git hikaye:1:3`); yayın sürümünde okunmaz. */
    private fun readDevLaunch(intent: Intent?) {
        if (!developerTools || intent == null) return
        val quick = if (intent.hasExtra(DevLaunch.EXTRA_QUICK)) intent.getBooleanExtra(DevLaunch.EXTRA_QUICK, false) else null
        val launch = DevLaunch.fromExtras(developerTools, quick, intent.getStringExtra(DevLaunch.EXTRA_JUMP)) ?: return
        DevLaunchRequests.pending.value = launch
    }
}
