package com.gokhan.arkaekran.android

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.gokhan.arkaekran.core.Dir
import com.gokhan.arkaekran.core.Page
import java.lang.ref.WeakReference
import kotlin.math.abs

/** Arka ekrandaki tek penceremiz. */
open class RearActivity : Activity() {
    protected open val isRear get() = (display?.displayId ?: Display.DEFAULT_DISPLAY) != Display.DEFAULT_DISPLAY

    private val app get() = application as App
    private var visible = false
    /** Pencere gerçekten arka ekranda mı (ön ekrandan taşınmış olabilir). */
    val onRear get() = isRear
    val showing get() = visible
    private lateinit var view: DeckView
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            app.deck.pages.forEach { it.background(app.env) }
            view.invalidate()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        view = DeckView(this)
        setContentView(view)
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.hide(WindowInsets.Type.systemBars())
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    override fun onStart() {
        super.onStart()
        visible = true
        if (this !is PreviewActivity) {
            current = WeakReference(this)
            cameraOpen = false
        }
        if (app.env.get("acik", "0") == "1") window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        app.deck.start(app.env)
        handler.post(tick)
    }

    override fun onStop() {
        visible = false
        handler.removeCallbacks(tick)
        app.env.watch(emptySet())
        app.deck.stop(app.env)
        super.onStop()
    }

    override fun onDestroy() {
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    @SuppressLint("ViewConstructor")
    private inner class DeckView(context: Context) : View(context) {
        private val painter = CanvasPainter(context)
        private var scale = 1f
        private var dx = 0f
        private var dy = 0f

        private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                app.deck.tap(lx(e.x), ly(e.y), app.env)
                invalidate()
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                app.deck.longPress(lx(e.x), ly(e.y), app.env)
                invalidate()
            }

            override fun onFling(first: MotionEvent?, last: MotionEvent, vx: Float, vy: Float): Boolean {
                val a = first ?: return false
                val mx = (last.x - a.x) / scale
                val my = (last.y - a.y) / scale
                if (maxOf(abs(mx), abs(my)) < 50) return false
                val dir = if (abs(mx) > abs(my)) { if (mx > 0) Dir.RIGHT else Dir.LEFT } else { if (my > 0) Dir.DOWN else Dir.UP }
                app.deck.swipe(dir, app.env)
                invalidate()
                return true
            }
        })

        private fun lx(x: Float) = (x - dx) / scale
        private fun ly(y: Float) = (y - dy) / scale

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent) = gestures.onTouchEvent(event)

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(Color.BLACK)
            // Arka panelde kameraların kapladığı şerit (976 pikselin 296'sı) boş bırakılır.
            val cut = if (isRear) width * (app.env.get("kamera.pay", "296").toIntOrNull() ?: 296) / 976f else 0f
            val onRight = app.env.get("kamera.sag", "0") == "1"
            val free = width - cut
            scale = minOf(free / (Page.W + 36), height / 596f)
            dx = (if (onRight) 0f else cut) + (free - Page.W * scale) / 2
            dy = (height - 560f * scale) / 2
            painter.canvas = canvas
            canvas.save()
            canvas.translate(dx, dy)
            canvas.scale(scale, scale)
            canvas.clipRect(0f, 0f, Page.W, 566f)
            app.env.watch(app.deck.needs)
            app.deck.draw(painter, app.env)
            canvas.restore()
            val fps = app.deck.fps
            if (fps > 1) postInvalidateDelayed(1000L / fps)
        }
    }

    companion object {
        /** Arka ekranda yaşayan pencere (varsa). */
        var current: WeakReference<RearActivity>? = null
        /** Kamera üstümüzdeyken pencereyi öne çekme. */
        var cameraOpen = false
    }
}

/** Telefonun ön ekranında deneme. */
class PreviewActivity : RearActivity() {
    override val isRear get() = false
}
