package com.gokhan.arkaekran.android

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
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

    /** Arka ekran "kapalı": siyah çizilir, ekranın sönmesine izin verilir. Dokununca açılır. */
    @Volatile var sleeping = false
    /** Arka ekranda birkaç saniye görünen kısa mesaj (hata veya ilerleme); toast ön ekranda kaldığı için. */
    @Volatile var notice = ""
    @Volatile var noticeUntil = 0L
    @Volatile var lastError = ""

    fun say(text: String, ms: Long = 4000) {
        notice = text
        noticeUntil = SystemClock.elapsedRealtime() + ms
        RearActivity.current?.get()?.refresh()
    }

    /** Etkin parlaklık (%10–100): otomatikse ışık sensöründen, değilse ayardan. */
    fun brightness(env: com.gokhan.arkaekran.core.Env): Int =
        if (env.get("parlaklik.oto", "0") == "1") env.get("parlaklik.oto.deger", "70").toIntOrNull()?.coerceIn(10, 100) ?: 70
        else env.get("parlaklik", "100").toIntOrNull()?.coerceIn(10, 100) ?: 100

    /** En son uyandırılma anı; boşta kalma süresi buradan da sayılır. */
    @Volatile var wokeAt = 0L
    /** Arka ekrana taşınan başka uygulamanın paketi (görev numarası bulunamadıysa da bilinir). */
    @Volatile var lentPkg: String? = null
    /** Arka ekrana taşınan başka uygulamanın görevi. */
    @Volatile var lentTask: String? = null
    /** Uygulama açılırken panelin üstüne tekrar çıkmaması için. */
    @Volatile var openingUntil = 0L

    fun ready(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun displayId(context: Context): Int {
        // Paneli şu an gerçekten gösteren ekran en güvenilir kaynaktır.
        RearActivity.current?.get()?.let { a ->
            val d = runCatching { a.display?.displayId }.getOrNull()
            if (d != null && d != Display.DEFAULT_DISPLAY) return d
        }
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
                if (failed) {
                    lastError = (err + "\n" + out).lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: "kod $code"
                    null
                } else out
            } finally {
                killer.shutdownNow()
            }
        }.getOrNull()
    }

    fun toast(context: Context, text: String) {
        main.post { Toast.makeText(context.applicationContext, text, Toast.LENGTH_LONG).show() }
    }

    /** Shizuku komutunu arka planda çalıştırır; başarısızsa kullanıcıya söyler. */
    fun command(context: Context, vararg command: String) {
        val app = context.applicationContext
        shell.execute {
            if (!ready()) toast(app, "Bunun için Shizuku gerekli")
            else if (exec(*command) == null) toast(app, "Telefon bu komuta izin vermedi")
        }
    }

    /** Pencereyi arka ekrana açar. [quiet] ise hata mesajı göstermez (otomatik geri getirme). */
    fun show(context: Context, quiet: Boolean = false) {
        if (quiet && SystemClock.elapsedRealtime() < openingUntil) return
        val app = context.applicationContext
        val id = displayId(app)
        val component = "${app.packageName}/${RearActivity::class.java.name}"
        // Otomatik geri getirme, kapatılmış ekranı uyandırmaz.
        if (!quiet) {
            sleeping = false
            wokeAt = SystemClock.elapsedRealtime()
        }
        shell.execute {
            if (!ready()) {
                if (!quiet) toast(app, "Shizuku çalışmıyor veya izin verilmemiş")
                return@execute
            }
            // Ön ekranda kamera açıkken Xiaomi'nin "arka ekrana kaydır" özelliğine karışma.
            if (quiet && cameraActive()) return@execute
            if (!quiet) {
                log = ""
                note("hedef ekran=$id")
                // Arka ekran kapalıysa sistem pencereyi ön ekrana atar; önce uyandır.
                exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP")
                Thread.sleep(400)
            }
            fun placed() = tasks().firstOrNull { it.component.startsWith("${app.packageName}/") && it.display == id }
            var ok = exec("am", "start", "--display", id.toString(), "-n", component) != null
            note("am start: ${if (ok) "tamam" else lastError}")
            if (ok) {
                Thread.sleep(500)
                if (placed() == null) {
                    // Başka ekranda açıldıysa arka ekrana taşı.
                    val t = tasks().firstOrNull { it.component.startsWith("${app.packageName}/") }
                    note("görev: ${t?.let { "${it.id} kök=${it.root} ekran=${it.display}" } ?: "yok"}")
                    if (t != null) { moveTask(t, id); Thread.sleep(400) }
                    ok = placed() != null
                }
            }
            if (!ok) { ok = startAndMove(component, RearActivity::class.java.simpleName, id) != null; note("yedek yol: $ok") }
            if (ok) {
                // Xiaomi'nin arka ekran uygulaması bir kez yeniden başlatılır; böylece başlatıcısı
                // ekran karardığında penceremizin üstüne geri gelmez.
                if (!quiet) exec("am", "force-stop", XIAOMI)
                exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP")
            } else if (!quiet) {
                toast(app, "Arka ekrana açılamadı: " + (lastError.ifBlank { log.lines().lastOrNull { it.isNotBlank() } ?: "" }) + " (Ayarlar → Uygulamalar → açma günlüğü)")
            }
        }
    }

    /** Herhangi bir ekranda kamera uygulaması şu an öndeyse true (Xiaomi'nin kamera geçişine karışmamak için). */
    private fun cameraActive(): Boolean {
        val out = exec("dumpsys", "activity", "activities") ?: return false
        return out.lineSequence().any {
            ("ResumedActivity" in it || "topResumedActivity" in it || "mFocusedApp" in it) && "camera" in it.lowercase()
        }
    }

    private class Task(val id: String, val component: String, val display: Int, val visible: Boolean, val root: String = id)

    private fun tasks(): List<Task> {
        val list = exec("am", "stack", "list") ?: return emptyList()
        var display = -1
        var root = ""
        val out = ArrayList<Task>()
        for (line in list.lineSequence()) {
            Regex("displayId=(\\d+)").find(line)?.let { if (line.startsWith("RootTask") || line.startsWith("Stack")) display = it.groupValues[1].toInt() }
            if (line.startsWith("RootTask") || line.startsWith("Stack")) root = Regex("id=(\\d+)").find(line)?.groupValues?.get(1) ?: ""
            val task = Regex("taskId=(\\d+): (\\S+)").find(line) ?: continue
            out.add(Task(task.groupValues[1], task.groupValues[2], display, "visible=true" in line, root.ifEmpty { task.groupValues[1] }))
        }
        return out
    }

    /** Ön ekranda açıp görevi arkaya taşır; görev numarasını döndürür. */
    private fun startAndMove(component: String, match: String, id: Int): String? {
        exec("am", "start", "-n", component) ?: return null
        Thread.sleep(700)
        val task = tasks().firstOrNull { match in it.component } ?: return null
        return if (moveTask(task, id)) task.id else null
    }

    @Volatile var log = ""
    private fun note(text: String) { log = (log + text + "\n").takeLast(3000) }

    /** Görevi (önce kök görev numarasıyla, olmazsa görev numarasıyla) ekrana taşır. */
    private fun moveTask(t: Task, id: Int): Boolean {
        for (n in listOf(t.root, t.id).distinct()) {
            val r = exec("am", "display", "move-stack", n, id.toString())
            note("move-stack $n -> $id : ${if (r != null) "tamam" else lastError}")
            if (r != null) return true
        }
        return false
    }

    private fun lend(context: Context, task: String) {
        lentTask = task
        sleeping = false
        val id = displayId(context)
        applyDensity(context)
        exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP")
        exec("appops", "set", context.packageName, "SYSTEM_ALERT_WINDOW", "allow")
        main.postDelayed({ RearControls.show(context.applicationContext) }, 400)
    }

    @Volatile private var densitySaved = false

    /**
     * Arka ekran yalnızca 596 piksel yüksekliğinde; telefon yoğunluğuyla açılan uygulamalar sığmıyor.
     * Açılan uygulamalar için yoğunluk düşürülür (varsayılan 240), geri dönünce eski değer yüklenir.
     */
    private fun applyDensity(context: Context) {
        val env = (context.applicationContext as App).env
        val dpi = env.get("dpi", "240")
        if (dpi == "0" || densitySaved) return
        val id = displayId(context).toString()
        val before = exec("wm", "density", "-d", id)
        env.put("dpi.eski", before?.let { Regex("Override density: (\\d+)").find(it)?.groupValues?.get(1) } ?: "")
        densitySaved = true
        exec("wm", "density", dpi, "-d", id)
    }

    private fun restoreDensity(context: Context) {
        val env = (context.applicationContext as App).env
        if (!densitySaved) return
        densitySaved = false
        val old = env.get("dpi.eski", "")
        val id = displayId(context).toString()
        if (old.isEmpty()) exec("wm", "density", "reset", "-d", id) else exec("wm", "density", old, "-d", id)
    }

    /** Seçilen uygulamayı arka ekranda açar. */
    fun openApp(context: Context, pkg: String) {
        val app = context.applicationContext
        val component = app.packageManager.getLaunchIntentForPackage(pkg)?.component
        openingUntil = SystemClock.elapsedRealtime() + 12_000
        shell.execute {
            if (!ready()) { openingUntil = 0; say("Shizuku çalışmıyor veya izin yok"); return@execute }
            if (component == null) { say("Başlatma bilgisi bulunamadı: $pkg"); return@execute }
            val id = displayId(app)
            val name = component.flattenToString()
            log = ""
            val state = app.getSystemService(DisplayManager::class.java).getDisplay(id)?.state
            note("ekranlar: " + app.getSystemService(DisplayManager::class.java).displays.joinToString { "${it.displayId}=${it.name} ${it.mode.physicalWidth}x${it.mode.physicalHeight} d${it.state}" })
            note("hedef ekran=$id durum=$state uyuyor=$sleeping uygulama=$pkg")
            // Arka ekran kapalıysa sistem uygulamayı ön ekrana yollar; önce uyandır.
            if (state != Display.STATE_ON || sleeping) {
                sleeping = false
                exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP")
                Thread.sleep(500)
            }
            var task: String? = null
            fun onRear() = tasks().filter { it.component.startsWith("$pkg/") && (it.display == id || it.display == -1) }.firstOrNull()?.id
            // 1) Arka ekranda çalışan kendi penceremizden, hedef ekran belirterek başlat (en güvenilir yol).
            val host = RearActivity.current?.get()
            if (host != null) {
                val opened = CountDownLatch(1)
                main.post {
                    runCatching {
                        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                            .setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        host.startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(id).toBundle())
                    }.onFailure { lastError = it.message?.take(80) ?: "başlatılamadı" }
                    opened.countDown()
                }
                opened.await(3, TimeUnit.SECONDS)
                for (i in 0..5) { Thread.sleep(400); task = onRear(); if (task != null) break }
            }
            // 2) Kabuk ile doğrudan arka ekranda başlat.
            if (task == null) {
                applyDensity(app)
                note("kendi pencere: ${if (host == null) "yok" else "denendi $lastError"}")
                exec("am", "start", "--display", id.toString(), "--windowingMode", "1", "-n", name)
                    ?: exec("am", "start", "--display", id.toString(), "-n", name)
                for (i in 0..3) { Thread.sleep(450); task = onRear(); if (task != null) break }
            }
            // 3) Ön ekranda açıp taşı.
            if (task == null) {
                note("görevler: " + tasks().filter { it.component.startsWith("$pkg/") }.joinToString { "task=${it.id} kök=${it.root} ekran=${it.display}" })
                task = startAndMove(name, "$pkg/", id)
                if (task != null) { Thread.sleep(400); if (onRear() == null) task = null }
            }
            lentPkg = pkg
            if (task == null) { openingUntil = 0; say("Açılamadı: $lastError", 7000) } else lend(app, task)
        }
    }

    /** Ön ekrandaki uygulamayı arkaya yansıtır; zaten yansıtılmışsa geri getirir. */
    fun mirror(context: Context) {
        val app = context.applicationContext
        if (lentTask != null) {
            bringBack(app, reopen = true)
            return
        }
        shell.execute {
            if (!ready()) {
                toast(app, "Yansıtma için Shizuku gerekli")
                return@execute
            }
            exec("cmd", "statusbar", "collapse")
            Thread.sleep(500)
            val top = tasks().firstOrNull {
                it.display <= 0 && it.visible && !it.component.startsWith(app.packageName) &&
                    "launcher" !in it.component.lowercase() && !it.component.startsWith("com.miui.home")
            }
            if (top == null || exec("am", "display", "move-stack", top.id, displayId(app).toString()) == null) {
                toast(app, "Yansıtılacak uygulama bulunamadı")
            } else {
                lend(app, top.id)
            }
        }
    }

    /** Yansıtılan uygulamayı ön ekrana alır ve paneli geri getirir. */
    fun bringBack(context: Context, reopen: Boolean) {
        val app = context.applicationContext
        val task = lentTask ?: return
        lentTask = null
        main.post { RearControls.hide() }
        shell.execute {
            if (task != "-1") exec("am", "display", "move-stack", task, "0")
            restoreDensity(app)
        }
        if (reopen && KeeperService.running) show(app, quiet = true)
    }

    fun back(context: Context) = command(context, "input", "-d", displayId(context).toString(), "keyevent", "KEYCODE_BACK")

    /** Ön ekran açılıp kapandıktan sonra arka ekrandaki uygulamayı yeniden öne alır ve uyandırır. */
    fun recover(context: Context) {
        val app = context.applicationContext
        val task = lentTask ?: return
        val id = displayId(app)
        shell.execute {
            // Ön ekranda kamera açıksa (veya ön ekranda görünür bir uygulama varsa) hiçbir şeyi arka ekrana taşıma.
            if (cameraActive()) return@execute
            exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP")
            if (task == "-1") {
                main.post { RearControls.show(app) }
                return@execute
            }
            val here = tasks().firstOrNull { it.id == task }
            if (here == null) {
                lentTask = null
                main.post { RearControls.hide() }
                restoreDensity(app)
            } else {
                // Yalnızca görev gerçekten ön ekrana kaymışsa yeniden arka ekrana alınır.
                if (here.display != id) exec("am", "display", "move-stack", here.root, id.toString())
                main.post { RearControls.show(app) }
            }
        }
    }

    /** Sağdan kısa çekme: bir önceki ekran. Uygulama tamamen kapandıysa ana menüye geçer. */
    fun backOrHome(context: Context) {
        val app = context.applicationContext
        val task = lentTask ?: return
        shell.execute {
            val id = displayId(app).toString()
            val env = (app as App).env
            // Yöntem: 0 tuş, 1 kenar hareketi (sistem geri hareketi), 2 önce tuş olmazsa hareket.
            val method = env.get("geri.yontem", "0")
            fun key() = exec("input", "-d", id, "keyevent", "4") != null
            fun gesture() = exec("input", "-d", id, "swipe", "2", "300", "320", "300", "150") != null
            when (method) {
                "1" -> gesture()
                "2" -> if (!key()) gesture()
                else -> key()
            }
            Thread.sleep(700)
            if (task != "-1" && tasks().none { it.id == task }) main.post { bringBack(app, reopen = true) }
        }
    }

    /** Sağdan çekip basılı tutma: uygulamayı kapatıp mini başlatıcıya (ana menü) döner. */
    fun home(context: Context) {
        val app = context.applicationContext
        val task = lentTask
        shell.execute {
            if (task != null && task != "-1") exec("am", "task", "remove", task) ?: exec("am", "display", "move-stack", task, "0")
            main.post { bringBack(app, reopen = true) }
        }
    }

    fun wake(context: Context) {
        val id = displayId(context)
        shell.execute { exec("input", "-d", id.toString(), "keyevent", "KEYCODE_WAKEUP") }
    }

    /** Telefon ön yüzü yukarı, arka ekran masaya bakıyor (sensörle bulunur). */
    @Volatile var facingTable = false

    /** "Kapalı" durumdan çıkar ve ekranı yakar. Arka ekran masaya bakıyorsa (ve seçenek açıksa) hiçbir şey yakmaz. */
    fun wakeUp(context: Context) {
        val env = (context.applicationContext as App).env
        if (facingTable && env.get("duz.kapat", "0") == "1") {
            sleeping = true
            RearActivity.current?.get()?.refresh()
            return
        }
        sleeping = false
        wokeAt = SystemClock.elapsedRealtime()
        wake(context)
        RearActivity.current?.get()?.refresh()
    }

    fun sleep() {
        sleeping = true
        RearActivity.current?.get()?.refresh()
    }

    /** Penceremizi kapatır ve Xiaomi'nin arka ekranını geri getirir. */
    fun hide(context: Context) {
        val id = displayId(context)
        bringBack(context, reopen = false)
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
