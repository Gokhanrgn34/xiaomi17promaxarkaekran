package com.gokhan.arkaekran.android

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Arka ekranı Shizuku üzerinden (ADB yetkisiyle) yönetir. HyperOS üçüncü taraf uygulamaların
 * arka ekrana kendiliğinden geçmesine izin vermediği için bu gerekli.
 */
object Rear {
    private const val XIAOMI = "com.xiaomi.subscreencenter"
    private val shell = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun ready(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun displayId(context: Context): Int {
        val others = context.getSystemService(DisplayManager::class.java).displays
            .filter { it.displayId != Display.DEFAULT_DISPLAY }
        val panel = others.firstOrNull {
            val m = it.mode
            maxOf(m.physicalWidth, m.physicalHeight) == 976 && minOf(m.physicalWidth, m.physicalHeight) == 596
        }
        return panel?.displayId ?: 1
    }

    fun isLit(context: Context): Boolean =
        context.getSystemService(DisplayManager::class.java).getDisplay(displayId(context))?.state == Display.STATE_ON

    /** Komut kabuktan geçmez, argümanlar doğrudan sürece verilir. Çıktıyı veya hatada null döner. */
    private fun exec(vararg command: String): String? {
        if (!ready()) return null
        return runCatching {
            // Shizuku 13'te newProcess gizli; yansıma ile çağrılır.
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf(*command), null, null) as Process
            val killer = Executors.newSingleThreadScheduledExecutor()
            killer.schedule({ runCatching { process.destroy() } }, 5, TimeUnit.SECONDS)
            try {
                val out = process.inputStream.bufferedReader().readText()
                val err = process.errorStream.bufferedReader().readText()
                val code = process.waitFor()
                val failed = code != 0 || (out + "\n" + err).lineSequence().any { it.startsWith("Error") }
                if (failed) null else out
            } finally {
                killer.shutdownNow()
            }
        }.getOrNull()
    }

    private fun toast(context: Context, text: String) =
        main.post { Toast.makeText(context.applicationContext, text, Toast.LENGTH_LONG).show() }

    /** Pencereyi arka ekrana açar. [quiet] ise hata mesajı göstermez (otomatik geri getirme). */
    fun show(context: Context, quiet: Boolean = false) {
        val app = context.applicationContext
        val id = displayId(app)
        val component = "${app.packageName}/${RearActivity::class.java.name}"
        shell.execute {
            if (!ready()) {
                if (!quiet) toast(app, "Shizuku çalışmıyor veya izin verilmemiş")
                return@execute
            }
            var ok = exec("am", "start", "--display", id.toString(), "-n", component) != null
            if (!ok) ok = startAndMove(component, id)
            if (ok) {
                // Xiaomi'nin arka ekran uygulaması bir kez yeniden başlatılır; böylece başlatıcısı
                // ekran karardığında penceremizin üstüne geri gelmez.
                exec("am", "force-stop", XIAOMI)
                exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP")
            } else if (!quiet) {
                toast(app, "Arka ekrana açılamadı. Telefonun kilidini açıp tekrar dene.")
            }
        }
    }

    /** Doğrudan açılamazsa: ön ekranda açıp görevi arkaya taşır. */
    private fun startAndMove(component: String, id: Int): Boolean {
        exec("am", "start", "-n", component) ?: return false
        Thread.sleep(500)
        val list = exec("am", "stack", "list") ?: return false
        val name = component.substringAfterLast('.')
        val line = list.lineSequence().firstOrNull { it.contains("taskId=") && it.contains(name) } ?: return false
        val task = Regex("taskId=(\\d+)").find(line)?.groupValues?.get(1) ?: return false
        return exec("am", "display", "move-stack", task, id.toString()) != null
    }

    fun wake(context: Context) {
        val id = displayId(context)
        shell.execute { exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP") }
    }

    /** Penceremizi kapatır ve Xiaomi'nin arka ekranını geri getirir. */
    fun hide(context: Context) {
        val id = displayId(context)
        RearActivity.current?.get()?.finishAndRemoveTask()
        shell.execute {
            listOf("$XIAOMI/.SubScreenLauncher", "$XIAOMI/.subscreenlauncher.SubScreenLauncherActivity")
                .firstOrNull { exec("am", "start", "--display", id.toString(), "-n", it) != null }
        }
    }

    fun openCamera(context: Context) {
        val app = context.applicationContext
        val id = displayId(app)
        RearActivity.cameraOpen = true
        shell.execute {
            val ok = exec(
                "am", "start", "--display", id.toString(),
                "-a", "android.media.action.STILL_IMAGE_CAMERA", "-p", "com.android.camera",
            ) != null
            if (!ok) {
                RearActivity.cameraOpen = false
                toast(app, "Kamera açılamadı (Shizuku gerekli)")
            }
        }
    }
}
