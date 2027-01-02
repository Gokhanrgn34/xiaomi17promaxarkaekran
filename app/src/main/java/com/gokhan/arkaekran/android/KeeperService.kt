package com.gokhan.arkaekran.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.gokhan.arkaekran.R
import com.gokhan.arkaekran.core.PLAN_SCREEN
import com.gokhan.arkaekran.core.TimePlan
import com.gokhan.arkaekran.core.getInt
import com.gokhan.arkaekran.core.putInt
import java.util.Calendar
import kotlin.math.abs

/**
 * Arka ekran açıkken uygulamayı canlı tutar: pencere kapanırsa geri getirir, zamanlama
 * ayarlarını uygular, masaya konunca kapatır ve kullanım süresini sayar.
 */
class KeeperService : Service(), SensorEventListener {
    private val handler = Handler(Looper.getMainLooper())
    private val env get() = (application as App).env
    private var misses = 0
    private var flatSince = 0L
    private var sleptByFlat = false
    private var lastPlan = ""
    private var planActive: Boolean? = null
    private var watchingFlat = false
    private var watchingLight = false
    private var lightValue = -1f

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Ön ekran açılıp kapanınca sistem arka ekrandaki uygulamayı arkaya atabilir; geri getir.
            if (Rear.lentTask != null) {
                handler.removeCallbacks(recover)
                handler.postDelayed(recover, 900)
                if (intent.action != Intent.ACTION_SCREEN_OFF) return
            }
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                when (env.getInt("kapali.mod", 0)) {
                    1 -> {
                        Rear.wakeUp(context)
                        val seconds = env.getInt("kapali.sure", 0)
                        if (seconds > 0) handler.postDelayed(offTimer, seconds * 1000L)
                    }
                    2 -> Rear.sleep()
                }
            } else {
                handler.removeCallbacks(offTimer)
                if (env.getInt("kapali.mod", 0) != 0) Rear.wakeUp(context)
                Rear.wokeAt = SystemClock.elapsedRealtime()
            }
        }
    }

    private val offTimer = Runnable { Rear.sleep() }
    private val recover = Runnable { Rear.recover(this) }

    private val beat = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, BEAT * 1000L)
        }
    }

    private fun tick() {
        val window = RearActivity.current?.get()
        if (Rear.lentTask == null && SystemClock.elapsedRealtime() > Rear.openingUntil) {
            val covered = window != null && !window.showing && !RearActivity.cameraOpen && !Rear.sleeping && Rear.isLit(this)
            if (window == null || !window.onRear || covered) {
                // Art arda başarısız olursa seyrekleşir.
                misses++
                if (misses == 2 || misses % 15 == 0) Rear.show(this, quiet = true)
            } else {
                misses = 0
            }
        }
        // Boşta kalma süresi dolunca kapat.
        val limit = env.getInt("ekran.sure", 0)
        val deck = (application as App).deck
        val before = deck.page.id
        runCatching { deck.poll(env) }
        if (before != deck.page.id && deck.page.id == "ekolayzer" && Rear.sleeping) Rear.wakeUp(this)
        val idle = SystemClock.elapsedRealtime() - maxOf(deck.lastTouch, Rear.wokeAt)
        if (limit > 0 && idle > limit * 1000L && !Rear.sleeping && Rear.lentTask == null && env.call() == null) Rear.sleep()
        if (env.get("acik", "0") == "1" && !Rear.sleeping) Rear.wake(this)
        if (!Rear.sleeping && Rear.isLit(this)) Stats.tick(env, BEAT)
        schedule()
        watchFlat(env.getInt("duz.kapat", 0) == 1)
        watchLight(env.get("parlaklik.oto", "0") == "1")
        if (Rear.lentTask != null) RearControls.dim(this)
    }

    /** "SS:DD" biçimindeki açma/kapatma saatleri. */
    private fun schedule() {
        val c = Calendar.getInstance()
        val now = "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
        if (now == lastPlan) return
        lastPlan = now
        if (env.get("plan.kapa", "") == now) Rear.sleep()
        if (env.get("plan.ac", "") == now) Rear.wakeUp(this)
        // Çalışma saatleri: aralığa girince aç, çıkınca kapat (ilk bakışta dışarıdaysa kapat).
        if (TimePlan.load(env, PLAN_SCREEN).isNotEmpty()) {
            val active = TimePlan.active(env, PLAN_SCREEN)
            val before = planActive
            planActive = active
            if (before == null) { if (!active) Rear.sleep() }
            else if (before != active) { if (active) Rear.wakeUp(this) else Rear.sleep() }
        } else planActive = null
    }

    private fun watchFlat(on: Boolean) {
        if (on == watchingFlat) return
        watchingFlat = on
        val sensors = getSystemService(SensorManager::class.java)
        if (on) {
            sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        } else {
            sensors.unregisterListener(this, sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER))
            Rear.facingTable = false
        }
    }

    private fun watchLight(on: Boolean) {
        if (on == watchingLight) return
        watchingLight = on
        val sensors = getSystemService(SensorManager::class.java)
        if (on) {
            sensors.getDefaultSensor(Sensor.TYPE_LIGHT)?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        } else {
            sensors.unregisterListener(this, sensors.getDefaultSensor(Sensor.TYPE_LIGHT))
        }
    }

    /** Ön yüz yukarıdayken düz duruyorsa arka ekran masaya bakıyor demektir. */
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_LIGHT) {
            // Ortam ışığına göre %12–100; ani sıçramalar yumuşatılır.
            val target = (12 + 88 * Math.log(1.0 + event.values[0]) / Math.log(2500.0)).toFloat().coerceIn(12f, 100f)
            lightValue = if (lightValue < 0) target else lightValue * 0.85f + target * 0.15f
            val stored = env.getInt("parlaklik.oto.deger", 70)
            if (Math.abs(lightValue - stored) >= 4) {
                env.putInt("parlaklik.oto.deger", lightValue.toInt())
                RearActivity.current?.get()?.refresh()
                RearControls.dim(this)
            }
            return
        }
        val (x, y, z) = event.values
        val flat = z > 9.3f && abs(x) < 1.2f && abs(y) < 1.2f
        val now = SystemClock.elapsedRealtime()
        if (flat) {
            if (flatSince == 0L) flatSince = now
            if (now - flatSince > 2500) {
                Rear.facingTable = true
                if (!Rear.sleeping) {
                    sleptByFlat = true
                    Rear.sleep()
                }
            }
        } else if (z < 8.5f || abs(x) > 2.5f || abs(y) > 2.5f) {
            flatSince = 0
            Rear.facingTable = false
            if (sleptByFlat) {
                sleptByFlat = false
                Rear.wakeUp(this)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screen, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Arka ekran", NotificationManager.IMPORTANCE_LOW))
        fun action(code: Int, label: String, command: String) = Notification.Action.Builder(
            null, label,
            PendingIntent.getActivity(this, code, Intent(this, ActionActivity::class.java).setAction(command), PendingIntent.FLAG_IMMUTABLE),
        ).build()
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_app)
            .setContentTitle("Arka ekran açık")
            .setContentIntent(open)
            .addAction(action(1, "Kapat", "ac-kapat"))
            .addAction(action(2, "Yansıt", "ayna"))
            .addAction(action(3, "Karart", "karart"))
            .setOngoing(true)
            .build()
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
        handler.removeCallbacks(beat)
        if (intent?.action == STOP) {
            running = false
            Rear.hide(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            running = true
            Stats.session(env)
        }
        misses = 0
        Rear.wokeAt = SystemClock.elapsedRealtime()
        val delay = env.getInt("ekran.gecikme", 0)
        handler.postDelayed({
            if (running) {
                Rear.show(this)
                handler.removeCallbacks(beat)
                handler.postDelayed(beat, BEAT * 1000L)
            }
        }, delay * 1000L)
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        watchFlat(false)
        unregisterReceiver(screen)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "arka"
        private const val STOP = "durdur"
        private const val BEAT = 4
        var running = false
            private set

        fun start(context: Context) {
            context.startForegroundService(Intent(context, KeeperService::class.java))
        }

        fun stop(context: Context) {
            context.startForegroundService(Intent(context, KeeperService::class.java).setAction(STOP))
        }
    }
}
