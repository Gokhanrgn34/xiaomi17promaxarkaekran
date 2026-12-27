package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Kullanıcının verdiği 20 görsel. Görselin kendisi ızgara bozulmasıyla (dalga, nabız, dönüş, uzama) müziğe göre hareket eder; üstüne çizim eklenmez. */
val MUSIC_ART = listOf("Galaksi plak", "Neon nabız", "İpek dalgalar", "Sentezleyici", "Su altı hoparlör", "Gitar",
    "Davul seti", "Neon yağmur", "Halka spektrum", "Boya sıçraması", "Neon şelale", "Ses kasırgası", "Kaset", "Aslan kükremesi",
    "Mikrofon", "Robot eller", "Mor ipek", "Renkli ekolayzer", "DJ masası", "Boombox")

private const val COLS = 48
private const val ROWS = 27
private const val ASPECT = 1280f / 720f
private val grid = FloatArray((COLS + 1) * (ROWS + 1) * 2)

internal fun drawMusicArt(p: Painter, env: Env, idx: Int, vw: Float, vh: Float, inset: Float, s: FloatArray, pk: FloatArray, bass: Float, t: Float) {
    val iw = 1280f; val ih = 720f
    val sc = max(vw / iw, vh / ih) * (1.07f + bass * 0.025f)
    val U = iw * sc; val V = ih * sc
    val ox = (vw - U) / 2; val oy = (vh - V) / 2
    fun b(i: Int) = s[i.mod(32)]
    val mid = (s[8] + s[9] + s[10] + s[11] + s[12]) / 5
    val hi = (s[20] + s[22] + s[24] + s[26]) / 4
    var dx = 0f; var dy = 0f // görsel yüksekliği biriminde kayma
    fun g(d: Float, r: Float): Float { val q = d / r; return exp(-q * q) }
    fun dist(u: Float, v: Float, cu: Float, cv: Float, ry: Float = 1f): Float { val a = (u - cu) * ASPECT; val c = (v - cv) / ry; return sqrt(a * a + c * c) }
    /** Merkezden dışa şişirir (bas vuruşunda büyür). */
    fun swell(u: Float, v: Float, cu: Float, cv: Float, r: Float, amt: Float, ry: Float = 1f) {
        val f = g(dist(u, v, cu, cv, ry), r) * amt
        dx += (u - cu) * ASPECT * f; dy += (v - cv) * f
    }
    /** Merkezden dışa yayılan dalga halkaları. */
    fun ripple(u: Float, v: Float, cu: Float, cv: Float, r: Float, amt: Float, k: Float, speed: Float, ry: Float = 1f) {
        val d = dist(u, v, cu, cv, ry)
        val f = sin(d * k - t * speed) * amt * g(d, r)
        val ux = (u - cu) * ASPECT; val uy = (v - cv) / ry
        val l = max(0.0001f, sqrt(ux * ux + uy * uy))
        dx += ux / l * f; dy += uy / l * f * ry
    }
    /** Merkez etrafında döndürür; yarıçap içinde görsel döner. */
    fun twist(u: Float, v: Float, cu: Float, cv: Float, r: Float, ang: Float, ry: Float = 1f) {
        val a = ang * g(dist(u, v, cu, cv, ry), r)
        val px = (u - cu) * ASPECT; val py = v - cv
        val nx = px * cos(a) - py * sin(a); val ny = px * sin(a) + py * cos(a)
        dx += nx - px; dy += ny - py
    }
    /** Dikey uzama: [base] çizgisinden uzaklaştıkça sütunun ses seviyesine göre büyür (çubuklar yükselir). */
    fun stretch(u: Float, v: Float, u0: Float, u1: Float, base: Float, amt: Float, band0: Int = 0, upOnly: Boolean = true, vFade: Float = 0.5f) {
        if (u < u0 || u > u1) return
        val k = (u - u0) / (u1 - u0)
        val edge = sin(k * PI.toFloat()).coerceIn(0f, 1f).let { if (it > 0.3f) 1f else it / 0.3f }
        val off = v - base
        if (upOnly && off > 0) return
        val f = g(off, vFade)
        val lvl = (b(band0 + (k * 31).toInt()) + b(band0 + (k * 31).toInt() + 1)) / 2
        dy += off * amt * lvl * edge * f
    }
    fun wave(u: Float, v: Float, vc: Float, vw: Float, amp: Float, k: Float, speed: Float, phaseV: Float = 0f) {
        dy += sin(u * k - t * speed + v * phaseV) * amp * g(v - vc, vw)
    }
    fun wobble(u: Float, v: Float, amp: Float, k: Float, speed: Float) {
        dx += sin(v * k + t * speed) * amp / ASPECT * 0.5f
        dy += sin(u * k * 0.7f - t * speed * 0.8f) * amp
    }

    val full = 100f
    for (j in 0..ROWS) for (i in 0..COLS) {
        val u = i / COLS.toFloat(); val v = j / ROWS.toFloat()
        dx = 0f; dy = 0f
        when (idx) {
            0 -> { twist(u, v, 0.52f, 0.5f, 0.3f, sin(t * 0.6f) * 0.12f + bass * 0.1f, 0.45f); ripple(u, v, 0.52f, 0.5f, 0.5f, 0.004f + bass * 0.012f, 18f, 3f, 0.45f); wobble(u, v, 0.002f, 9f, 1f) }
            1 -> { stretch(u, v, 0.08f, 0.92f, 0.5f, 0.35f, 0, true, 0.5f); stretch(u, 1f - v, 0.08f, 0.92f, 0.5f, 0.35f, 0, true, 0.5f); wave(u, v, 0.5f, 0.5f, 0.004f + mid * 0.01f, 30f, 6f) }
            2, 16 -> { wave(u, v, 0.5f, 0.45f, 0.02f + mid * 0.05f, 7f, 1.3f, 3f); wave(u, v, 0.5f, 0.3f, 0.01f + hi * 0.03f, 13f, -2f, 5f); dx += sin(v * 6 + t) * 0.004f }
            3 -> { stretch(u, v, 0.28f, 0.62f, 0.27f, 0.5f, 0, true, 0.15f); wave(u, v, 0.45f, 0.4f, 0.006f + bass * 0.014f, 14f, 5f, 2f); swell(u, v, 0.58f, 0.42f, 0.3f, bass * 0.05f) }
            4 -> { swell(u, v, 0.53f, 0.5f, 0.2f, bass * 0.12f); ripple(u, v, 0.5f, 0.78f, 0.5f, 0.012f + bass * 0.012f, 22f, 3.5f, 0.28f); wobble(u, v, 0.004f + mid * 0.004f, 24f, 1.8f) }
            5 -> { wave(u, v, 0.55f, 0.18f, 0.015f + mid * 0.05f, 14f, 5f); swell(u, v, 0.5f, 0.75f, 0.2f, bass * 0.08f); dx += sin(v * 30 + t * 14) * g(u - 0.5f, 0.05f) * (0.001f + mid * 0.003f); wobble(u, v, 0.002f, 12f, 2f) }
            6 -> { swell(u, v, 0.5f, 0.55f, 0.25f, bass * 0.1f); stretch(u, v, 0.1f, 0.8f, 0.3f, 0.5f, 16, true, 0.2f); ripple(u, v, 0.5f, 0.9f, 0.5f, 0.008f + bass * 0.01f, 18f, 3f, 0.25f) }
            7 -> { dy += sin(v * 45 - t * 9 + u * 60) * 0.004f * (1 - g(v - 0.9f, 0.1f)) * (0.5f + hi); stretch(u, v, 0.05f, 0.95f, 0.5f, 0.3f, 0, true, 0.1f); stretch(u, 1f - v, 0.05f, 0.95f, 0.5f, 0.3f, 0, true, 0.1f); ripple(u, v, 0.5f, 0.9f, 0.6f, 0.008f + bass * 0.012f, 26f, 4f, 0.2f) }
            8 -> { swell(u, v, 0.52f, 0.43f, 0.3f, bass * 0.1f); stretch(u, v, 0.06f, 0.22f, 0.52f, 0.5f, 0, true, 0.3f); stretch(u, v, 0.78f, 0.94f, 0.52f, 0.5f, 16, true, 0.3f); twist(u, v, 0.52f, 0.43f, 0.35f, sin(t * 0.7f) * 0.06f); wobble(u, v, 0.0025f, 10f, 1.5f) }
            9 -> { wobble(u, v, 0.012f + bass * 0.02f, 9f, 2.2f); wave(u, v, 0.5f, 0.25f, 0.02f + mid * 0.05f, 10f, 3f, 4f); swell(u, v, 0.5f, 0.5f, 0.35f, bass * 0.07f, 0.6f) }
            10 -> { dy += sin(v * 40 - t * 10 + u * 90) * 0.005f * g(v - 0.35f, 0.4f) * (0.6f + mid); stretch(u, v, 0.0f, 0.1f, 0.7f, 0.5f, 0, true, 0.5f); stretch(u, v, 0.9f, 1f, 0.7f, 0.5f, 16, true, 0.5f); ripple(u, v, 0.5f, 0.84f, 0.5f, 0.01f + bass * 0.012f, 24f, 4f, 0.25f) }
            11 -> { twist(u, v, 0.5f, 0.4f, 0.22f, sin(t * 0.8f) * 0.12f + bass * 0.12f, 1.4f); ripple(u, v, 0.5f, 0.82f, 0.5f, 0.01f + bass * 0.012f, 22f, 4f, 0.25f); swell(u, v, 0.5f, 0.4f, 0.2f, bass * 0.07f, 1.4f); wobble(u, v, 0.003f, 11f, 2f) }
            12 -> { twist(u, v, 0.4f, 0.4f, 0.05f, sin(t * 3f) * 0.5f + bass * 0.3f); twist(u, v, 0.615f, 0.35f, 0.05f, -sin(t * 3f) * 0.5f - bass * 0.3f); wave(u, v, 0.5f, 0.45f, 0.012f + mid * 0.03f, 10f, 5f, 3f); swell(u, v, 0.5f, 0.4f, 0.3f, bass * 0.05f) }
            13 -> { ripple(u, v, 0.55f, 0.37f, 0.45f, 0.012f + bass * 0.03f, 20f, 6f, 0.9f); swell(u, v, 0.78f, 0.37f, 0.14f, bass * 0.12f, 1.4f); swell(u, v, 0.5f, 0.37f, 0.12f, bass * 0.06f); wave(u, v, 0.37f, 0.15f, 0.008f + mid * 0.02f, 25f, 9f); wobble(u, v, 0.0025f, 12f, 2f) }
            14 -> { swell(u, v, 0.27f, 0.5f, 0.17f, bass * 0.14f, 1.4f); swell(u, v, 0.73f, 0.5f, 0.17f, bass * 0.14f, 1.4f); stretch(u, v, 0.0f, 1f, 0.5f, 0.2f, 0, true, 0.15f); stretch(u, 1f - v, 0f, 1f, 0.5f, 0.2f, 0, true, 0.15f); wobble(u, v, 0.002f, 10f, 2f) }
            15 -> { swell(u, v, 0.5f, 0.47f, 0.28f, bass * 0.1f); twist(u, v, 0.5f, 0.47f, 0.22f, sin(t * 0.8f) * 0.12f + bass * 0.08f); stretch(u, v, 0.0f, 1f, 0.5f, 0.22f, 0, true, 0.15f); stretch(u, 1f - v, 0f, 1f, 0.5f, 0.22f, 0, true, 0.15f) }
            17 -> { stretch(u, v, 0.04f, 0.96f, 0.92f, 0.4f, 0, true, 0.7f); wave(u, v, 0.4f, 0.3f, 0.006f + mid * 0.012f, 12f, 4f, 2f) }
            18 -> { stretch(u, v, 0.05f, 0.85f, 0.4f, 0.55f, 0, true, 0.2f); twist(u, v, 0.4f, 0.66f, 0.07f, sin(t * 3f) * 0.5f + bass * 0.3f, 0.8f); twist(u, v, 0.7f, 0.47f, 0.06f, -sin(t * 3f) * 0.5f - bass * 0.3f, 0.8f); wave(u, v, 0.8f, 0.15f, 0.01f + mid * 0.02f, 12f, 4f); swell(u, v, 0.5f, 0.6f, 0.3f, bass * 0.04f) }
            19 -> { swell(u, v, 0.365f, 0.43f, 0.12f, bass * 0.16f); swell(u, v, 0.615f, 0.43f, 0.12f, bass * 0.16f); stretch(u, v, 0.0f, 0.26f, 0.58f, 0.6f, 0, true, 0.3f); stretch(u, v, 0.74f, 1f, 0.58f, 0.6f, 16, true, 0.3f); wave(u, v, 0.9f, 0.1f, 0.004f + mid * 0.008f, 14f, 4f) }
        }
        val px = ((u + dx / ASPECT - 0.5f) * U) + vw / 2
        val py = ((v + dy - 0.5f) * V) + vh / 2
        val o = (j * (COLS + 1) + i) * 2
        grid[o] = px; grid[o + 1] = py
    }
    if (!p.warp("art:$idx", COLS, ROWS, grid)) p.media("art:$idx", 0f, 0f, vw, vh, true)
}
