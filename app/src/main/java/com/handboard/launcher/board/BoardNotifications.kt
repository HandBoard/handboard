package com.handboard.launcher.board

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Shared notification state: which packages currently have an active notification (for badges). */
object BoardNotifications {
    val pkgs = HashSet<String>()
    var onChange: () -> Unit = {}
    fun has(pkg: String) = pkgs.contains(pkg)
}

/**
 * Notification listener feeding Board's badges. Requires the user to grant notification access
 * (Settings -> Notification access). Without it, no badges show (handover: never fake counts).
 */
class BoardNotificationService : NotificationListenerService() {
    private fun refresh() {
        BoardNotifications.pkgs.clear()
        runCatching { activeNotifications }.getOrNull()?.forEach { sbn: StatusBarNotification ->
            if (sbn.isClearable) BoardNotifications.pkgs.add(sbn.packageName)
        }
        BoardNotifications.onChange()
    }
    override fun onListenerConnected() { refresh() }
    override fun onNotificationPosted(sbn: StatusBarNotification?) { refresh() }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { refresh() }
}
