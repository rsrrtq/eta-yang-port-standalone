package io.github.mangi.eta.agent.voice

import android.app.Notification
import android.app.Service
import android.os.Build

/** Starts a typed foreground service without linking the API 29 overload on API 27/28 paths. */
internal fun Service.startForegroundCompat(
    notificationId: Int,
    notification: Notification,
    foregroundServiceType: Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(notificationId, notification, foregroundServiceType)
    } else {
        startForeground(notificationId, notification)
    }
}
