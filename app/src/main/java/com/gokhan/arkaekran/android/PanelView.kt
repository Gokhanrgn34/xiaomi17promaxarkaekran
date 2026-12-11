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
            if (Rear.sleeping && !simulate) Rear.wakeUp(context) else deck.tap(lx(e.x), ly(e.y), env)
            invalidate()
            return true
        }

        override fun onLongPress(e: MotionEvent) {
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
        if (event.actionMasked == MotionEvent.ACTION_DOWN) pinched = false
        // İki parmak varken veya bir kez sıkıştırılınca tek parmak hareketleri sayılmaz.
        if (pinch.isInProgress || pinched || event.pointerCount > 1) {
            if (event.actionMasked == MotionEvent.ACTION_UP) pinched = false
            return true
        }
        return gestures.onTouchEvent(event)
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
        val dim = 100 - env.getInt("parlaklik", 100).coerceIn(10, 100)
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
        canvas.restore()
        onVideo?.invoke(painter.videoRequest)
        val fps = deck.fps
        if (fps > 1) postInvalidateDelayed(1000L / fps) else postInvalidateDelayed(1000)
    }
}
