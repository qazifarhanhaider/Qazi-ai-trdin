package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.core.PrivacyRedactor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotification(
    val id: String,
    val appPackage: String,
    val appLabel: String,
    val senderOrTitle: String,
    val messageBody: String,
    val timestamp: Long
)

object NotificationBridge {
    private val _recentNotifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
    val recentNotifications: StateFlow<List<CapturedNotification>> = _recentNotifications.asStateFlow()

    internal fun addNotification(item: CapturedNotification) {
        val current = _recentNotifications.value.filterNot { it.id == item.id }
        _recentNotifications.value = (listOf(item) + current).take(30)
    }

    internal fun removeByKey(key: String) {
        _recentNotifications.value = _recentNotifications.value.filterNot { it.id == key }
    }
}

class KaziNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        val pkg = item.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return

        val extras = item.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && body.isBlank()) return

        val appName = when {
            pkg.contains("whatsapp") -> "WhatsApp"
            pkg.contains("telegram") -> "Telegram"
            pkg.contains("messaging") || pkg.contains("mms") -> "Messages"
            pkg.contains("youtube") -> "YouTube"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }

        val redactedBody = PrivacyRedactor.redactSensitiveText(body, enabled = true)
        NotificationBridge.addNotification(
            CapturedNotification(
                id = item.key,
                appPackage = pkg,
                appLabel = appName,
                senderOrTitle = title.ifBlank { appName },
                messageBody = redactedBody,
                timestamp = item.postTime
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { NotificationBridge.removeByKey(it) }
    }
}
