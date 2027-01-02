package com.gokhan.arkaekran.android

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.MediaStore
import android.util.LruCache
import com.gokhan.arkaekran.core.Align
import com.gokhan.arkaekran.core.Painter
import java.io.File

/** Kullanıcının eklediği dosyalar ve galeri. */
object Library {
    private val VIDEO = setOf("mp4", "mkv", "webm", "3gp", "mov")
    private var files: List<File>? = null
    private var gallery: List<Uri> = emptyList()
    private var galleryAt = 0L

    fun folder(context: Context) = File(context.filesDir, "medya").apply { mkdirs() }
    fun files(context: Context): List<File> =
        files ?: folder(context).listFiles().orEmpty().sortedBy { it.name }.also { files = it }
    fun isVideo(file: File) = file.extension.lowercase() in VIDEO
    fun changed() { files = null }

    fun gallery(context: Context): List<Uri> {
        val now = System.currentTimeMillis()
        if (now - galleryAt > 60_000) {
            galleryAt = now
            gallery = runCatching {
                val base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                val out = ArrayList<Uri>()
                context.contentResolver.query(base, arrayOf(MediaStore.Images.Media._ID), null, null, MediaStore.Images.Media.DATE_ADDED + " DESC")
                    ?.use { c -> while (c.moveToNext() && out.size < 400) out.add(ContentUris.withAppendedId(base, c.getLong(0))) }
                out
            }.getOrDefault(emptyList())
        }
        return gallery
    }

    fun forgetGallery() { galleryAt = 0 }

    fun source(context: Context, key: String): ImageDecoder.Source? {
        val i = key.substringAfter(':').toIntOrNull() ?: return null
        return if (key.startsWith("u:")) files(context).getOrNull(i)?.let { ImageDecoder.createSource(it) }
        else gallery(context).getOrNull(i)?.let { ImageDecoder.createSource(context.contentResolver, it) }
    }

    fun name(context: Context, key: String): String {
        val i = key.substringAfter(':').toIntOrNull() ?: return ""
        return if (key.startsWith("u:")) files(context).getOrNull(i)?.name ?: "" else gallery(context).getOrNull(i)?.toString() ?: ""
    }
}

class CanvasPainter(private val context: Context) : Painter {
    lateinit var canvas: Canvas
    /** Bu karede istenen video dosyası. */
    var videoRequest: File? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()
    private val path = Path()
    private var regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private var heavy = Typeface.create("sans-serif", Typeface.BOLD)
    private var style = 0
    private val drawables = LruCache<String, Drawable>(14)
    private val icons = LruCache<String, Drawable>(80)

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

