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
import android.media.ToneGenerator
import android.media.audiofx.Visualizer
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.KeyEvent
import com.gokhan.arkaekran.core.AppInfo
import com.gokhan.arkaekran.core.Battery
import com.gokhan.arkaekran.core.Call
import com.gokhan.arkaekran.core.CallAudio
import com.gokhan.arkaekran.core.Col
import com.gokhan.arkaekran.core.Env
import com.gokhan.arkaekran.core.Loc
import com.gokhan.arkaekran.core.Media
import com.gokhan.arkaekran.core.Need
import com.gokhan.arkaekran.core.Note
import com.gokhan.arkaekran.core.SystemStats
import com.gokhan.arkaekran.core.Usage
import com.gokhan.arkaekran.core.Weather
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlin.math.atan2
import kotlin.math.ln
import kotlin.math.sqrt

class AndroidEnv(private val context: Context) : Env, SensorEventListener, LocationListener {
    private val prefs = context.getSharedPreferences("ayar", Context.MODE_PRIVATE)
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val forecast = Forecast(this)
    private var watching: Set<Need> = emptySet()
    private var tiltValue: Pair<Float, Float>? = null
    private var headingValue: Float? = null
    private var stepsValue: Int? = null
    private var speedValue: Float? = null
    private var luxValue: Float? = null
    private var visualizer: Visualizer? = null
    private var batteryCache = Battery(0, false, 0f, 0f)
    private var batteryAt = -10_000L
    private var appCache: List<AppInfo>? = null
    private val pixelCache = HashMap<String, IntArray>()
    private var torchOn = false

