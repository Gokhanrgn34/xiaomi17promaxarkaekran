package com.gokhan.arkaekran.android

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import com.gokhan.arkaekran.core.Call
import com.gokhan.arkaekran.core.Env
import com.gokhan.arkaekran.core.Note

/** Bildirimler yalnızca bellekten okunur; hiçbir yere kaydedilmez veya gönderilmez. */
class NoteListener : NotificationListenerService() {
    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { instance = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!KeeperService.running) return
        val env = (application as App).env
        val ringing = isCall(sbn) && answerIntent(sbn) != null
        val alert = !sbn.isOngoing && sbn.packageName !in set(env, "bildirim.kapali")
        if (ringing || (alert && env.get("bildirim.uyandir", "1") == "1")) Rear.wakeUp(this)
    }

    companion object {
        private var instance: NoteListener? = null
        private var photo: Pair<Icon, Drawable?>? = null
        private var arrow: Pair<Icon, Drawable?>? = null

        fun set(env: Env, key: String) = env.get(key, "").split(',').filter { it.isNotEmpty() }.toSet()

        private fun active(): List<StatusBarNotification> =
            runCatching { instance?.activeNotifications?.toList() }.getOrNull().orEmpty()

        private fun label(pkg: String): String = runCatching {
            val pm = instance!!.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)

        private fun text(n: Notification, key: String) = n.extras.getCharSequence(key)?.toString() ?: ""

        private fun note(sbn: StatusBarNotification) = Note(
            app = label(sbn.packageName),
            title = text(sbn.notification, Notification.EXTRA_TITLE),
            text = text(sbn.notification, Notification.EXTRA_BIG_TEXT).ifEmpty { text(sbn.notification, Notification.EXTRA_TEXT) },
            time = sbn.postTime,
            key = sbn.key,
            pkg = sbn.packageName,
            canReply = replyAction(sbn) != null,
        )

        /** Erişim yoksa null. Kapatılan uygulamalar listelenmez, gizli olanların içeriği örtülür. */
        fun notes(env: Env): List<Note>? {
            if (instance == null) return null
            val off = set(env, "bildirim.kapali")
            val secret = set(env, "bildirim.gizli")
            val hideAll = env.isLocked() && env.get("gizle", "1") == "1"
            return active()
                .filter { !it.isOngoing && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 && it.packageName !in off }
                .sortedByDescending { it.postTime }
                .map { sbn ->
                    val n = note(sbn)
                    if (hideAll || sbn.packageName in secret) n.copy(title = "Yeni bildirim", text = "İçerik gizli") else n
                }
        }

        private fun replyAction(sbn: StatusBarNotification): Notification.Action? =
            sbn.notification.actions?.firstOrNull { action -> action.remoteInputs?.any { it.allowFreeFormInput } == true }

        fun reply(context: Context, key: String, message: String): Boolean {
            val sbn = active().firstOrNull { it.key == key } ?: return false
            val action = replyAction(sbn) ?: return false
            val inputs = action.remoteInputs ?: return false
            return runCatching {
                val intent = Intent()
                val results = Bundle()
                inputs.forEach { results.putCharSequence(it.resultKey, message) }
                RemoteInput.addResultsToIntent(inputs, intent, results)
                action.actionIntent.send(context, 0, intent)
            }.isSuccess
        }

        fun dismiss(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        private fun isCall(sbn: StatusBarNotification) = sbn.notification.category == Notification.CATEGORY_CALL

        @Suppress("DEPRECATION")
        private fun extra(sbn: StatusBarNotification, name: String): PendingIntent? =
            sbn.notification.extras.getParcelable(name) as? PendingIntent

        private fun titled(sbn: StatusBarNotification, vararg words: String): PendingIntent? =
            sbn.notification.actions?.firstOrNull { a ->
                val title = a.title?.toString()?.lowercase() ?: ""
                words.any { it in title }
            }?.actionIntent

        private fun answerIntent(sbn: StatusBarNotification) =
            extra(sbn, "android.answerIntent") ?: titled(sbn, "yanıtla", "cevapla", "answer", "accept", "kabul")

        private fun callNotification(): StatusBarNotification? =
            active().filter { isCall(it) }.maxByOrNull { (if (answerIntent(it) != null) 1L shl 62 else 0L) + it.postTime }

        fun call(): Call? {
            val sbn = callNotification() ?: return null
            val name = text(sbn.notification, Notification.EXTRA_TITLE).ifEmpty { "Bilinmeyen" }
            return Call(sbn.key, name, label(sbn.packageName), answerIntent(sbn) != null)
        }

        private fun send(context: Context, intent: PendingIntent) = runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
                intent.send(context, 0, null, null, null, null, options)
            } else {
                intent.send()
            }
        }.isSuccess

        @Suppress("DEPRECATION", "MissingPermission")
        fun callAction(context: Context, action: String) {
            val sbn = callNotification() ?: return
            val telecom = context.getSystemService(TelecomManager::class.java)
            when (action) {
                "hoparlor" -> { setSpeaker(context, !speakerOn(context)); return }
                "sessiz" -> {
                    runCatching {
                        val audio = context.getSystemService(AudioManager::class.java)
                        audio.isMicrophoneMute = !audio.isMicrophoneMute
                    }
                    return
                }
                "yanitla" -> {
                    val intent = answerIntent(sbn)
                    if (intent == null || !send(context, intent)) runCatching { telecom.acceptRingingCall() }
                    Handler(Looper.getMainLooper()).postDelayed({ speaker(context) }, 1500)
                }
                else -> {
                    val intent = extra(sbn, "android.declineIntent") ?: extra(sbn, "android.hangUpIntent")
                        ?: titled(sbn, "reddet", "decline", "kapat", "bitir", "hang", "end")
                    if (intent == null || !send(context, intent)) runCatching { telecom.endCall() }
                }
            }
        }

        @Suppress("DEPRECATION")
        fun speakerOn(context: Context): Boolean = runCatching {
            val audio = context.getSystemService(AudioManager::class.java)
            audio.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || audio.isSpeakerphoneOn
        }.getOrDefault(false)

        fun micMuted(context: Context): Boolean = runCatching { context.getSystemService(AudioManager::class.java).isMicrophoneMute }.getOrDefault(false)

        @Suppress("DEPRECATION")
        private fun setSpeaker(context: Context, on: Boolean) {
            runCatching {
                val audio = context.getSystemService(AudioManager::class.java)
                if (on) {
                    audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }?.let { audio.setCommunicationDevice(it) }
                } else audio.clearCommunicationDevice()
                audio.isSpeakerphoneOn = on
            }
        }

        /** Hoparlöre geçmeyi dener; bazı cihazlar buna yalnızca arama uygulamasının karar vermesine izin verir. */
        @Suppress("DEPRECATION")
        private fun speaker(context: Context) {
            runCatching {
                val audio = context.getSystemService(AudioManager::class.java)
                audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    ?.let { audio.setCommunicationDevice(it) }
                audio.isSpeakerphoneOn = true
            }
        }

        fun callPhoto(context: Context): Drawable? {
            val icon = callNotification()?.notification?.getLargeIcon() ?: return null
            if (photo?.first !== icon) photo = icon to runCatching { icon.loadDrawable(context) }.getOrNull()
            return photo?.second
        }

        private fun navigationNotification(): StatusBarNotification? = active().firstOrNull {
            it.notification.category == Notification.CATEGORY_NAVIGATION ||
                (it.packageName == "com.google.android.apps.maps" && it.isOngoing)
        }

        fun navigation(): Note? = navigationNotification()?.let { note(it) }

        fun navIcon(context: Context): Drawable? {
            val icon = navigationNotification()?.notification?.getLargeIcon() ?: return null
            if (arrow?.first !== icon) arrow = icon to runCatching { icon.loadDrawable(context) }.getOrNull()
            return arrow?.second
        }
    }
}
