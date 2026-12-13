package com.example.dnawallpaper

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class IslandNotificationListener : NotificationListenerService() {

    companion object {
        var lastPendingIntent: PendingIntent? = null
        var lastPackageName: String? = null
        private var lastSignature: String = ""
        private var lastTime: Long = 0L
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        android.util.Log.d("IslandDebug", "Поймали уведомление от: ${sbn.packageName}, category: ${sbn.notification.category}")

        if (!IslandOverlayService.isRunning || !IslandPrefs.isNotifEnabled(this)) return
        if (sbn.packageName == packageName || sbn.isOngoing) return
        if (sbn.notification.category == Notification.CATEGORY_TRANSPORT) return

        // --- НОВЫЙ БЛОК: Обработка входящего звонка ---
        if (sbn.notification.category == Notification.CATEGORY_CALL) {
            val extras = sbn.notification.extras
            val callerName = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "Входящий звонок"
            val pendingIntent = sbn.notification.contentIntent // Интент на открытие экрана звонка

            // Отправляем команду в островок
            IslandOverlayService.dispatchCall(callerName, pendingIntent)

            // Уведомление не отменяем (cancelNotification), чтобы система показала его в шторке
            return
        }

        // Если островок выключен или тумблер уведомлений отключён — не трогаем системные пуши
        if (!IslandOverlayService.isRunning || !IslandPrefs.isNotifEnabled(this)) return

        if (sbn.packageName == packageName || sbn.isOngoing) return
        if (sbn.notification.category == Notification.CATEGORY_TRANSPORT) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""

        if (title.isEmpty() && text.isEmpty()) return

        try {
            cancelNotification(sbn.key)
        } catch (_: Exception) {}

        val sig = "${sbn.packageName}|$title|$text"
        val now = System.currentTimeMillis()
        if (sig == lastSignature && now - lastTime < 1500L) return
        lastSignature = sig
        lastTime = now

        lastPackageName = sbn.packageName
        lastPendingIntent = sbn.notification.contentIntent
            ?: sbn.notification.actions?.firstOrNull()?.actionIntent

        IslandOverlayService.dispatchNotification(sbn.packageName, title, text)
    }
}
