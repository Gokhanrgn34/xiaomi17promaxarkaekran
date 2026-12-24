package com.gokhan.arkaekran.android

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.view.Display
import com.gokhan.arkaekran.core.getInt

/** Arka ekrandan, kutucuklardan ve widget'tan gelen komutlar. */
object Actions {
    fun run(context: Context, command: String) {
        val app = context.applicationContext as App
        val env = app.env
        when {
            command.startsWith("uygulama:") -> Rear.openApp(app, command.substringAfter(':'))
            command.startsWith("ayar:") -> setting(app, command.substringAfter(':'))
            command == "ayna" -> Rear.mirror(app)
            command == "harita" -> Rear.openApp(app, "com.google.android.apps.maps")
            command == "galeri" -> Rear.openApp(
                app, if (app.packageManager.getLaunchIntentForPackage("com.miui.gallery") != null) "com.miui.gallery" else "com.google.android.apps.photos",
            )
            // Arka ekrandan çağrılsa da ön ekranda açılmalı.
            command == "karart" -> app.startActivity(
                Intent(app, BlackActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                ActivityOptions.makeBasic().setLaunchDisplayId(Display.DEFAULT_DISPLAY).toBundle(),
            )
            command == "kilit" -> Rear.command(app, "input", "keyevent", "KEYCODE_POWER")
            command == "uyu" -> Rear.sleep()
            command == "ac-kapat" -> toggle(app)
            command.startsWith("dokun:") -> touch(app, command.removePrefix("dokun:"))
            command.startsWith("sayfa:") -> {
                app.deck.find(command.substringAfter(':'))?.let { app.deck.open(it, env) }
                if (!KeeperService.running) toggle(app) else Rear.wakeUp(app)
            }
        }
    }

    /** Arka ekran dokunmatik yüzeyi: ön ekrana dokunma/kaydırma/tuş gönderir (Shizuku). */
    @Suppress("DEPRECATION")
    private fun touch(app: App, spec: String) {
        val kind = spec.substringBefore(':')
        val arg = spec.substringAfter(':')
        val size = android.graphics.Point().also {
            app.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.getRealSize(it)
        }
        fun px(f: String, max: Int) = ((f.toFloatOrNull() ?: 0.5f) * max).toInt().toString()
        val n = arg.split(',')
        when (kind) {
            "tap" -> if (n.size >= 2) Rear.command(app, "input", "-d", "0", "tap", px(n[0], size.x), px(n[1], size.y))
            "long" -> if (n.size >= 2) {
                val x = px(n[0], size.x); val y = px(n[1], size.y)
                Rear.command(app, "input", "-d", "0", "swipe", x, y, x, y, "700")
            }
            "swipe" -> if (n.size >= 5) Rear.command(app, "input", "-d", "0", "swipe",
                px(n[0], size.x), px(n[1], size.y), px(n[2], size.x), px(n[3], size.y), n[4])
            "tus" -> if (arg == "bildirim") Rear.command(app, "cmd", "statusbar", "expand-notifications")
                else Rear.command(app, "input", "-d", "0", "keyevent", arg)
        }
    }

    fun toggle(context: Context) {
        if (KeeperService.running) {
            KeeperService.stop(context)
        } else if (!Rear.ready()) {
            Rear.toast(context, "Önce Shizuku'yu başlatıp izin ver")
        } else {
            KeeperService.start(context)
        }
    }

    private fun setting(app: App, name: String) {
        val env = app.env
        val on = env.control(name) != true
        val word = if (on) "enable" else "disable"
        fun shell(vararg c: String) = Rear.command(app, *c)
        when (name) {
            "wifi" -> shell("svc", "wifi", word)
            "bt" -> shell("svc", "bluetooth", word)
            "veri" -> shell("svc", "data", word)
            "ucak" -> shell("cmd", "connectivity", "airplane-mode", word)
            "rahatsiz" -> shell("cmd", "notification", "set_dnd", if (on) "on" else "off")
            "sessiz" -> shell("cmd", "audio", "set-ringer-mode", if (on) "SILENT" else "NORMAL")
            "konum" -> shell("cmd", "location", "set-location-enabled", on.toString())
            "karanlik" -> shell("cmd", "uimode", "night", if (on) "yes" else "no")
            "dondur" -> shell("settings", "put", "system", "accelerometer_rotation", if (on) "1" else "0")
            "tasarruf" -> shell("cmd", "power", "set-mode", if (on) "1" else "0")
            "parlak+", "parlak-" -> {
                val level = (env.getInt("on.parlaklik", 50) + if (name == "parlak+") 15 else -15).coerceIn(5, 100)
                env.put("on.parlaklik", level.toString())
                shell("cmd", "display", "set-brightness", (level / 100f).toString())
            }
        }
    }
}
