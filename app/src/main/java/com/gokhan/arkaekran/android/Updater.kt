package com.gokhan.arkaekran.android

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Uygulamanın kendini GitHub'daki son sürümle güncellemesi: indirir, doğrular, sistem yükleyicisine verir ve hatayı açıkça söyler. */
object Updater {
    private const val URL_APK = "https://github.com/Gokhanrgn34/xiaomi17promaxarkaekran/releases/download/son-surum/ArkaEkran.apk"
    private const val ACTION = "com.gokhan.arkaekran.GUNCELLEME_SONUCU"
    private var receiver: BroadcastReceiver? = null

    fun versionName(a: Activity): String = runCatching { a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "?" }.getOrDefault("?")

    fun start(a: Activity, say: (String) -> Unit) {
        if (!a.packageManager.canRequestPackageInstalls()) {
            say("Önce bu uygulamaya “bilinmeyen uygulama yükleme” izni ver, sonra tekrar bas.")
            a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}")))
            return
        }
        say("Güncelleme indiriliyor…")
        Thread {
            try {
                val file = File(a.cacheDir, "guncelleme.apk")
                val c = URL(URL_APK).openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 30000; c.instanceFollowRedirects = true
                if (c.responseCode != 200) throw IllegalStateException("İndirme hatası: HTTP ${c.responseCode}")
                val total = c.contentLengthLong
                c.inputStream.use { i -> file.outputStream().use { o -> i.copyTo(o) } }
                if (file.length() < 1_000_000 || (total > 0 && file.length() != total)) throw IllegalStateException("Dosya eksik indi (${file.length()} bayt). İnterneti kontrol edip tekrar dene.")
                a.runOnUiThread { say("İndirildi, kuruluyor…"); install(a, file, say) }
            } catch (e: Exception) {
                a.runOnUiThread { say("Güncelleme başarısız: ${e.message ?: e.javaClass.simpleName}") }
            }
        }.start()
    }

    private fun install(a: Activity, file: File, say: (String) -> Unit) {
        try {
            val pi = a.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(a.packageName)
            val id = pi.createSession(params)
            pi.openSession(id).use { s ->
                file.inputStream().use { i -> s.openWrite("ArkaEkran.apk", 0, file.length()).use { o -> i.copyTo(o); s.fsync(o) } }
                receiver?.let { runCatching { a.unregisterReceiver(it) } }
                val r = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
                        when (status) {
                            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                                @Suppress("DEPRECATION") val next = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) else intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                                next?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                if (next != null) a.startActivity(next)
                            }
                            PackageInstaller.STATUS_SUCCESS -> say("Güncellendi.")
                            PackageInstaller.STATUS_FAILURE_CONFLICT -> say("Kurulamadı: yüklü sürümle imza uyuşmuyor. Ayarlardan yedek alıp eski uygulamayı silmen gerekir. ($msg)")
                            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> say("Kurulamadı: bu telefonla uyumsuz. ($msg)")
                            PackageInstaller.STATUS_FAILURE_STORAGE -> say("Kurulamadı: depolama alanı yetersiz. ($msg)")
                            PackageInstaller.STATUS_FAILURE_BLOCKED -> say("Kurulum telefon tarafından engellendi (güvenlik/Play Protect). ($msg)")
                            PackageInstaller.STATUS_FAILURE_ABORTED -> say("Kurulum iptal edildi.")
                            else -> say("Kurulamadı (kod $status): $msg")
                        }
                    }
                }
                receiver = r
                val filter = IntentFilter(ACTION)
                if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED) else a.registerReceiver(r, filter)
                val pending = PendingIntent.getBroadcast(a, id, Intent(ACTION).setPackage(a.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                s.commit(pending.intentSender)
            }
        } catch (e: Exception) {
            say("Kurulum başlatılamadı: ${e.message ?: e.javaClass.simpleName}")
        }
    }
}
