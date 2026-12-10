package com.gokhan.arkaekran.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.gokhan.arkaekran.core.Align
import com.gokhan.arkaekran.core.Painter
import java.io.File

class CanvasPainter(private val context: Context) : Painter {
    lateinit var canvas: Canvas
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val path = Path()
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val heavy = Typeface.create("sans-serif", Typeface.BOLD)
    private var bitmap: Bitmap? = null
    private var bitmapStamp = -1L

    private fun fill(color: Int, stroke: Float = 0f): Paint {
        paint.color = color
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        return paint
    }

    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, radius: Float, stroke: Float) {
        box.set(x, y, x + w, y + h)
        canvas.drawRoundRect(box, radius, radius, fill(color, stroke))
    }

    override fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float) =
        canvas.drawCircle(cx, cy, r, fill(color, stroke))

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) =
        canvas.drawLine(x1, y1, x2, y2, fill(color, width))

    override fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, color: Int, width: Float) {
        box.set(cx - r, cy - r, cx + r, cy + r)
        val p = fill(color, width)
        p.strokeCap = Paint.Cap.BUTT
        canvas.drawArc(box, start, sweep, false, p)
    }

    override fun poly(points: FloatArray, color: Int) {
        path.rewind()
        path.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
        path.close()
        canvas.drawPath(path, fill(color))
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean): Paint {
        val p = fill(color)
        p.textSize = size
        p.typeface = if (bold) heavy else regular
        return p
    }

    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align, bold: Boolean) {
        val p = textPaint(size, color, bold)
        p.textAlign = when (align) {
            Align.LEFT -> Paint.Align.LEFT
            Align.CENTER -> Paint.Align.CENTER
            Align.RIGHT -> Paint.Align.RIGHT
        }
        canvas.drawText(s, x, y - (p.ascent() + p.descent()) / 2, p)
    }

    override fun textWidth(s: String, size: Float, bold: Boolean): Float =
        textPaint(size, paint.color, bold).measureText(s)

    override fun save() { canvas.save() }
    override fun restore() = canvas.restore()
    override fun translate(dx: Float, dy: Float) = canvas.translate(dx, dy)
    override fun scale(sx: Float, sy: Float, px: Float, py: Float) = canvas.scale(sx, sy, px, py)
    override fun rotate(degrees: Float, px: Float, py: Float) = canvas.rotate(degrees, px, py)

    override fun photo(x: Float, y: Float, w: Float, h: Float): Boolean {
        val file = photoFile(context)
        val stamp = if (file.exists()) file.lastModified() else -1L
        if (stamp != bitmapStamp) {
            bitmapStamp = stamp
            bitmap = if (stamp < 0) null else runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                    val longest = maxOf(info.size.width, info.size.height)
                    decoder.setTargetSampleSize(maxOf(1, longest / 1400))
                }
            }.getOrNull()
        }
        val b = bitmap ?: return false
        val scale = maxOf(w / b.width, h / b.height)
        val sw = (w / scale).toInt()
        val sh = (h / scale).toInt()
        val src = Rect((b.width - sw) / 2, (b.height - sh) / 2, (b.width + sw) / 2, (b.height + sh) / 2)
        box.set(x, y, x + w, y + h)
        canvas.drawBitmap(b, src, box, fill(-1))
        return true
    }

    companion object {
        fun photoFile(context: Context) = File(context.filesDir, "fotograf")
    }
}
