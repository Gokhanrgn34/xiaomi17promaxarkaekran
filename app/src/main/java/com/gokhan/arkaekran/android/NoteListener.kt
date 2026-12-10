package com.gokhan.arkaekran.android

import android.app.Notification
import android.service.notification.NotificationListenerService
import com.gokhan.arkaekran.core.Note

/** Bildirimler yalnızca bellekten okunur; hiçbir yere kaydedilmez veya gönderilmez. */
class NoteListener : NotificationListenerService() {
    override fun onListenerConnected() {
        instance = this
    }

    override fun onListenerDisconnected() {
        instance = null
    }

    companion object {
        private var instance: NoteListener? = null

        /** Erişim yoksa null. */
        fun notes(): List<Note>? {
            val service = instance ?: return null
            return runCatching {
                service.activeNotifications
                    .filter { !it.isOngoing && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
                    .sortedByDescending { it.postTime }
                    .map { sbn ->
                        val extras = sbn.notification.extras
                        val label = runCatching {
                            val pm = service.packageManager
                            pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
                        }.getOrDefault(sbn.packageName)
                        Note(
                            label,
                            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "",
                            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "",
                            sbn.postTime,
                        )
                    }
            }.getOrNull()
        }
    }
}
