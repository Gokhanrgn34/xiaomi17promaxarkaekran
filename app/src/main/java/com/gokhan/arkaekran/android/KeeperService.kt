package com.gokhan.arkaekran.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.gokhan.arkaekran.R

/** Arka ekran açıkken uygulamayı canlı tutar; pencere kapatılırsa geri getirir. */
class KeeperService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var misses = 0
    private var beats = 0

    private val beat = object : Runnable {
        override fun run() {
            val env = (application as App).env
            beats++
            val window = RearActivity.current?.get()
            val covered = window != null && !window.showing && !RearActivity.cameraOpen && Rear.isLit(this@KeeperService)
            if (window == null || !window.onRear || covered) {
                // Art arda başarısız olursa seyrekleşir.
                misses++
                if (misses == 2 || misses % 15 == 0) Rear.show(this@KeeperService, quiet = true)
            } else {
                misses = 0
                if (env.get("acik", "0") == "1" && beats % 2 == 0) Rear.wake(this@KeeperService)
            }
            handler.postDelayed(this, 4000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Arka ekran", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, KeeperService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_app)
            .setContentTitle("Arka ekran açık")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Durdur", stop).build())
            .setOngoing(true)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
        handler.removeCallbacks(beat)
        if (intent?.action == STOP) {
            Rear.hide(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        misses = 0
        handler.postDelayed(beat, 4000)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(beat)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "arka"
        private const val STOP = "durdur"
        fun start(context: Context) {
            context.startForegroundService(Intent(context, KeeperService::class.java))
        }
        fun stop(context: Context) {
            context.startForegroundService(Intent(context, KeeperService::class.java).setAction(STOP))
        }
    }
}
