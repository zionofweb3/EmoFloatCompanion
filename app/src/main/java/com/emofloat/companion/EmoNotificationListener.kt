package com.emofloat.companion

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class EmoNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val notification = sbn ?: return
        if (notification.packageName == packageName) return
        if (notification.isOngoing) return

        val extras = notification.notification.extras
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString()?.trim().orEmpty()

        if (title.isEmpty() && text.isEmpty()) return

        val sender = if (title.isNotEmpty()) title else notification.packageName.substringAfterLast(".")
        val preview = if (text.isNotEmpty()) text else "New notification"

        EmoStateBus.postBubble(
            EmoBubbleEvent(
                sender = sender.take(28),
                preview = preview.take(72),
                appPackage = notification.packageName
            )
        )
    }
}
