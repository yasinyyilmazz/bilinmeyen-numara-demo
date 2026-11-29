package com.bilinmeyennumara.platform

import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType

/** iOS dokunsal geri bildirimi (F3). N1'de Mac'te derlenip doğrulanacak. */
actual fun PlatformContext.haptics(): Haptics = Haptics { pattern ->
    when (pattern) {
        HapticPattern.MESSAGE -> UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()

        HapticPattern.EFFECT -> UINotificationFeedbackGenerator().notificationOccurred(
            UINotificationFeedbackType.UINotificationFeedbackTypeWarning,
        )
    }
}
