package com.gokhan.arkaekran.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import com.gokhan.arkaekran.core.AvatarPage
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Fotoğraftan avatar: yüzü bulur, çizgi film biçiminde yüksek çözünürlüklü resim ve çizim avatar ayarları üretir. */
object AvatarMaker {
    const val SIZE = 1024
    const val CARTOON = "avatar_cizgi.png"
    const val PHOTO = "avatar_foto.png"

    class Result(val faceFound: Boolean, val settings: Map<String, Int>, val notes: List<String>)

    fun file(context: Context, name: String) = File(context.filesDir, name)

    fun build(context: Context, uri: Uri, current: (String) -> Int): Result {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        val full = ImageDecoder.decodeBitmap(src) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > 2400) { val k = 2400f / longest; d.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt()) }
        }
        val face = detect(full)
        // Yüzü ortalayan kare kırpma (saçı ve omuzların bir kısmını da içine alır)
        var cx = full.width / 2f; var cy = full.height / 2f
        var half = min(full.width, full.height) / 2f
        if (face != null) {
            cx = face.first.x; cy = face.first.y - face.second * 0.25f
            half = min(face.second * 2.7f, min(full.width, full.height) / 2f)
        }
        val left = (cx - half).coerceIn(0f, full.width - 2 * half)
        val top = (cy - half).coerceIn(0f, full.height - 2 * half)
        val crop = Bitmap.createBitmap(full, left.toInt(), top.toInt(), (2 * half).toInt().coerceAtMost(full.width), (2 * half).toInt().coerceAtMost(full.height))
        val square = Bitmap.createScaledBitmap(crop, SIZE, SIZE, true).copy(Bitmap.Config.ARGB_8888, true)
        save(context, PHOTO, square)
        val cartoon = cartoonize(square)
        save(context, CARTOON, cartoon)

        val out = LinkedHashMap<String, Int>()
        val notes = ArrayList<String>()
        if (face != null) {
            val (mid, eye) = face
            fun px(x: Float, y: Float, r: Float): Int = median(full, x, y, max(2f, r))
            val skin = px(mid.x, mid.y + eye * 0.55f, eye * 0.16f)
            val skinIdx = nearest(skin, AvatarPage.SKIN_C, 6)
            out["av.ten"] = skinIdx; notes.add("ten: " + AvatarPage.SKIN[skinIdx])
            val hair = px(mid.x, mid.y - eye * 1.45f, eye * 0.18f)
            val bald = colorDist(hair, skin) < 70 || lum(hair) > lum(skin) + 40 && lum(hair) > 215
            if (bald) { out["av.sac"] = 0; notes.add("saç: bulunamadı (saçsız seçildi)") }
            else {
                val hi = nearest(hair, AvatarPage.HAIRC_C, 7)
                out["av.sacr"] = hi; notes.add("saç rengi: " + AvatarPage.HAIRC[hi])
                if (current("av.sac") == 0) out["av.sac"] = 1
            }
            val eyeL = px(mid.x - eye * 0.5f, mid.y, eye * 0.05f); val eyeR = px(mid.x + eye * 0.5f, mid.y, eye * 0.05f)
            val ec = nearest(avg(eyeL, eyeR), AvatarPage.EYEC_C, 5)
            out["av.gozr"] = ec; notes.add("göz rengi: " + AvatarPage.EYEC[ec])
            val chin = px(mid.x, mid.y + eye * 1.7f, eye * 0.16f)
            val beard = lum(chin) < lum(skin) * 0.62f
            out["av.sakal"] = if (beard) 2 else 0; notes.add(if (beard) "sakal: var" else "sakal: yok")
        }
        return Result(face != null, out, notes)
    }

    // --- Yüz algılama ---
    private fun detect(full: Bitmap): Pair<PointF, Float>? {
        val k = min(1f, 640f / max(full.width, full.height))
        var w = (full.width * k).toInt(); if (w % 2 == 1) w--
        val h = (full.height * k).toInt()
        val small = Bitmap.createScaledBitmap(full, w, h, true).copy(Bitmap.Config.RGB_565, true)
        val faces = arrayOfNulls<FaceDetector.Face>(3)
        val n = runCatching { FaceDetector(w, h, 3).findFaces(small, faces) }.getOrDefault(0)
        var best: FaceDetector.Face? = null
        for (i in 0 until n) { val f = faces[i] ?: continue; if (best == null || f.eyesDistance() > best.eyesDistance()) best = f }
        val f = best ?: return null
        if (f.confidence() < 0.3f) return null
        val mid = PointF(); f.getMidPoint(mid)
        return PointF(mid.x / k, mid.y / k) to f.eyesDistance() / k
    }

    // --- Renk yardımcıları ---
    private fun lum(c: Int) = 0.299f * ((c shr 16) and 255) + 0.587f * ((c shr 8) and 255) + 0.114f * (c and 255)
    private fun colorDist(a: Int, b: Int): Float {
        val dr = ((a shr 16) and 255) - ((b shr 16) and 255); val dg = ((a shr 8) and 255) - ((b shr 8) and 255); val db = (a and 255) - (b and 255)
        return sqrt((dr * dr * 2 + dg * dg * 4 + db * db * 3).toFloat() / 3f)
    }
    private fun avg(a: Int, b: Int) = (0xFF shl 24) or ((((a shr 16) and 255) + ((b shr 16) and 255)) / 2 shl 16) or ((((a shr 8) and 255) + ((b shr 8) and 255)) / 2 shl 8) or (((a and 255) + (b and 255)) / 2)
    private fun nearest(c: Int, pal: IntArray, count: Int): Int = (0 until count).minByOrNull { colorDist(c, pal[it]) } ?: 0
    private fun median(bmp: Bitmap, x: Float, y: Float, r: Float): Int {
        val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
        val step = max(1, (r / 3).toInt())
        var yy = (y - r).toInt()
        while (yy <= (y + r).toInt()) {
            var xx = (x - r).toInt()
            while (xx <= (x + r).toInt()) {
                if (xx in 0 until bmp.width && yy in 0 until bmp.height) { val c = bmp.getPixel(xx, yy); rs.add((c shr 16) and 255); gs.add((c shr 8) and 255); bs.add(c and 255) }
                xx += step
            }
            yy += step
        }
        if (rs.isEmpty()) return 0xFF808080.toInt()
        rs.sort(); gs.sort(); bs.sort()
        return (0xFF shl 24) or (rs[rs.size / 2] shl 16) or (gs[gs.size / 2] shl 8) or bs[bs.size / 2]
    }

    // --- Çizgi film filtresi: kenar koruyan yumuşatma + renk kademeleri + kontur çizgileri ---
    private fun cartoonize(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        var px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        px = bilateral(px, w, h, 3, 3.0f, 26f)
        px = bilateral(px, w, h, 2, 2.0f, 20f)
        // Kontur: yumuşatılmış parlaklık üzerinde Sobel
        val l = FloatArray(w * h) { lum(px[it]) / 255f }
        val edge = FloatArray(w * h)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val gx = -l[i - w - 1] - 2 * l[i - 1] - l[i + w - 1] + l[i - w + 1] + 2 * l[i + 1] + l[i + w + 1]
            val gy = -l[i - w - 1] - 2 * l[i - w] - l[i - w + 1] + l[i + w - 1] + 2 * l[i + w] + l[i + w + 1]
            edge[i] = sqrt(gx * gx + gy * gy)
        }
        val out = IntArray(w * h)
        val levels = 9f
        for (i in px.indices) {
            val c = px[i]
            var r = ((c shr 16) and 255) / 255f; var g = ((c shr 8) and 255) / 255f; var b = (c and 255) / 255f
            val v = max(r, max(g, b)).coerceAtLeast(0.02f)
            val f = v * levels
            val base = kotlin.math.floor(f); val fr = f - base
            val t = ((fr - 0.35f) / 0.3f).coerceIn(0f, 1f); val s = t * t * (3 - 2 * t)
            val nv = (base + s) / levels
            val k = nv / v
            val gray = 0.299f * r + 0.587f * g + 0.114f * b
            r = (gray + (r - gray) * 1.22f) * k; g = (gray + (g - gray) * 1.22f) * k; b = (gray + (b - gray) * 1.22f) * k
            val line = ((edge[i] - 0.16f) / 0.22f).coerceIn(0f, 1f)
            val dark = 1f - 0.82f * line
            out[i] = (0xFF shl 24) or ((r * dark * 255f).toInt().coerceIn(0, 255) shl 16) or ((g * dark * 255f).toInt().coerceIn(0, 255) shl 8) or (b * dark * 255f).toInt().coerceIn(0, 255)
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun bilateral(src: IntArray, w: Int, h: Int, radius: Int, sigmaS: Float, sigmaR: Float): IntArray {
        val range = FloatArray(256) { exp(-(it * it) / (2f * sigmaR * sigmaR)) }
        val size = radius * 2 + 1
        val spatial = FloatArray(size * size)
        for (dy in -radius..radius) for (dx in -radius..radius) spatial[(dy + radius) * size + dx + radius] = exp(-(dx * dx + dy * dy) / (2f * sigmaS * sigmaS))
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val c0 = src[y * w + x]
            val r0 = (c0 shr 16) and 255; val g0 = (c0 shr 8) and 255; val b0 = c0 and 255
            var sr = 0f; var sg = 0f; var sb = 0f; var sw = 0f
            for (dy in -radius..radius) {
                val yy = (y + dy).coerceIn(0, h - 1)
                for (dx in -radius..radius) {
                    val c = src[yy * w + (x + dx).coerceIn(0, w - 1)]
                    val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                    val d = (abs(r - r0) + abs(g - g0) + abs(b - b0)) / 3
                    val wt = spatial[(dy + radius) * size + dx + radius] * range[d]
                    sr += r * wt; sg += g * wt; sb += b * wt; sw += wt
                }
            }
            out[y * w + x] = (0xFF shl 24) or ((sr / sw).toInt() shl 16) or ((sg / sw).toInt() shl 8) or (sb / sw).toInt()
        }
        return out
    }

    private fun save(context: Context, name: String, bmp: Bitmap) {
        file(context, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