    override fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float) {
        canvas.drawCircle(cx, cy, r, fill(color, stroke))
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        canvas.drawLine(x1, y1, x2, y2, fill(color, width))
    }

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

    override fun font(style: Int) {
        if (style == this.style) return
        this.style = style
        val (family, face) = when (style) {
            1 -> "serif" to Typeface.NORMAL
            2 -> "monospace" to Typeface.NORMAL
            3 -> "sans-serif-condensed" to Typeface.NORMAL
            4 -> "sans-serif-thin" to Typeface.NORMAL
            5 -> "cursive" to Typeface.NORMAL
            6 -> "sans-serif-black" to Typeface.NORMAL
            7 -> "sans-serif" to Typeface.ITALIC
            else -> "sans-serif" to Typeface.NORMAL
        }
        regular = Typeface.create(family, face)
        heavy = if (style == 4) regular else Typeface.create(family, face or Typeface.BOLD)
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
    override fun restore() { canvas.restore() }
    override fun translate(dx: Float, dy: Float) { canvas.translate(dx, dy) }
    override fun scale(sx: Float, sy: Float, px: Float, py: Float) { canvas.scale(sx, sy, px, py) }
    override fun rotate(degrees: Float, px: Float, py: Float) { canvas.rotate(degrees, px, py) }
    override fun clip(x: Float, y: Float, w: Float, h: Float) { canvas.clipRect(x, y, x + w, y + h) }
    override fun fade(alpha: Float) {
        box.set(-1000f, -1000f, 2000f, 1600f)
        canvas.saveLayerAlpha(box, (alpha.coerceIn(0f, 1f) * 255).toInt())
    }

    override fun icon(key: String, x: Float, y: Float, size: Float): Boolean {
        val drawable = when {
            key.startsWith("app:") -> {
                val pkg = key.substring(4)
                icons.get(pkg) ?: runCatching { context.packageManager.getApplicationIcon(pkg) }.getOrNull()?.also { icons.put(pkg, it) }
            }
            key == "call" -> NoteListener.callPhoto(context)
            key == "nav" -> NoteListener.navIcon(context)
            else -> null
        } ?: return false
        canvas.save()
        if (key == "call") {
            path.rewind()
            path.addCircle(x + size / 2, y + size / 2, size / 2, Path.Direction.CW)
            canvas.clipPath(path)
        }
        drawable.setBounds(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt())
        drawable.draw(canvas)
        canvas.restore()
        return true
    }

    private val arts = LruCache<String, Bitmap>(5)
    private val artSrc = android.graphics.Rect()
    private val avatarCache = LruCache<String, Bitmap>(3)
    private val avatarPath = android.graphics.Path()
    private fun avatarPhoto(name: String, x: Float, y: Float, w: Float, h: Float): Boolean {
        val file = AvatarMaker.file(context, if (name == "foto") AvatarMaker.PHOTO else AvatarMaker.CARTOON)
        if (!file.exists()) return false
        val ck = name + file.lastModified()
        val bmp = avatarCache.get(ck) ?: runCatching { android.graphics.BitmapFactory.decodeFile(file.path) }.getOrNull()?.also { avatarCache.put(ck, it) } ?: return false
        box.set(x, y, x + w, y + h)
        avatarPath.reset(); avatarPath.addOval(box, android.graphics.Path.Direction.CW)
        canvas.save(); canvas.clipPath(avatarPath)
        canvas.drawBitmap(bmp, null, box, paint)
        canvas.restore()
        return true
    }

    private fun art(key: String, x: Float, y: Float, w: Float, h: Float): Boolean {
        val n = key.substringAfter(':').toIntOrNull() ?: return false
        val small = w < 400
        val ck = "$n$small"
        val bmp = arts.get(ck) ?: runCatching {
            context.assets.open("muzik/m%02d.jpg".format(n)).use {
                val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = if (small) 4 else 1 }
                android.graphics.BitmapFactory.decodeStream(it, null, o)
            }
        }.getOrNull()?.also { arts.put(ck, it) } ?: return false
        val scale = maxOf(w / bmp.width, h / bmp.height)
        val sw = w / scale; val sh = h / scale
        artSrc.set(((bmp.width - sw) / 2).toInt(), ((bmp.height - sh) / 2).toInt(), ((bmp.width + sw) / 2).toInt(), ((bmp.height + sh) / 2).toInt())
        box.set(x, y, x + w, y + h)
        canvas.drawBitmap(bmp, artSrc, box, paint)
        return true
    }

    override fun warp(key: String, cols: Int, rows: Int, verts: FloatArray): Boolean {
        val n = key.substringAfter(':').toIntOrNull() ?: return false
        val bmp = arts.get("${n}false") ?: runCatching {
            context.assets.open("muzik/m%02d.jpg".format(n)).use { android.graphics.BitmapFactory.decodeStream(it) }
        }.getOrNull()?.also { arts.put("${n}false", it) } ?: return false
        canvas.drawBitmapMesh(bmp, cols, rows, verts, 0, null, 0, paint)
        return true
    }

    override fun media(key: String, x: Float, y: Float, w: Float, h: Float, crop: Boolean): Boolean {
        if (key.startsWith("art:")) return art(key, x, y, w, h)
        if (key.startsWith("avatar:")) return avatarPhoto(key.substringAfter(':'), x, y, w, h)
        val small = w < 300
        val cacheKey = Library.name(context, key) + if (small) "#k" else ""
        val drawable = drawables.get(cacheKey) ?: runCatching {
            val source = Library.source(context, key) ?: return false
            ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                decoder.setTargetSampleSize(maxOf(1, longest / if (small) 240 else 1100))
            }
        }.getOrNull()?.also { drawables.put(cacheKey, it) } ?: return false
        if (drawable is Animatable && !drawable.isRunning) drawable.start()
        val iw = maxOf(1, drawable.intrinsicWidth).toFloat()
        val ih = maxOf(1, drawable.intrinsicHeight).toFloat()
        val scale = if (crop) maxOf(w / iw, h / ih) else minOf(w / iw, h / ih)
        val left = x + (w - iw * scale) / 2
        val top = y + (h - ih * scale) / 2
        canvas.save()
        canvas.clipRect(x, y, x + w, y + h)
        canvas.translate(left, top)
        canvas.scale(scale, scale)
        drawable.setBounds(0, 0, iw.toInt(), ih.toInt())
        drawable.draw(canvas)
        canvas.restore()
        return true
    }

    override fun video(key: String, x: Float, y: Float, w: Float, h: Float): Boolean {
        val i = key.substringAfter(':').toIntOrNull() ?: return false
        videoRequest = Library.files(context).getOrNull(i)
        return videoRequest != null
    }

    companion object {
        /** LED fotoğraf için resmi küçük bir renk ızgarasına indirger. */
        fun pixels(context: Context, key: String, cols: Int, rows: Int): IntArray? = runCatching {
            val source = Library.source(context, key) ?: return null
            val full = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 320))
            }
            val scale = maxOf(cols.toFloat() / full.width, rows.toFloat() / full.height)
            val cw = (cols / scale).toInt().coerceIn(1, full.width)
            val ch = (rows / scale).toInt().coerceIn(1, full.height)
            val cut = Bitmap.createBitmap(full, (full.width - cw) / 2, (full.height - ch) / 2, cw, ch)
            val tiny = Bitmap.createScaledBitmap(cut, cols, rows, true)
            IntArray(cols * rows).also { tiny.getPixels(it, 0, cols, 0, 0, cols, rows) }
        }.getOrNull()
    }
}
