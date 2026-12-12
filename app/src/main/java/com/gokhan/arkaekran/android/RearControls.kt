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
    private var edgeView: android.view.View? = null
    private var dimView: android.view.View? = null
    private var bottomView: android.view.View? = null
    private var barView: android.view.View? = null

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
            // Başka uygulamalar açıkken de arka ekran parlaklığı ayarı geçerli olsun diye karartma katmanı.
            val shade = android.view.View(window)
            shade.setBackgroundColor(Color.BLACK)
            shade.alpha = 0f
            val shadeParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            )
            window.getSystemService(WindowManager::class.java).addView(shade, shadeParams)
            dimView = shade
            dim(context)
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
            // Küçük bir tutamaç; dokununca düğmeler açılır, 4 sn sonra tekrar kapanır.
            val buttons = ArrayList<TextView>()
            val handle = TextView(window)
            val collapse = Runnable { buttons.forEach { it.visibility = android.view.View.GONE } }
            handle.text = "⋮"
            handle.setTextColor(0xCCFFFFFF.toInt())
            handle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 30f)
            handle.gravity = Gravity.CENTER
            handle.background = GradientDrawable().apply { setColor(0x66000000); cornerRadius = 24f }
            handle.setOnClickListener {
                val open = buttons.first().visibility != android.view.View.VISIBLE
                handle.removeCallbacks(collapse)
                buttons.forEach { it.visibility = if (open) android.view.View.VISIBLE else android.view.View.GONE }
                if (open) handle.postDelayed(collapse, 4000)
            }
            fun small(label: String, action: () -> Unit) {
                button(label) { action(); collapse.run() }
                val t = row.getChildAt(row.childCount - 1) as TextView
                t.visibility = android.view.View.GONE
                t.layoutParams = LinearLayout.LayoutParams(64, 56).apply { marginEnd = 8 }
                t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 28f)
                buttons.add(t)
            }
            small("◀") { Rear.back(context) }
            small("⌂") { Rear.bringBack(context, reopen = true) }
            small("✕") { Rear.bringBack(context, reopen = false) }
            row.addView(handle, LinearLayout.LayoutParams(48, 56))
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
            // Sağ kenardan sola çekme: kısa = geri, çekip basılı tut = ana menü.
            val edge = android.view.View(window)
            var startX = 0f
            var pulled = false
            var homed = false
            val goHome = Runnable {
                if (pulled) {
                    homed = true
                    edge.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                    Rear.home(context)
                }
            }
            edge.setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> { startX = e.rawX; pulled = false; homed = false }
                    android.view.MotionEvent.ACTION_MOVE -> if (!pulled && startX - e.rawX > 60) {
                        pulled = true
                        edge.postDelayed(goHome, 600)
                    }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        edge.removeCallbacks(goHome)
                        if (e.actionMasked == android.view.MotionEvent.ACTION_UP && pulled && !homed) Rear.backOrHome(context)
                        pulled = false
                    }
                }
                true
            }
            val edgeParams = WindowManager.LayoutParams(
                64, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
            )
            edgeParams.gravity = Gravity.END or Gravity.TOP
            manager?.addView(edge, edgeParams)
            edgeView = edge

            // Alt kenardan yukarı çekme: Geri / Ana menü / Kapat düğmeleri 5 sn görünür.
            val mgr = manager ?: return
            fun closeBar() { barView?.let { b -> runCatching { mgr.removeView(b) } }; barView = null }
            fun openBar() {
                if (barView != null) return
                val bar = LinearLayout(window)
                bar.background = GradientDrawable().apply { setColor(0xE61C1C1E.toInt()); cornerRadius = 48f }
                bar.setPadding(16, 10, 16, 10)
                fun b(label: String, action: () -> Unit) {
                    val t = TextView(window)
                    t.text = label
                    t.setTextColor(Color.WHITE)
                    t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 40f)
                    t.gravity = Gravity.CENTER
                    t.background = GradientDrawable().apply { setColor(0x33FFFFFF); cornerRadius = 40f }
                    t.setOnClickListener { closeBar(); action() }
                    bar.addView(t, LinearLayout.LayoutParams(120, 80).apply { marginStart = 12; marginEnd = 12 })
                }
                b("◀") { Rear.back(context) }
                b("⌂") { Rear.bringBack(context, reopen = true) }
                b("✕") { Rear.bringBack(context, reopen = false) }
                val bp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
                )
                bp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bp.y = 24
                mgr.addView(bar, bp)
                barView = bar
                bar.postDelayed({ closeBar() }, 5000)
            }
            val bottom = android.view.View(window)
            var startY = 0f
            bottom.setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> startY = e.rawY
                    android.view.MotionEvent.ACTION_MOVE -> if (startY - e.rawY > 50) { startY = Float.MAX_VALUE; openBar() }
                }
                true
            }
            val bottomParams = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, 44, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
            )
            bottomParams.gravity = Gravity.BOTTOM or Gravity.START
            mgr.addView(bottom, bottomParams)
            bottomView = bottom
        }
    }

    /** Parlaklık ayarını karartma katmanına yansıtır. */
    fun dim(context: Context) {
        val v = dimView ?: return
        val level = Rear.brightness((context.applicationContext as App).env)
        v.post { v.alpha = (100 - level) / 100f * 0.85f }
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { manager?.removeView(v) }
        edgeView?.let { e -> runCatching { manager?.removeView(e) } }
        edgeView = null
        barView?.let { b -> runCatching { manager?.removeView(b) } }
        barView = null
        bottomView?.let { b -> runCatching { manager?.removeView(b) } }
        bottomView = null
        dimView?.let { d -> runCatching { manager?.removeView(d) } }
        dimView = null
    }
}
