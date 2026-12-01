package com.bilinmeyennumara.app.dev

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Bekleyen geliştirici isteklerini (K4, adb) sırayla [apply] ile uygular. Açılışta bekleyen bir istek varsa o uygulanana kadar
 * false döner: gezinme çizilmez, sohbet atlanmış kayıtla açılır. Uygulama sürerken gelen istekler de sırayla uygulanır.
 *
 * İstek alınınca [pending] temizlenir; uygulama (kayda yazmak gibi zaman alan iş) bundan etkilenmez. Akış, isteğin kendisiyle
 * anahtarlanmış bir efektte toplanmaz: anahtar değişince efekt iptal olur ve iş yarıda kalırdı.
 */
@Composable
fun rememberDevLaunchApplied(
    pending: MutableStateFlow<DevLaunch?> = DevLaunchRequests.pending,
    apply: suspend (DevLaunch) -> Unit,
): Boolean {
    var applied by remember { mutableStateOf(false) }
    val currentApply by rememberUpdatedState(apply)
    LaunchedEffect(pending) {
        pending.collect { launch ->
            if (launch != null) {
                // Önce temizlenir: uygulanırken yeni bir istek gelirse kaybolmaz, sırası gelince uygulanır.
                pending.compareAndSet(launch, null)
                currentApply(launch)
            }
            applied = true
        }
    }
    return applied
}
