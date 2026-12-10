package com.gokhan.arkaekran.android

import android.Manifest
import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent
import com.gokhan.arkaekran.core.Battery
import com.gokhan.arkaekran.core.Col
import com.gokhan.arkaekran.core.Env
import com.gokhan.arkaekran.core.Media
import com.gokhan.arkaekran.core.Need
import com.gokhan.arkaekran.core.Note
import com.gokhan.arkaekran.core.SystemStats
import kotlin.math.atan2
import kotlin.math.sqrt

class AndroidEnv(private val context: Context) : Env, SensorEventListener, LocationListener {
    private val prefs = context.getSharedPreferences("ayar", Context.MODE_PRIVATE)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private var watching: Set<Need> = emptySet()
    private var tiltValue: Pair<Float, Float>? = null
    private var headingValue: Float? = null
    private var stepsValue: Int? = null
    private var speedValue: Float? = null
    private var luxValue: Float? = null

    private var batteryCache = Battery(0, false, 0f, 0f)
    private var batteryAt = -10_000L

    override fun now() = System.currentTimeMillis()
    override fun uptime() = SystemClock.elapsedRealtime()
    override val accent get() = Col.ACCENTS[(prefs.getString("renk", "0")?.toIntOrNull() ?: 0).mod(Col.ACCENTS.size)]
    override fun get(key: String, def: String) = prefs.getString(key, def) ?: def
    override fun put(key: String, value: String) {
        if (prefs.getString(key, null) != value) prefs.edit().putString(key, value).apply()
    }

    override fun battery(): Battery {
        if (uptime() - batteryAt > 2000) {
            batteryAt = uptime()
            val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (i != null) {
                val scale = maxOf(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100))
                batteryCache = Battery(
                    level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale,
                    charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
                    tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
                    volt = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f,
                )
            }
        }
        return batteryCache
    }

    override fun stats(): SystemStats {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val disk = StatFs(Environment.getDataDirectory().path)
        return SystemStats(
            memory.totalMem - memory.availMem, memory.totalMem,
            disk.totalBytes - disk.availableBytes, disk.totalBytes, uptime(),
        )
    }

    override fun notifications(): List<Note>? {
        val list = NoteListener.notes() ?: return null
        val locked = context.getSystemService(KeyguardManager::class.java).isDeviceLocked
        return if (locked && get("gizle", "1") == "1") list.map { it.copy(title = "Yeni bildirim", text = "İçerik için kilidi aç") }
        else list
    }

    private fun controller(): MediaController? = runCatching {
        val sessions = context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, NoteListener::class.java))
        sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
    }.getOrNull()

    override fun media(): Media? {
        val c = controller() ?: return null
        val meta = c.metadata ?: return null
        return Media(
            meta.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Bilinmeyen parça",
            meta.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            c.playbackState?.state == PlaybackState.STATE_PLAYING,
        )
    }

    override fun mediaCommand(cmd: String) {
        val key = when (cmd) {
            "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }

    override fun volume(delta: Int): Int {
        val audio = context.getSystemService(AudioManager::class.java)
        if (delta != 0) audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC, if (delta > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0,
        )
        val max = maxOf(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
    }

    override fun vibrate(ms: Long) {
        if (get("titresim", "1") != "1") return
        context.getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    override fun torch(on: Boolean) {
        runCatching {
            val manager = context.getSystemService(CameraManager::class.java)
            val id = manager.cameraIdList.first {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            manager.setTorchMode(id, on)
        }
    }

    override fun openCamera() = Rear.openCamera(context)

    override fun tilt() = tiltValue
    override fun heading() = headingValue
    override fun steps() = stepsValue
    override fun speedKmh() = speedValue
    override fun lux() = luxValue

    private fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** Yalnızca açık sayfanın istediği sensörleri dinler. */
    fun watch(needs: Set<Need>) {
        if (needs == watching) return
        sensors.unregisterListener(this)
        val locations = context.getSystemService(LocationManager::class.java)
        locations.removeUpdates(this)
        speedValue = null
        watching = needs
        fun listen(type: Int) {
            sensors.getDefaultSensor(type)?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        }
        if (Need.TILT in needs) listen(Sensor.TYPE_ACCELEROMETER)
        if (Need.COMPASS in needs) listen(Sensor.TYPE_ROTATION_VECTOR)
        if (Need.STEPS in needs) listen(Sensor.TYPE_STEP_COUNTER)
        if (Need.LIGHT in needs) listen(Sensor.TYPE_LIGHT)
        if (Need.SPEED in needs && granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            runCatching { locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, this) }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                // Telefon yüzü aşağı (arka ekran yukarı) dururken de 0° olsun diye |z| kullanılır.
                val flatZ = kotlin.math.abs(v[2])
                val roll = Math.toDegrees(atan2(v[0], sqrt(v[1] * v[1] + flatZ * flatZ)).toDouble()).toFloat()
                val pitch = Math.toDegrees(atan2(v[1], sqrt(v[0] * v[0] + flatZ * flatZ)).toDouble()).toFloat()
                // Arka ekrana bakarken ekranın sağı cihazın −x, altı cihazın −y yönüdür.
                tiltValue = -roll to -pitch
            }
            Sensor.TYPE_ROTATION_VECTOR -> {
                val matrix = FloatArray(9)
                val angles = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(matrix, v)
                SensorManager.getOrientation(matrix, angles)
                headingValue = ((Math.toDegrees(angles[0].toDouble()) + 360) % 360).toFloat()
            }
            Sensor.TYPE_STEP_COUNTER -> stepsValue = v[0].toInt()
            Sensor.TYPE_LIGHT -> luxValue = v[0]
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onLocationChanged(location: Location) {
        speedValue = if (location.hasSpeed()) location.speed * 3.6f else 0f
    }
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
}
