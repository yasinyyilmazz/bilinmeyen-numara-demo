package com.bilinmeyennumara.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue

/** iOS'ta CoreMotion yerçekimi vektörü zaten "aşağı" yönünü verir: sağ kenar aşağıdayken x artı. */
@OptIn(ExperimentalForeignApi::class)
actual fun PlatformContext.tilt(): Flow<Tilt> = callbackFlow {
    val manager = CMMotionManager()
    if (!manager.deviceMotionAvailable) {
        close()
    } else {
        manager.deviceMotionUpdateInterval = UPDATE_INTERVAL_SECONDS
        manager.startDeviceMotionUpdatesToQueue(NSOperationQueue.mainQueue) { motion, _ ->
            motion?.gravity?.useContents { trySend(Tilt(x = x.toFloat(), y = y.toFloat())) }
        }
        awaitClose { manager.stopDeviceMotionUpdates() }
    }
}

private const val UPDATE_INTERVAL_SECONDS = 0.02
