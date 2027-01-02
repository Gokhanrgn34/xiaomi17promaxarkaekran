package com.gokhan.arkaekran.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.gokhan.arkaekran.core.Col
import com.gokhan.arkaekran.core.Deck
import com.gokhan.arkaekran.core.Dir
import com.gokhan.arkaekran.core.Panel
import com.gokhan.arkaekran.core.getInt
import java.io.File
import kotlin.math.abs

/**
 * 976×596'lık paneli çizen ve dokunuşları ileten görünüm. [simulate] ise kamera mercekleri
 * de çizilir; böylece telefondaki önizleme arka ekranın birebir benzeri olur.
 */
@SuppressLint("ViewConstructor")
class PanelView(context: Context, private val deck: Deck, private val simulate: Boolean) : View(context) {
    private val env = (context.applicationContext as App).env
    private val painter = CanvasPainter(context)
    private val lens = Paint(Paint.ANTI_ALIAS_FLAG)
    private var scale = 1f
    private var dx = 0f
    private var dy = 0f
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var tapped = false
    private var pinchTotal = 1f
    private var pinched = false
    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(d: ScaleGestureDetector): Boolean { pinchTotal = 1f; return true }
        override fun onScale(d: ScaleGestureDetector): Boolean {
            pinchTotal *= d.scaleFactor
            if (!pinched && (pinchTotal > 1.2f || pinchTotal < 0.83f)) {
                pinched = true
                deck.pinch(pinchTotal > 1f, env)
                invalidate()
            }
            return true
        }
    })
    var onVideo: ((File?) -> Unit)? = null

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            tapped = true
            if (Rear.sleeping && !simulate) Rear.wakeUp(context) else deck.tap(lx(e.x), ly(e.y), env)
            invalidate()
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            tapped = true
            deck.longPress(lx(e.x), ly(e.y), env)
            invalidate()
        }

        override fun onScroll(first: MotionEvent?, last: MotionEvent, dx: Float, dy: Float): Boolean {
            val a = first ?: return false
            if (!dragging && !deck.drag(lx(a.x), ly(a.y), 0f, 0f, env)) return false
            dragging = true
            deck.drag(lx(a.x), ly(a.y), dx / scale, dy / scale, env)
            invalidate()
            return true
        }

        override fun onFling(first: MotionEvent?, last: MotionEvent, vx: Float, vy: Float): Boolean {
            val a = first ?: return false
            if (dragging) {
                val moved = Math.hypot((last.x - a.x).toDouble(), (last.y - a.y).toDouble()) / scale
                if (moved < 40) return false
                deck.fling(lx(a.x), ly(a.y), vx / scale, vy / scale, env)
                invalidate()
                return true
            }
            val mx = (last.x - a.x) / scale
            val my = (last.y - a.y) / scale
            if (maxOf(abs(mx), abs(my)) < 60) return false
            val dir = if (abs(mx) > abs(my)) { if (mx > 0) Dir.RIGHT else Dir.LEFT } else { if (my > 0) Dir.DOWN else Dir.UP }
            deck.swipe(dir, lx(a.x), ly(a.y), env)
            invalidate()
            return true
        }
    })

    /** Görünmeyen görünüm sensör tutmaz. */
    fun release() = env.watch(this, emptySet())

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) release()
    }

    private fun lx(x: Float) = (x - dx) / scale
    private fun ly(y: Float) = (y - dy) / scale

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            dragging = false
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        pinch.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            pinched = false
            downX = event.x; downY = event.y; downAt = event.eventTime; tapped = false
        }
        // İki parmak varken veya bir kez sıkıştırılınca tek parmak hareketleri sayılmaz.
        if (pinch.isInProgress || pinched || event.pointerCount > 1) {
            if (event.actionMasked == MotionEvent.ACTION_UP) pinched = false
            return true
        }
        val handled = gestures.onTouchEvent(event)
        // Parmak titremesi sistem eşiğini aşsa da kısa ve az oynayan dokunuş "dokunma" sayılır.
        if (event.actionMasked == MotionEvent.ACTION_UP && !tapped && event.eventTime - downAt < 450) {
            val dist = Math.hypot((event.x - downX).toDouble(), (event.y - downY).toDouble()) / scale
            if (dist < 40) {
                tapped = true
                if (Rear.sleeping && !simulate) Rear.wakeUp(context) else deck.tap(lx(event.x), ly(event.y), env)
                invalidate()
            }
        }
        return handled
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (Rear.sleeping && !simulate) {
            env.watch(this, emptySet())
            onVideo?.invoke(null)
            postInvalidateDelayed(1000)
            return
        }
        scale = minOf(width / Panel.W, height / Panel.H)
        dx = (width - Panel.W * scale) / 2
        dy = (height - Panel.H * scale) / 2
        painter.canvas = canvas
        painter.videoRequest = null
        canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        canvas.clipRect(0f, 0f, Panel.W, Panel.H)
        env.watch(this, deck.needs)
        deck.draw(painter, env)
        val dim = 100 - Rear.brightness(env)
        if (dim > 0) canvas.drawColor(Color.argb(dim * 6 / 5, 0, 0, 0))
        if (simulate) {
            val (x, y1, y2) = Panel.lenses(env)
            val r = Panel.lensRadius(env)
            for (y in floatArrayOf(y1, y2)) {
                lens.color = 0xFF1E1E22.toInt()
                canvas.drawCircle(x, y, r, lens)
                lens.color = 0xFF30303A.toInt()
                canvas.drawCircle(x, y, r * 0.55f, lens)
                lens.color = Col.alpha(Col.BLUE, 0.35f)
                canvas.drawCircle(x - r * 0.14f, y - r * 0.14f, r * 0.14f, lens)
            }
        }
        // Hata veya ilerleme mesajı (arka ekranda görünür).
        if (Rear.notice.isNotEmpty() && android.os.SystemClock.elapsedRealtime() < Rear.noticeUntil) {
            val text = Rear.notice
            lens.textSize = 28f
            lens.textAlign = Paint.Align.CENTER
            val x = Panel.W / 2 + 120
            lens.color = 0xE61C1C1E.toInt()
            canvas.drawRoundRect(x - 330, Panel.H - 150, x + 330, Panel.H - 90, 30f, 30f, lens)
            lens.color = Color.WHITE
            canvas.drawText(text.take(46), x, Panel.H - 112, lens)
        }
        canvas.restore()
        onVideo?.invoke(painter.videoRequest)
        var fps = deck.fps
        val saver = env.getInt("pil.mod", 0)
        if (saver != 0 && !(fps > 20 && deck.inCallNow())) {
            val b = env.battery()
            if (saver == 1 || (saver == 2 && !b.charging && b.level <= listOf(10, 15, 20, 30, 40)[env.getInt("pil.esik", 2).mod(5)])) fps = minOf(fps, listOf(10, 15, 20, 30)[env.getInt("pil.fps", 0).mod(4)])
        }
        if (fps > 1) postInvalidateDelayed(1000L / fps) else postInvalidateDelayed(1000)
    }
}