    init {
        runCatching {
            context.getSystemService(CameraManager::class.java).registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torchOn = enabled }
            }, Handler(Looper.getMainLooper()))
        }
    }

    override fun now() = System.currentTimeMillis()
    override fun uptime() = SystemClock.elapsedRealtime()
    override val accent get() = Col.ACCENTS[(prefs.getString("renk", "0")?.toIntOrNull() ?: 0).mod(Col.ACCENTS.size)]
    override fun get(key: String, def: String) = prefs.getString(key, def) ?: def
    /** Bütün ayarları JSON metni olarak verir (yedek için). */
    fun exportSettings(): String {
        val out = org.json.JSONObject()
        for ((k, v) in prefs.all) if (v != null && !k.startsWith("profil.")) out.put(k, v.toString())
        return org.json.JSONObject().put("uygulama", "ArkaEkran").put("ayarlar", out).toString(2)
    }

    /** Yedekten ayarları geri yükler; kaç ayar yüklendiğini döndürür, geçersizse -1. */
    fun importSettings(text: String): Int {
        val root = runCatching { org.json.JSONObject(text) }.getOrNull() ?: return -1
        if (root.optString("uygulama") != "ArkaEkran") return -1
        val data = root.optJSONObject("ayarlar") ?: return -1
        val edit = prefs.edit()
        var n = 0
        for (k in data.keys()) { if (k.startsWith("profil.")) continue; edit.putString(k, data.optString(k)); n++ }
        edit.apply()
        return n
    }

    fun profiles(): List<String> = prefs.all.keys.filter { it.startsWith("profil.") }.map { it.removePrefix("profil.") }.sorted()
    fun saveProfile(name: String) { prefs.edit().putString("profil.$name", exportSettings()).apply() }
    fun loadProfile(name: String): Int = prefs.getString("profil.$name", null)?.let { importSettings(it) } ?: -1
    fun deleteProfile(name: String) { prefs.edit().remove("profil.$name").apply() }

    fun remove(key: String) { prefs.edit().remove(key).apply() }

    override fun put(key: String, value: String) {
        if (prefs.getString(key, null) != value) prefs.edit().putString(key, value).apply()
    }

    override fun battery(): Battery {
        if (uptime() - batteryAt > 2000) {
            batteryAt = uptime()
            val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (i != null) {
                val scale = maxOf(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100))
                val charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                val volt = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f
                val manager = context.getSystemService(BatteryManager::class.java)
                var current = kotlin.math.abs(manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toDouble())
                // Bazı cihazlar mikroamper yerine miliamper bildirir.
                if (current in 1.0..20_000.0) current *= 1000
                val watts = (current / 1e6 * volt).toFloat().takeIf { charging && it in 0.1f..250f }
                val remaining = if (charging) manager.computeChargeTimeRemaining() else -1L
                batteryCache = Battery(
                    level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale,
                    charging = charging,
                    tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
                    volt = volt,
                    watts = watts,
                    minutesToFull = if (remaining > 0) (remaining / 60_000).toInt() else null,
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

    override fun isLocked() = context.getSystemService(KeyguardManager::class.java).isDeviceLocked
    override fun notifications(): List<Note>? = NoteListener.notes(this)
    override fun reply(key: String, text: String) = NoteListener.reply(context, key, text)
    override fun dismiss(key: String) = NoteListener.dismiss(key)
    override fun call(): Call? = NoteListener.call()
    override fun callAudio() = CallAudio(NoteListener.speakerOn(context), NoteListener.micMuted(context))
    override fun callAction(action: String) = NoteListener.callAction(context, action)
    override fun navigation(): Note? = NoteListener.navigation()

    override fun weather(): Weather? = forecast.current()
    override fun weatherError(): String? = forecast.error
    fun reloadWeather() = forecast.reset()

    private fun controller(): MediaController? = runCatching {
        val list = context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, NoteListener::class.java))
        list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
    }.getOrNull()

    override fun media(): Media? {
        val c = controller()
        val meta = c?.metadata
        if (c == null || meta == null) {
            val on = runCatching { context.getSystemService(AudioManager::class.java).isMusicActive }.getOrDefault(false)
            return if (on) Media("Müzik", "", true) else null
        }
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

    override fun spectrum(): FloatArray? {
        val v = visualizer ?: return null
        return runCatching {
            val fft = ByteArray(v.captureSize)
            if (v.getFft(fft) != Visualizer.SUCCESS) return null
            val bins = fft.size / 2
            // Frekanslar logaritmik 32 gruba toplanır.
            FloatArray(32) { i ->
                val from = Math.pow(bins * 0.6, i / 32.0).toInt().coerceIn(1, bins - 1)
                val to = Math.pow(bins * 0.6, (i + 1) / 32.0).toInt().coerceIn(from, bins - 1)
                var peak = 0f
                for (k in from..to) {
                    val re = fft[2 * k].toFloat()
                    val im = fft[2 * k + 1].toFloat()
                    peak = maxOf(peak, sqrt(re * re + im * im))
                }
                (ln(1f + peak) / ln(128f)).coerceIn(0f, 1f)
            }.takeIf { bars -> bars.any { it > 0.01f } }
        }.getOrNull()
    }

    override fun vibrate(ms: Long) {
        if (get("titresim", "1") != "1") return
        context.getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    override fun beep(kind: Int) {
        runCatching {
            val tones = intArrayOf(
                ToneGenerator.TONE_PROP_BEEP2, ToneGenerator.TONE_CDMA_ABBR_ALERT, ToneGenerator.TONE_PROP_ACK,
                ToneGenerator.TONE_PROP_PROMPT, ToneGenerator.TONE_CDMA_CONFIRM, ToneGenerator.TONE_CDMA_PIP,
            )
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            generator.startTone(tones[kind.mod(tones.size)], 400)
            Handler(Looper.getMainLooper()).postDelayed({ generator.release() }, 700)
        }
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
    override fun userMedia(): List<Boolean> = Library.files(context).map { Library.isVideo(it) }
    override fun galleryCount() = Library.gallery(context).size

    override fun pixels(key: String, cols: Int, rows: Int): IntArray? {
        val id = "${Library.name(context, key)}:$cols:$rows"
        if (pixelCache.size > 40) pixelCache.clear()
        return pixelCache[id] ?: CanvasPainter.pixels(context, key, cols, rows)?.also { pixelCache[id] = it }
    }

    private var qrText = ""
    private var qrMatrix: Array<BooleanArray>? = null
    override fun qr(text: String): Array<BooleanArray>? {
        if (text != qrText) {
            qrText = text
            qrMatrix = runCatching {
                val m = QRCodeWriter().encode(
                    text, BarcodeFormat.QR_CODE, 0, 0,
                    mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 0),
                )
                Array(m.height) { r -> BooleanArray(m.width) { c -> m.get(c, r) } }
            }.getOrNull()
        }
        return qrMatrix
    }

    override fun apps(): List<AppInfo> = appCache ?: run {
        val pm = context.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != context.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
            .also { appCache = it }
    }

    override fun control(name: String): Boolean? = runCatching {
        val resolver = context.contentResolver
        fun global(key: String) = Settings.Global.getInt(resolver, key, 0) != 0
        when (name) {
            "wifi" -> context.getSystemService(WifiManager::class.java).isWifiEnabled
            "bt" -> global("bluetooth_on")
            "veri" -> global("mobile_data")
            "ucak" -> global(Settings.Global.AIRPLANE_MODE_ON)
            "rahatsiz" -> global("zen_mode")
            "sessiz" -> context.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL
            "konum" -> context.getSystemService(LocationManager::class.java).isLocationEnabled
            "karanlik" -> context.resources.configuration.isNightModeActive
            "dondur" -> Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) != 0
            "tasarruf" -> context.getSystemService(PowerManager::class.java).isPowerSaveMode
            "fener" -> torchOn
            else -> null
        }
    }.getOrNull()

    override fun action(command: String) = Actions.run(context, command)

    override fun usage(): Usage = Stats.read(this)

    override fun tilt() = tiltValue
    override fun heading() = headingValue
    override fun steps() = stepsValue
    override fun speedKmh() = speedValue
    override fun location() = locValue
    override fun lux() = luxValue

    private fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @Volatile private var locValue: Loc? = null
    private val requests = HashMap<Any, Set<Need>>()

    /** Yalnızca ekrandaki sayfaların istediği sensörleri dinler. [owner] çizen görünümdür. */
    fun watch(owner: Any, wanted: Set<Need>) {
        if (wanted.isEmpty()) requests.remove(owner) else requests[owner] = wanted
        val needs = requests.values.flatten().toSet()
        if (needs == watching) return
        sensors.unregisterListener(this)
        val locations = context.getSystemService(LocationManager::class.java)
        locations.removeUpdates(this)
        runCatching { visualizer?.release() }
        visualizer = null
        speedValue = null
        watching = needs
        fun listen(type: Int): Boolean {
            val sensor = sensors.getDefaultSensor(type) ?: return false
            return sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
        // Yerçekimi sensörü jiroskopla birleştirilmiştir; yoksa ivmeölçer kullanılır.
        if (Need.TILT in needs && !listen(Sensor.TYPE_GRAVITY)) listen(Sensor.TYPE_ACCELEROMETER)
        if (Need.COMPASS in needs) listen(Sensor.TYPE_ROTATION_VECTOR)
        if (Need.STEPS in needs) listen(Sensor.TYPE_STEP_COUNTER)
        if (Need.LIGHT in needs) listen(Sensor.TYPE_LIGHT)
        if ((Need.SPEED in needs || Need.LOCATION in needs) && granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            runCatching { locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this) }
        }
        if (Need.LOCATION in needs && granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            runCatching { locations.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 0f, this) }
            runCatching { locations.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: locations.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }
                .getOrNull()?.let { if (locValue == null) locValue = Loc(it.latitude, it.longitude, it.accuracy) }
        }
        if (Need.AUDIO in needs && granted(Manifest.permission.RECORD_AUDIO)) {
            visualizer = runCatching {
                Visualizer(0).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                    enabled = true
                }
            }.getOrNull()
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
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
        locValue = Loc(location.latitude, location.longitude, location.accuracy)
        if (location.provider == LocationManager.GPS_PROVIDER) speedValue = if (location.hasSpeed()) location.speed * 3.6f else 0f
    }
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
}
