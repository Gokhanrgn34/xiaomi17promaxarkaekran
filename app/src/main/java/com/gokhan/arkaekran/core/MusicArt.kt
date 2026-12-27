package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()

/** Kullanıcının verdiği 20 görsel; her biri bozulmadan arka plan olur, üstüne müziğe duyarlı animasyon biner. */
val MUSIC_ART = listOf("Galaksi plak", "Neon nabız", "İpek dalgalar", "Sentezleyici", "Su altı hoparlör", "Gitar",
    "Davul seti", "Neon yağmur", "Halka spektrum", "Boya sıçraması", "Neon şelale", "Ses kasırgası", "Kaset", "Aslan kükremesi",
    "Mikrofon", "Robot eller", "Mor ipek", "Renkli ekolayzer", "DJ masası", "Boombox")

internal fun drawMusicArt(p: Painter, env: Env, idx: Int, vw: Float, vh: Float, inset: Float, s: FloatArray, pk: FloatArray, bass: Float, t: Float) {
    val iw = 1280f; val ih = 720f
    val sc = max(vw / iw, vh / ih)
    val ox = (vw - iw * sc) / 2; val oy = (vh - ih * sc) / 2
    val U = iw * sc; val V = ih * sc
    fun X(u: Float) = ox + u * U
    fun Y(v: Float) = oy + v * V
    fun b(i: Int) = s[i.mod(32)]
    val mid = (s[8] + s[9] + s[10] + s[11] + s[12]) / 5
    val hi = (s[20] + s[22] + s[24] + s[26]) / 4
    val lw = max(2f, V / 240f)

    fun glow(x1: Float, y1: Float, x2: Float, y2: Float, c: Int, w: Float, a: Float = 1f) {
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.18f * a), w * 3f)
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.85f * a), w)
    }
    fun dot(u: Float, v: Float, r: Float, c: Int, a: Float) {
        p.circle(X(u), Y(v), r * 2.4f, Col.alpha(c, 0.12f * a))
        p.circle(X(u), Y(v), r * 1.4f, Col.alpha(c, 0.3f * a))
        p.circle(X(u), Y(v), r, Col.alpha(Col.WHITE, 0.9f * a))
    }
    /** (u,v) merkezli, yarıçapı yükseklik oranında r olan, [ry] ile basık, [rot] ile döndürülmüş halka. */
    fun ellipse(u: Float, v: Float, r: Float, c: Int, a: Float, ry: Float = 1f, rot: Float = 0f, w: Float = lw) {
        if (a <= 0.01f) return
        val cr = cos(rot); val sr = sin(rot)
        var px = 0f; var py = 0f
        for (i in 0..40) {
            val an = i * TAU / 40
            val ex = cos(an) * r * V; val ey = sin(an) * r * V * ry
            val x = X(u) + ex * cr - ey * sr; val y = Y(v) + ex * sr + ey * cr
            if (i > 0) glow(px, py, x, y, c, w, a)
            px = x; py = y
        }
    }
    fun ripples(u: Float, v: Float, r0: Float, r1: Float, n: Int, hue: Float, ry: Float = 1f, rot: Float = 0f, speed: Float = 0.45f) {
        for (i in 0 until n) {
            val k = (t * speed + i.toFloat() / n) % 1f
            ellipse(u, v, r0 + (r1 - r0) * k, hsv(hue + i * 0.07f), (1 - k) * (0.5f + bass), ry, rot, lw * (1f + (1 - k)))
        }
    }
    fun pulse(u: Float, v: Float, r: Float, hue: Float, ry: Float = 1f, rot: Float = 0f) {
        ellipse(u, v, r * (1f + bass * 0.18f), hsv(hue), 0.5f + bass * 0.5f, ry, rot, lw * 1.5f)
        p.circle(X(u), Y(v), r * V * 0.5f * (1f + bass * 0.5f), Col.alpha(hsv(hue + 0.08f), 0.05f + bass * 0.18f))
    }
    fun eq(u0: Float, u1: Float, vBase: Float, hMax: Float, n: Int, h0: Float, h1: Float, band0: Int = 0, up: Boolean = true, a: Float = 0.5f) {
        val step = (u1 - u0) / n
        for (i in 0 until n) {
            val bi = (band0 + i * 31 / n).mod(32)
            val vv = s[bi]
            val h = (0.04f + vv) * hMax * V
            val x = X(u0 + i * step)
            val col = hsv(h0 + (h1 - h0) * i / n.toFloat())
            val y0 = Y(vBase)
            val top = if (up) y0 - h else y0
            p.rect(x, top, step * U * 0.62f, h, Col.alpha(col, a * (0.5f + vv)), 3f)
            val capY = if (up) y0 - (0.04f + pk[bi]) * hMax * V - 6 else y0 + (0.04f + pk[bi]) * hMax * V
            p.rect(x, capY, step * U * 0.62f, 4f, Col.alpha(Col.WHITE, 0.8f), 2f)
        }
    }
    fun drops(u0: Float, u1: Float, v0: Float, v1: Float, n: Int, hue0: Float, hue1: Float, len: Float = 0.09f, speed: Float = 0.5f) {
        for (i in 0 until n) {
            val sp = speed * (0.6f + noise(i, 7))
            val k = (t * sp + noise(i, 3)) % 1f
            val u = u0 + (u1 - u0) * noise(i, 1)
            val v = v0 + (v1 - v0) * k
            val col = hsv(hue0 + (hue1 - hue0) * noise(i, 2))
            val a = sin(k * PI.toFloat()) * (0.5f + hi + bass * 0.5f)
            glow(X(u), Y(v - len * (0.5f + b(i) )), X(u), Y(v), col, lw * 1.2f, a.coerceIn(0f, 1f))
            p.circle(X(u), Y(v), lw * 1.5f, Col.alpha(Col.WHITE, a.coerceIn(0f, 1f)))
        }
    }
    fun sparks(u0: Float, u1: Float, v0: Float, v1: Float, n: Int, hue: Float = 0.6f) {
        for (i in 0 until n) {
            val tw = (sin(t * (1.5f + noise(i, 4) * 3) + i * 1.9f) + 1) / 2
            val x = u0 + (u1 - u0) * noise(i, 11) + sin(t * 0.4f + i) * 0.01f
            val y = v0 + (v1 - v0) * noise(i, 12) - ((t * 0.01f * (1 + noise(i, 5))) % 0.05f)
            dot(x, y, lw * (0.7f + tw * 1.3f), hsv(hue + noise(i, 6) * 0.4f), tw * (0.5f + hi + bass * 0.5f))
        }
    }
    fun notes(u0: Float, u1: Float, vBase: Float, n: Int, rise: Float = 0.3f) {
        for (i in 0 until n) {
            val k = (t * 0.18f + i.toFloat() / n) % 1f
            val x = X(u0 + (u1 - u0) * noise(i, 20) + sin(t * 1.3f + i * 2) * 0.012f)
            val y = Y(vBase - k * rise)
            p.text(if (i % 3 == 0) "♫" else "♪", x, y, V * 0.07f, Col.alpha(hsv(noise(i, 21) + t * 0.03f), sin(k * PI.toFloat()) * 0.85f))
        }
    }
    fun sweep(hue: Float, a: Float = 0.07f, width: Float = 0.12f, speed: Float = 0.11f, u0: Float = 0f, u1: Float = 1f) {
        val k = (t * speed) % 1.4f - 0.2f
        val cxu = u0 + (u1 - u0) * k
        for (i in 0 until 6) { val ww = width * U * (1 - i * 0.16f); p.rect(X(cxu) - ww / 2, 0f, ww, vh, Col.alpha(hsv(hue), a * 0.22f * (0.4f + hi)), 0f) }
    }
    fun spokes(u: Float, v: Float, r: Float, dir: Float, n: Int = 6, hue: Float = 0.55f) {
        val a0 = t * 2.2f * dir + bass
        for (i in 0 until n) {
            val an = a0 + i * TAU / n
            glow(X(u) + cos(an) * r * V * 0.3f, Y(v) + sin(an) * r * V * 0.3f, X(u) + cos(an) * r * V, Y(v) + sin(an) * r * V, hsv(hue + i * 0.03f), lw, 0.8f)
        }
    }
    fun wave(v: Float, u0: Float, u1: Float, amp: Float, hue: Float, speed: Float = 6f, freq: Float = 24f) {
        var px = 0f; var py = 0f
        for (i in 0..80) {
            val k = i / 80f
            val e = sin(k * PI.toFloat())
            val y = Y(v) + sin(k * freq + t * speed) * amp * V * e * (0.2f + b(i * 31 / 80)) + sin(k * freq * 2.1f - t * speed * 1.3f) * amp * V * 0.3f * e * mid
            val x = X(u0 + (u1 - u0) * k)
            if (i > 0) glow(px, py, x, y, hsv(hue + k * 0.25f), lw, 0.8f)
            px = x; py = y
        }
    }
    fun flare(u: Float, v: Float, r: Float, hue: Float, a: Float) {
        for (i in 3 downTo 0) p.circle(X(u), Y(v), r * V * (0.3f + i * 0.35f), Col.alpha(hsv(hue), min(a, 1.2f) * 0.018f * (4 - i)))
    }

    p.save()
    p.scale(1f + bass * 0.022f, 1f + bass * 0.022f, vw / 2, vh / 2)
    p.media("art:$idx", 0f, 0f, vw, vh, true)
    p.rect(0f, 0f, vw, vh, Col.alpha(hsv(idx / 20f + t * 0.02f), bass * 0.05f))

    when (idx) {
        0 -> { // Galaksi plak
            val rot = -0.2f
            ripples(0.52f, 0.5f, 0.1f, 0.5f, 4, 0.72f, 0.38f, rot)
            pulse(0.52f, 0.5f, 0.12f, 0.8f, 0.38f, rot)
            for (i in 0 until 72) {
                val an = i * TAU / 72 + t * 0.35f
                val rr = 0.46f
                val ex = cos(an) * rr * V; val ey = sin(an) * rr * V * 0.38f
                val x = X(0.52f) + ex * cos(rot) - ey * sin(rot); val y = Y(0.5f) + ex * sin(rot) + ey * cos(rot)
                val vv = b(i * 31 / 72)
                glow(x, y, x + cos(an) * V * 0.03f * (1 + vv * 3), y + sin(an) * V * 0.012f * (1 + vv * 3) - V * 0.05f * vv, hsv(i / 72f + t * 0.05f), lw, 0.7f)
            }
            sparks(0.05f, 0.95f, 0.05f, 0.95f, 24, 0.7f)
        }
        1 -> { // Neon nabız
            wave(0.5f, 0.06f, 0.94f, 0.03f, 0.5f, 8f, 40f)
            sweep(0.55f, 0.08f, 0.1f, 0.16f)
            notes(0.2f, 0.85f, 0.5f, 7, 0.4f)
            for (i in 0 until 6) { val k = (t * 0.7f + i / 6f) % 1f; ellipse(0.5f, 0.97f, 0.05f + k * 0.4f, hsv(0.85f), (1 - k) * 0.7f, 0.15f) }
            sparks(0.1f, 0.9f, 0.1f, 0.9f, 14, 0.5f)
        }
        2, 16 -> { // İpek dalgalar
            val h0 = if (idx == 2) 0.9f else 0.78f
            for (i in 0 until 3) { val a = t * (0.35f + i * 0.2f); flare(0.5f + sin(a + i * 2) * 0.35f, 0.45f + cos(a * 1.3f + i) * 0.12f, 0.2f + b(i * 8) * 0.2f, h0 + i * 0.12f, 0.8f + bass) }
            for (m in 0 until 3) {
                var px = 0f; var py = 0f
                for (i in 0..70) {
                    val k = i / 70f
                    val ph = k * 9 - t * (0.9f + m * 0.3f)
                    val v = 0.48f + sin(ph) * 0.17f * (0.4f + b(i * 31 / 70)) + sin(ph * 0.5f + m) * 0.06f
                    if (i > 0) glow(px, py, X(k), Y(v), hsv(h0 + m * 0.12f + k * 0.15f), lw, 0.45f)
                    px = X(k); py = Y(v)
                }
            }
            sweep(h0, 0.06f, 0.2f, 0.1f)
            sparks(0.02f, 0.98f, 0.1f, 0.9f, 34, h0)
        }
        3 -> { // Sentezleyici klavye
            for (i in 0 until 16) {
                val k = i / 15f
                val vv = b(i * 2)
                val u = 0.3f + k * 0.5f; val v = 0.58f - k * 0.34f
                glow(X(u), Y(v), X(u), Y(v) - vv * V * 0.12f, hsv(k * 0.8f + t * 0.05f), lw * 1.6f, 0.9f)
                p.circle(X(u), Y(v), V * 0.012f * (0.5f + vv * 2), Col.alpha(hsv(k * 0.8f), 0.55f * vv + 0.1f))
            }
            eq(0.3f, 0.48f, 0.2f, 0.12f, 10, 0.5f, 0.9f, 0)
            ripples(0.87f, 0.6f, 0.02f, 0.09f, 2, 0.5f, 0.3f)
            notes(0.1f, 0.9f, 0.4f, 6, 0.25f)
            sparks(0.05f, 0.95f, 0.05f, 0.8f, 16, 0.6f)
        }
        4 -> { // Su altı hoparlör
            ripples(0.5f, 0.76f, 0.06f, 0.5f, 5, 0.52f, 0.24f)
            pulse(0.53f, 0.5f, 0.17f, 0.55f)
            for (i in 0 until 26) {
                val k = (t * (0.05f + noise(i, 1) * 0.1f) + noise(i, 2)) % 1f
                val x = 0.1f + noise(i, 3) * 0.8f + sin(t + i) * 0.01f
                p.circle(X(x), Y(0.95f - k * 0.95f), V * (0.006f + noise(i, 4) * 0.01f), Col.alpha(Col.WHITE, 0.55f), lw * 0.8f)
            }
            sweep(0.55f, 0.05f, 0.25f, 0.08f)
            sparks(0.1f, 0.9f, 0.1f, 0.8f, 12, 0.5f)
        }
        5 -> { // Gitar
            for (n in 0 until 6) {
                val x = 0.485f + n * 0.006f
                val k = (t * (0.4f + n * 0.05f) + n * 0.17f) % 1f
                glow(X(x), Y(0.55f - k * 0.45f), X(x), Y(0.55f - k * 0.45f - 0.06f), hsv(0.1f + n * 0.1f), lw, (1 - k))
            }
            ripples(0.5f, 0.75f, 0.1f, 0.5f, 3, 0.7f)
            wave(0.55f, 0.03f, 0.4f, 0.05f, 0.75f, 7f, 30f)
            wave(0.55f, 0.6f, 0.97f, 0.05f, 0.1f, 7f, 30f)
            notes(0.1f, 0.9f, 0.7f, 9, 0.5f)
            pulse(0.5f, 0.75f, 0.12f, 0.55f)
            sparks(0.05f, 0.95f, 0.1f, 0.9f, 20, 0.55f)
        }
        6 -> { // Davul seti
            val toms = arrayOf(floatArrayOf(0.44f, 0.43f, 0.07f), floatArrayOf(0.56f, 0.43f, 0.07f), floatArrayOf(0.32f, 0.54f, 0.09f), floatArrayOf(0.67f, 0.54f, 0.09f), floatArrayOf(0.49f, 0.7f, 0.14f))
            for ((i, d) in toms.withIndex()) {
                val a = b(i * 6)
                ellipse(d[0], d[1], d[2] * (1 + a * 0.3f), hsv(0.55f + i * 0.12f), 0.3f + a, 0.8f, 0f, lw * 1.4f)
                p.circle(X(d[0]), Y(d[1]), d[2] * V * 0.7f, Col.alpha(hsv(0.55f + i * 0.12f), a * 0.22f))
            }
            val cym = arrayOf(floatArrayOf(0.17f, 0.28f), floatArrayOf(0.36f, 0.21f), floatArrayOf(0.6f, 0.2f), floatArrayOf(0.74f, 0.3f))
            for ((i, c) in cym.withIndex()) {
                val a = max(b(20 + i * 3), hi)
                ellipse(c[0], c[1], 0.07f + a * 0.05f, Col.YELLOW, 0.3f + a, 0.25f)
                for (j in 0 until 5) glow(X(c[0] + (j - 2) * 0.014f), Y(c[1] - 0.01f), X(c[0] + (j - 2) * 0.014f), Y(c[1] - 0.02f - a * 0.12f * (0.5f + noise(j, i))), hsv(0.12f + i * 0.2f), lw, 0.9f)
            }
            ripples(0.5f, 0.9f, 0.05f, 0.4f, 2, 0.65f, 0.2f)
            sparks(0.1f, 0.9f, 0.1f, 0.9f, 14, 0.6f)
        }
        7 -> { // Neon yağmur
            drops(0.02f, 0.98f, 0.02f, 0.78f, 40, 0.5f, 0.88f)
            wave(0.5f, 0.02f, 0.98f, 0.035f, 0.6f, 9f, 50f)
            for (i in 0 until 8) {
                val k = (t * 0.6f + noise(i, 9)) % 1f
                ellipse(0.08f + noise(i, 8) * 0.84f, 0.9f, 0.01f + k * 0.12f, hsv(0.5f + noise(i, 2) * 0.4f), (1 - k), 0.25f)
            }
            sparks(0.02f, 0.98f, 0.05f, 0.8f, 20, 0.6f)
        }
        8 -> { // Halka spektrum
            pulse(0.52f, 0.43f, 0.23f, 0.52f)
            ripples(0.52f, 0.43f, 0.2f, 0.5f, 3, 0.55f)
            for (i in 0 until 60) {
                val an = i * TAU / 60 + t * 0.3f
                val vv = b(i * 31 / 60)
                val r0 = 0.285f * V; val r1 = r0 + vv * V * 0.1f
                glow(X(0.52f) + cos(an) * r0, Y(0.43f) + sin(an) * r0, X(0.52f) + cos(an) * r1, Y(0.43f) + sin(an) * r1, hsv(i / 60f + t * 0.06f), lw, 0.8f)
            }
            eq(0.09f, 0.2f, 0.5f, 0.28f, 8, 0.85f, 0.55f, 0)
            eq(0.80f, 0.91f, 0.5f, 0.28f, 8, 0.1f, 0.5f, 16)
            sparks(0.05f, 0.95f, 0.05f, 0.9f, 14, 0.55f)
        }
        9 -> { // Boya sıçraması
            flare(0.5f, 0.5f, 0.35f, t * 0.05f, 0.7f + bass * 2)
            for (i in 0 until 34) {
                val k = (t * (0.28f + noise(i, 1) * 0.3f) + noise(i, 2)) % 1f
                val u = 0.04f + 0.92f * noise(i, 3)
                val col = hsv(u * 0.8f)
                val vx = (noise(i, 4) - 0.5f) * 0.2f
                val v = 0.5f - sin(k * PI.toFloat()) * (0.12f + 0.3f * noise(i, 5) * (0.5f + b(i)))
                val x = u + vx * k
                val a = sin(k * PI.toFloat())
                p.circle(X(x), Y(v), V * (0.008f + noise(i, 6) * 0.012f) * (1 + bass), Col.alpha(col, a * 0.9f))
                p.circle(X(x), Y(v), V * 0.005f, Col.alpha(Col.WHITE, a * 0.8f))
            }
            sweep(0.1f, 0.06f, 0.1f, 0.2f)
            sparks(0.02f, 0.98f, 0.05f, 0.95f, 24, 0.3f)
        }
        10 -> { // Neon şelale
            drops(0.2f, 0.82f, 0.05f, 0.7f, 46, 0.5f, 0.92f, 0.12f, 0.6f)
            eq(0.005f, 0.1f, 0.68f, 0.45f, 6, 0.5f, 0.55f, 0, true, 0.35f)
            eq(0.905f, 0.995f, 0.68f, 0.45f, 6, 0.85f, 0.15f, 16, true, 0.35f)
            ripples(0.5f, 0.83f, 0.04f, 0.4f, 4, 0.6f, 0.2f)
            sparks(0.1f, 0.9f, 0.55f, 0.95f, 16, 0.6f)
        }
        11 -> { // Ses kasırgası
            ripples(0.5f, 0.82f, 0.08f, 0.45f, 4, 0.55f, 0.22f, 0f, 0.5f)
            for (n in 0 until 14) {
                val k = (t * 0.25f + n / 14f) % 1f
                val an = t * 2.5f + n * 0.9f
                val rr = (0.02f + (1 - k) * 0.14f)
                val u = 0.5f + cos(an) * rr; val v = 0.78f - k * 0.62f + sin(an) * rr * 0.25f
                p.text("♪", X(u), Y(v), V * 0.06f, Col.alpha(hsv(n / 14f + t * 0.05f), sin(k * PI.toFloat())))
            }
            pulse(0.5f, 0.38f, 0.12f, 0.8f, 0.4f)
            for (i in 0 until 5) ellipse(0.5f + sin(t * 2 + i) * 0.02f, 0.2f + i * 0.1f, 0.1f + i * 0.015f + b(i * 4) * 0.05f, hsv(0.5f + i * 0.1f), 0.5f, 0.3f)
            sparks(0.2f, 0.8f, 0.05f, 0.9f, 20, 0.7f)
        }
        12 -> { // Kaset
            spokes(0.4f, 0.4f, 0.06f, 1f, 6, 0.1f)
            spokes(0.615f, 0.35f, 0.06f, -1f, 6, 0.1f)
            pulse(0.4f, 0.4f, 0.07f, 0.1f); pulse(0.615f, 0.35f, 0.07f, 0.1f)
            wave(0.48f, 0.03f, 0.28f, 0.05f, 0.55f, 7f, 24f)
            wave(0.3f, 0.7f, 0.98f, 0.06f, 0.1f, 7f, 20f)
            notes(0.05f, 0.95f, 0.8f, 6, 0.3f)
            sparks(0.03f, 0.97f, 0.05f, 0.95f, 16, 0.55f)
        }
        13 -> { // Aslan kükremesi
            for (i in 0 until 4) {
                val k = (t * 0.7f + i / 4f) % 1f
                ellipse(0.55f + k * 0.35f, 0.37f, 0.03f + k * 0.17f, hsv(0.5f + i * 0.1f), (1 - k) * (0.5f + bass), 1.4f, 0f, lw * 1.5f)
            }
            pulse(0.78f, 0.37f, 0.15f, 0.52f, 1.4f)
            wave(0.37f, 0.6f, 0.98f, 0.05f, 0.1f, 9f, 40f)
            flare(0.46f, 0.3f, 0.2f, 0.12f + t * 0.03f, 0.7f * (0.4f + bass * 2))
            sweep(0.1f, 0.05f, 0.12f, 0.13f, 0f, 0.6f)
            sparks(0.03f, 0.97f, 0.05f, 0.95f, 22, 0.1f)
        }
        14 -> { // Mikrofon
            pulse(0.27f, 0.5f, 0.2f, 0.52f, 1.4f)
            pulse(0.73f, 0.5f, 0.2f, 0.85f, 1.4f)
            for (i in 0 until 4) {
                val k = (t * 0.6f + i / 4f) % 1f
                ellipse(0.5f - k * 0.45f, 0.5f, 0.05f + k * 0.15f, hsv(0.52f), (1 - k) * 0.8f, 1.5f)
                ellipse(0.5f + k * 0.45f, 0.5f, 0.05f + k * 0.15f, hsv(0.88f), (1 - k) * 0.8f, 1.5f)
            }
            wave(0.5f, 0.0f, 1f, 0.06f, 0.55f, 9f, 40f)
            notes(0.1f, 0.9f, 0.7f, 8, 0.45f)
            flare(0.5f, 0.3f, 0.12f, 0.55f, 0.5f + bass)
            sparks(0.03f, 0.97f, 0.05f, 0.95f, 24, 0.6f)
        }
        15 -> { // Robot eller
            pulse(0.5f, 0.47f, 0.22f, 0.55f)
            ripples(0.5f, 0.47f, 0.2f, 0.5f, 3, 0.6f)
            for (i in 0 until 72) {
                val an = i * TAU / 72 + t * 0.25f
                val vv = b(i * 31 / 72)
                val r0 = 0.32f * V; val r1 = r0 + vv * V * 0.12f
                glow(X(0.5f) + cos(an) * r0, Y(0.47f) + sin(an) * r0, X(0.5f) + cos(an) * r1, Y(0.47f) + sin(an) * r1, hsv(0.5f + 0.2f * sin(an)), lw, 0.8f)
            }
            wave(0.5f, 0.0f, 1f, 0.05f, 0.55f, 8f, 50f)
            dot(0.33f, 0.55f, lw * 1.5f, hsv(0.5f), 0.6f + bass * 0.4f); dot(0.67f, 0.55f, lw * 1.5f, hsv(0.5f), 0.6f + bass * 0.4f)
            notes(0.15f, 0.85f, 0.6f, 6, 0.4f)
            sparks(0.05f, 0.95f, 0.05f, 0.95f, 18, 0.55f)
        }
        17 -> { // Renkli ekolayzer
            eq(0.06f, 0.94f, 0.9f, 0.7f, 34, 0.55f, 0.15f, 0, true, 0.22f)
            ripples(0.15f, 0.42f, 0.02f, 0.1f, 2, 0.55f, 0.4f)
            ripples(0.72f, 0.5f, 0.02f, 0.1f, 2, 0.1f, 0.4f)
            wave(0.5f, 0.05f, 0.95f, 0.04f, 0.8f, 7f, 36f)
            sweep(0.85f, 0.06f, 0.1f, 0.12f)
            sparks(0.05f, 0.95f, 0.05f, 0.9f, 18, 0.6f)
        }
        18 -> { // DJ masası
            eq(0.06f, 0.82f, 0.38f, 0.3f, 24, 0.7f, 0.5f, 0, true, 0.3f)
            spokes(0.4f, 0.66f, 0.07f, 1f, 4, 0.5f)
            spokes(0.7f, 0.47f, 0.06f, -1f, 4, 0.5f)
            pulse(0.77f, 0.17f, 0.04f, 0.5f)
            wave(0.45f, 0.0f, 0.4f, 0.04f, 0.75f, 8f, 30f)
            sweep(0.55f, 0.05f, 0.1f, 0.14f)
            sparks(0.05f, 0.95f, 0.05f, 0.95f, 16, 0.6f)
        }
        19 -> { // Boombox
            pulse(0.365f, 0.43f, 0.13f, 0.55f); pulse(0.615f, 0.43f, 0.13f, 0.9f)
            ripples(0.365f, 0.43f, 0.1f, 0.35f, 2, 0.55f, 1.2f)
            ripples(0.615f, 0.43f, 0.1f, 0.35f, 2, 0.9f, 1.2f)
            eq(0.02f, 0.25f, 0.57f, 0.4f, 14, 0.8f, 0.5f, 0, true, 0.35f)
            eq(0.75f, 0.98f, 0.57f, 0.4f, 14, 0.5f, 0.85f, 16, true, 0.35f)
            notes(0.1f, 0.9f, 0.4f, 6, 0.3f)
            sparks(0.05f, 0.95f, 0.05f, 0.95f, 14, 0.8f)
        }
    }
    p.restore()
}
