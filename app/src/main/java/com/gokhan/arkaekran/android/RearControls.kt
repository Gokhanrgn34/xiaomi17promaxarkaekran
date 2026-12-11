package com.gokhan.arkaekran.android

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** Arka ekranda başka bir uygulama açıkken sağ altta duran Geri / Panel / Telefona düğmeleri. */
object RearControls {
    private var view: LinearLayout? = null
    private var manager: WindowManager? = null

    fun show(context: Context) {
        hide()
        if (!Settings.canDrawOverlays(context)) {
            Rear.toast(context, "Arka ekran düğmeleri için “diğer uygulamaların üzerinde göster” iznini ver")
            return
        }
        runCatching {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Rear.displayId(context)) ?: return
            val window = context.createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            val row = LinearLayout(window)
            fun button(label: String, action: () -> Unit) {
                val text = TextView(window)
                text.text = label
                text.setTextColor(Color.WHITE)
                text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 34f)
                text.gravity = Gravity.CENTER
                text.background = GradientDrawable().apply {
                    setColor(0xCC1C1C1E.toInt())
                    cornerRadius = 36f
                }
                text.setOnClickListener { action() }
                row.addView(text, LinearLayout.LayoutParams(84, 72).apply { marginStart = 10 })
            }
            button("◀") { Rear.back(context) }
            button("⌂") { Rear.bringBack(context, reopen = true) }
            button("✕") { Rear.bringBack(context, reopen = false) }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
            )
            params.gravity = Gravity.BOTTOM or Gravity.END
            params.x = 12
            params.y = 8
            manager = window.getSystemService(WindowManager::class.java).also { it.addView(row, params) }
            view = row
        }
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { manager?.removeView(v) }
    }
}
