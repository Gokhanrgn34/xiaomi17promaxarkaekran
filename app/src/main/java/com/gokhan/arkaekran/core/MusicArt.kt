package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()

val MUSIC_ART = listOf("Neon halka spektrum", "Boya sıçraması", "Hoparlör halkaları", "Neon klavye", "Kükreyen halkalar", "Kaset",
    "Davul seti", "Dairesel dalga telleri", "İpek şeritler", "Şelale ekolayzer", "Ses kasırgası", "Yağmur dalgası", "Su altı hoparlör",
    "Neon osiloskop", "Galaksi plak", "Gitar telleri", "Retro boombox", "DJ masası", "Perspektif ekolayzer", "Işıltılı ipek")

private fun glow(p: Painter, x1: Float, y1: Float, x2: Float, y2: Float, c: Int, w: Float) {
    p.line(x1, y1, x2, y2, Col.alpha(c, 0.22f), w * 3f)
    p.line(x1, y1, x2, y2, c, w)
}
private fun ring(p: Painter, x: Float, y: Float, r: Float, c: Int, w: Float) {
    if (r <= 0f) return
    p.circle(x, y, r, Col.alpha(c, 0.2f), w * 3f)
    p.circle(x, y, r, c, w)
}
private fun ell(p: Painter, cx: Float, cy: Float, rx: Float, ry: Float, c: Int, w: Float, rot: Float = 0f, n: Int = 48) {
    var px = 0f; var py = 0f
    val cr = cos(rot); val sr = sin(rot)
    for (i in 0..n) {
        val a = i * TAU / n
        val ex = cos(a) * rx; val ey = sin(a) * ry
        val x = cx + ex * cr - ey * sr; val y = cy + ex * sr + ey * cr
        if (i > 0) glow(p, px, py, x, y, c, w)
        px = x; py = y
    }
}
private fun note(p: Painter, x: Float, y: Float, sz: Float, c: Int) {
    p.text("♪", x, y, sz, c)
}

internal fun drawMusicArt(p: Painter, env: Env, idx: Int, vw: Float, vh: Float, inset: Float, s: FloatArray, pk: FloatArray, bass: Float, t: Float) {
    val w = vw - inset
    val cx = inset + w / 2
    val cy = vh / 2
    val k = min(w, vh) / 480f
    fun v(i: Int) = s[i.mod(32)]
    val mid = (s[8] + s[9] + s[10] + s[11] + s[12]) / 5
    val hi = (s[20] + s[22] + s[24] + s[26]) / 4
    for (i in 0 until 32) pk[i] = max(pk[i] - 0.014f, s[i])
    fun wave(y0: Float, amp: Float, c: Int, wd: Float, speed: Float, freq: Float, x0: Float = inset, x1: Float = vw) {
        var px = x0; var py = y0
        for (i in 0..90) {
            val x = x0 + (x1 - x0) * i / 90
            val e = sin(i / 90f * PI.toFloat())
            val y = y0 + sin(i * freq + t * speed) * amp * e * (0.15f + v(i * 31 / 90)) + sin(i * freq * 2.3f - t * speed * 1.4f) * amp * 0.3f * e * mid
            if (i > 0) glow(p, px, py, x, y, c, wd)
            px = x; py = y
        }
    }
    fun eqSide(x: Float, dir: Float, rows: Int, from: Int) {
        val bw = 34f * k; val gap = 6f * k
        for (c in 0 until 4) {
            val h = (v(from + c * 3) * rows).toInt()
            for (r in 0 until rows) {
                val col = hsv(0.9f - r.toFloat() / rows * 0.55f + t * 0.02f)
                val on = r <= h
                p.rect(x + dir * c * (bw + gap) - (if (dir < 0) bw else 0f), vh - 24 * k - (r + 1) * 16f * k, bw, 12f * k, if (on) col else Col.alpha(col, 0.08f), 3f)
            }
        }
    }
    when (idx) {
        0 -> { // Neon halka spektrum
            for (i in 0 until 4) ring(p, cx, cy, (70 + i * 26) * k + bass * 22 * k * (1 - i * 0.2f), hsv(0.55f + i * 0.1f + t * 0.05f), 3f)
            for (i in 0 until 96) {
                val a = i * TAU / 96 + t * 0.25f
                val vv = v(if (i < 48) i * 31 / 48 else (95 - i) * 31 / 48)
                val r0 = 135 * k; val r1 = r0 + (8 + vv * 110) * k
                glow(p, cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, hsv(i / 96f + t * 0.08f), 3.5f)
            }
            wave(cy, 70 * k, Col.WHITE, 2.5f, 6f, 0.28f, cx - 150 * k, cx + 150 * k)
            eqSide(inset + 14, 1f, 12, 0); eqSide(vw - 14, -1f, 12, 16)
        }
        1 -> { // Boya sıçraması
            for (i in 0 until 14) {
                val a = i * TAU / 14 + t * 0.2f
                val vv = v(i * 2)
                val r = (40 + vv * 200 + bass * 60) * k
                val col = hsv(i / 14f + t * 0.1f)
                for (j in 0 until 6) {
                    val rr = r * (0.3f + j * 0.14f)
                    val wob = sin(t * 3 + i + j) * 8 * k
                    p.circle(cx + cos(a) * rr + wob, cy + sin(a) * rr * 0.85f, (6 + vv * 26 - j * 2.5f) * k + 2, Col.alpha(col, 0.55f + 0.1f * j))
                }
                p.circle(cx + cos(a) * r, cy + sin(a) * r * 0.85f, (8 + vv * 20) * k, col)
            }
            p.circle(cx, cy, (50 + bass * 70) * k, Col.alpha(hsv(t * 0.15f), 0.85f))
            p.circle(cx, cy, (30 + bass * 40) * k, Col.alpha(Col.WHITE, 0.5f))
        }
        2 -> { // Hoparlör halkaları + mikrofon
            val sx = w * 0.24f
            for (side in intArrayOf(-1, 1)) {
                val x = cx + side * sx
                for (i in 0 until 5) ell(p, x, cy, (30 + i * 24 + bass * 26 * (1 - i * 0.15f)) * k, (50 + i * 34) * k, hsv(0.85f - i * 0.12f + t * 0.03f), 3f)
                p.circle(x, cy, (20 + bass * 22) * k, Col.alpha(Col.WHITE, 0.8f))
            }
            p.rect(cx - 16 * k, cy - 70 * k, 32 * k, 90 * k, Col.alpha(Col.GRAY, 0.55f), 14f)
            p.rect(cx - 5 * k, cy + 20 * k, 10 * k, 70 * k, Col.alpha(Col.GRAY, 0.5f), 4f)
            for (i in 0 until 16) {
                val h = (10 + v(i * 2) * 120) * k
                p.rect(cx - 140 * k + i * 18 * k, vh - 20 * k - h, 12 * k, h, hsv(0.9f - i / 40f), 4f)
            }
            for (n in 0 until 3) note(p, cx + sin(t + n * 2) * 80 * k, cy - 90 * k - ((t * 40 + n * 50) % 150) * k, 34 * k, Col.alpha(hsv(n / 3f), 0.9f))
        }
        3 -> { // Neon klavye
            val keys = 14
            val kw = w / keys
            val top = cy + 10 * k
            for (i in 0 until keys) {
                val vv = v(i * 2)
                val down = vv * 40 * k
                val col = hsv(i / keys.toFloat() + t * 0.05f)
                p.rect(inset + i * kw + 2, top + down, kw - 4, vh - top - 8 - down, Col.alpha(col, 0.25f + vv * 0.65f), 8f)
                p.rect(inset + i * kw + 2, top + down, kw - 4, vh - top - 8 - down, col, 8f, 2f)
                glow(p, inset + i * kw + kw / 2, top - 10, inset + i * kw + kw / 2, top - 14 - vv * 150 * k, col, 4f)
            }
            for (l in 0..2) wave(cy - 60 * k - l * 18 * k, 55 * k, hsv(0.55f + l * 0.15f + t * 0.05f), 2.5f, 4f + l, 0.2f + l * 0.04f)
        }
        4 -> { // Kükreyen halkalar
            for (i in 0 until 9) {
                val kk = (t * 0.6f + i / 9f) % 1f
                ring(p, cx, cy, kk * 300 * k + bass * 30 * k, Col.alpha(hsv(i / 9f + t * 0.1f), 1 - kk), 4f + bass * 6f)
            }
            for (i in 0 until 5) ell(p, cx, cy, (50 + i * 22 + bass * 30) * k, (30 + i * 14 + bass * 20) * k, hsv(0.5f + i * 0.08f), 3f, sin(t) * 0.1f)
            wave(cy, 80 * k, Col.WHITE, 3f, 7f, 0.22f)
            p.circle(cx, cy, (22 + bass * 34) * k, Col.alpha(Col.WHITE, 0.9f))
        }
        5 -> { // Kaset
            val bw = min(w * 0.86f, 560f * k); val bh = bw * 0.52f
            p.rect(cx - bw / 2, cy - bh / 2, bw, bh, Col.alpha(Col.WHITE, 0.07f), 22f)
            p.rect(cx - bw / 2, cy - bh / 2, bw, bh, hsv(0.6f + t * 0.03f), 22f, 3f)
            for (side in intArrayOf(-1, 1)) {
                val x = cx + side * bw * 0.25f
                val y = cy - bh * 0.05f
                val rr = bh * 0.22f
                ring(p, x, y, rr + bass * 6 * k, hsv(0.9f - side * 0.1f), 4f)
                p.save(); p.rotate(t * 90 * -side + bass * 20, x, y)
                for (j in 0 until 6) {
                    val a = j * TAU / 6
                    glow(p, x + cos(a) * rr * 0.35f, y + sin(a) * rr * 0.35f, x + cos(a) * rr * 0.9f, y + sin(a) * rr * 0.9f, Col.WHITE, 3f)
                }
                p.restore()
            }
            wave(cy + bh * 0.3f, bh * 0.25f, hsv(0.12f + t * 0.05f), 4f, 6f, 0.3f, cx - bw * 0.4f, cx + bw * 0.4f)
        }
        6 -> { // Davul seti
            val base = vh - 150 * k
            val drums = arrayOf(floatArrayOf(-0.30f, -0.2f, 62f, 1f), floatArrayOf(0.0f, 0f, 92f, 0f), floatArrayOf(0.30f, -0.2f, 62f, 2f), floatArrayOf(-0.5f, -0.65f, 48f, 3f), floatArrayOf(0.5f, -0.65f, 48f, 4f))
            for ((n, d) in drums.withIndex()) {
                val x = cx + d[0] * w * 0.85f
                val y = base + d[1] * 150 * k
                val hit = v(n * 5 + 1)
                val col = hsv(n / 5f + t * 0.05f)
                if (d[3] >= 3f) ell(p, x, y, d[2] * k * (1 + hit * 0.15f), d[2] * k * 0.22f, Col.YELLOW, 3f)
                else { ell(p, x, y, (d[2] + hit * 14) * k, d[2] * 0.45f * k, col, 3.5f); ring(p, x, y + 30 * k, d[2] * 0.5f * k, Col.alpha(col, 0.5f), 2f) }
                for (j in 0 until 6) {
                    val a = -PI.toFloat() / 2 + (j - 2.5f) * 0.22f
                    val len = (10 + hit * 110) * k
                    glow(p, x + cos(a) * d[2] * k * 0.5f, y - 30 * k + sin(a) * 20 * k, x + cos(a) * d[2] * k * 0.5f + cos(a) * 20, y - 30 * k - len, col, 3f)
                }
            }
            for (i in 0 until 3) ring(p, cx, base - 90 * k, (60 + i * 36 + bass * 40) * k, Col.alpha(hsv(0.7f + i * 0.1f), 0.8f - i * 0.2f), 2.5f)
        }
        7 -> { // Dairesel dalga telleri
            for (l in 0 until 5) {
                var px = 0f; var py = 0f
                for (i in 0..120) {
                    val a = i * TAU / 120
                    val vv = v(if (i < 60) i * 31 / 60 else (120 - i) * 31 / 60)
                    val r = (80 + l * 20) * k + sin(a * (5 + l) + t * (2 + l)) * (6 + vv * 50) * k
                    val x = cx + cos(a) * r; val y = cy + sin(a) * r
                    if (i > 0) glow(p, px, py, x, y, hsv(l / 5f * 0.5f + 0.5f + t * 0.05f), 2.5f)
                    px = x; py = y
                }
            }
            for (i in 0 until 5) wave(cy + (i - 2) * 14 * k, 40 * k, Col.alpha(Col.WHITE, 0.6f), 2f, 5f + i, 0.2f, cx - 140 * k, cx + 140 * k)
            p.circle(cx, cy, (12 + bass * 20) * k, Col.WHITE)
        }
        8, 19 -> { // İpek şeritler / Işıltılı ipek
            val pal = if (idx == 8) floatArrayOf(0.92f, 0.6f, 0.12f) else floatArrayOf(0.78f, 0.5f, 0.85f)
            for (l in 0 until 3) for (m in 0 until 14) {
                var px = 0f; var py = 0f
                val col = hsv(pal[l] + m * 0.006f)
                for (i in 0..60) {
                    val x = inset + w * i / 60
                    val ph = i * 0.11f + t * (0.6f + l * 0.25f) + m * 0.11f
                    val y = cy + (l - 1) * 55 * k + sin(ph) * (70 + v(i / 2) * 120) * k * (0.5f + m * 0.04f) + cos(ph * 0.6f + l) * 30 * k
                    if (i > 0) p.line(px, py, x, y, Col.alpha(col, 0.1f + m * 0.03f), 3f)
                    px = x; py = y
                }
            }
            if (idx == 19) for (i in 0 until 40) {
                val tw = (sin(t * 3 + i * 1.7f) + 1) / 2
                p.circle(inset + noise(i) * w, noise(i, 1) * vh, (1.5f + tw * 3.5f) * k, Col.alpha(Col.WHITE, tw * (0.4f + hi)))
            }
        }
        9 -> { // Şelale ekolayzer
            for (side in intArrayOf(-1, 1)) {
                val x0 = if (side < 0) inset + 12 else vw - 12
                for (c in 0 until 4) {
                    val vv = v((if (side < 0) 0 else 16) + c * 3)
                    val col = hsv(0.5f + c * 0.1f + (if (side < 0) 0f else 0.15f))
                    val bx = x0 + side * c * 36 * k - (if (side < 0) 0f else 30 * k)
                    for (r in 0 until 14) if (r <= vv * 14) p.rect(bx, vh - 16 - (r + 1) * 20 * k, 30 * k, 15 * k, hsv(0.9f - r / 14f * 0.55f), 3f)
                    glow(p, bx + 15 * k, vh, bx + 15 * k, vh - 20 - vv * 280 * k, col, 3f)
                }
            }
            for (i in 0 until 24) {
                val x = cx - 130 * k + (i % 8) * 36 * k
                val y = ((t * (120 + (i % 5) * 40) + i * 53) % (vh + 40)) - 20
                glow(p, x, y, x, y + (20 + v(i) * 60) * k, hsv(0.55f + (i % 5) * 0.08f), 3f)
            }
            for (i in 0 until 4) ell(p, cx, vh - 40 * k, (40 + i * 40 + bass * 30) * k, (10 + i * 8) * k, Col.alpha(hsv(0.55f + i * 0.1f), 0.8f), 2f)
        }
        10 -> { // Ses kasırgası
            for (i in 0 until 14) {
                val y = cy - 200 * k + i * 30 * k
                val rx = (150 - i * 8 + v(i * 2) * 60) * k
                val off = sin(t * 2 + i * 0.4f) * 22 * k
                ell(p, cx + off, y, rx, rx * 0.22f, hsv(i / 14f * 0.6f + 0.55f + t * 0.05f), 2.5f)
            }
            for (n in 0 until 6) {
                val a = t * 1.5f + n * TAU / 6; val yy = cy - 160 * k + ((t * 60 + n * 70) % 340) * k
                note(p, cx + cos(a) * (110 - (yy - cy) * 0.15f) * k, yy, 30 * k, Col.alpha(hsv(n / 6f), 0.9f))
            }
            for (i in 0 until 4) ring(p, cx, cy + 190 * k, (30 + i * 40 + bass * 20) * k, Col.alpha(Col.CYAN, 0.7f - i * 0.15f), 2f)
        }
        11 -> { // Yağmur dalgası
            for (i in 0 until 26) {
                val sp = 160 + (i % 6) * 40
                val x = inset + noise(i) * w
                val prog = (t * sp / vh + noise(i, 3)) % 1f
                val y = prog * (vh * 0.78f)
                val col = hsv(0.5f + noise(i, 2) * 0.4f)
                if (prog < 0.97f) { glow(p, x, y - 22 * k, x, y, col, 3f); p.circle(x, y, 4 * k, col) }
                val rp = (prog - 0.97f)
                if (rp > 0) ell(p, x, vh * 0.78f, rp * 1400 * k, rp * 300 * k, col, 2f)
            }
            for (r in 0 until 3) ell(p, cx, vh * 0.78f, (60 + r * 70 + bass * 50) * k, (14 + r * 14) * k, Col.alpha(hsv(0.6f + r * 0.1f), 0.8f), 2f)
            wave(vh * 0.9f, 40 * k, Col.WHITE, 2.5f, 6f, 0.25f)
        }
        12 -> { // Su altı hoparlör
            p.rect(0f, 0f, vw, vh, Col.alpha(0xFF0A3A6A.toInt(), 0.25f + bass * 0.15f))
            val sy = cy + 20 * k
            ring(p, cx, sy, 90 * k, Col.GRAY, 5f)
            p.circle(cx, sy, (55 + bass * 22) * k, Col.alpha(hsv(0.55f), 0.5f))
            p.circle(cx, sy, (22 + bass * 12) * k, Col.alpha(Col.WHITE, 0.8f))
            for (i in 0 until 6) { val kk = (t * 0.5f + i / 6f) % 1f; ring(p, cx, sy, (90 + kk * 200) * k, Col.alpha(Col.CYAN, 1 - kk), 3f) }
            for (i in 0 until 22) {
                val prog = (t * (0.1f + noise(i) * 0.15f) + noise(i, 1)) % 1f
                p.circle(inset + noise(i, 2) * w + sin(t * 2 + i) * 14 * k, vh - prog * (vh + 20), (3 + noise(i, 3) * 7) * k, Col.alpha(Col.WHITE, 0.5f), 2f)
            }
            for (j in 0 until 2) {
                val jx = cx + (j * 2 - 1) * 190 * k + sin(t + j) * 15 * k; val jy = cy - 80 * k + cos(t * 0.8f + j) * 30 * k
                val pulse = 1 + sin(t * 3 + j) * 0.12f
                p.circle(jx, jy, 30 * k * pulse, Col.alpha(hsv(0.85f - j * 0.3f), 0.55f))
                for (q in 0 until 5) glow(p, jx - 16 * k + q * 8 * k, jy + 20 * k, jx - 20 * k + q * 10 * k + sin(t * 3 + q) * 6, jy + 70 * k, hsv(0.85f - j * 0.3f), 2f)
            }
        }
        13 -> { // Neon osiloskop
            val hz = cy + 40 * k
            for (g in 0..8) { val y = hz + (g * g) * 5 * k; glow(p, inset, y, vw, y, Col.alpha(hsv(0.8f), 0.5f), 1.2f) }
            for (g in -8..8) glow(p, cx + g * 12 * k, hz, cx + g * 90 * k, vh, Col.alpha(hsv(0.8f), 0.5f), 1.2f)
            var px = inset; var py = hz
            for (i in 0..140) {
                val x = inset + w * i / 140
                val vv = v(i * 31 / 140)
                val y = hz - abs(sin(i * 0.5f + t * 8)) * vv * 230 * k * (0.4f + 0.6f * sin(i / 140f * PI.toFloat()))
                if (i > 0) glow(p, px, py, x, y, hsv(i / 140f * 0.3f + 0.5f + t * 0.05f), 3f)
                px = x; py = y
            }
            for (n in 0 until 3) note(p, inset + (t * 60 + n * 200) % w, 60 * k + n * 30 * k, 30 * k, Col.alpha(hsv(n / 3f), 0.9f))
        }
        14 -> { // Galaksi plak
            val rot = -0.35f
            for (i in 0 until 9) ell(p, cx, cy, (40 + i * 22) * k, (14 + i * 7) * k, Col.alpha(hsv(0.7f + i * 0.04f + t * 0.03f), 0.9f - i * 0.05f), 2.5f, rot)
            p.save(); p.rotate(t * 100, cx, cy)
            p.circle(cx, cy, 18 * k, hsv(0.9f)); p.restore()
            for (i in 0 until 80) {
                val a = i * TAU / 80 + t * 0.4f
                val vv = v(i * 31 / 80)
                val rx = 160 * k; val ry = 56 * k
                val x0 = cx + cos(a) * rx * cos(rot) - sin(a) * ry * sin(rot); val y0 = cy + cos(a) * rx * sin(rot) + sin(a) * ry * cos(rot)
                glow(p, x0, y0, x0, y0 - (6 + vv * 120) * k * (if (sin(a) < 0) 0.6f else 1f), hsv(i / 80f + t * 0.05f), 3f)
            }
            for (i in 0 until 40) { val tw = (sin(t * 2 + i) + 1) / 2; p.circle(inset + noise(i, 5) * w, noise(i, 6) * vh, 2f * k + tw * 2, Col.alpha(Col.WHITE, 0.3f + tw * 0.6f)) }
        }
        15 -> { // Gitar telleri
            for (n in 0 until 6) {
                val y = cy - 100 * k + n * 40 * k
                var px = inset; var py = y
                val vv = v(n * 5)
                for (i in 0..80) {
                    val x = inset + w * i / 80
                    val e = sin(i / 80f * PI.toFloat())
                    val yy = y + sin(i * 0.5f + t * (12 + n * 2)) * e * (4 + vv * 55) * k
                    if (i > 0) glow(p, px, py, x, yy, hsv(0.08f + n * 0.12f), 2.5f)
                    px = x; py = yy
                }
            }
            for (i in 0 until 40) {
                val a = i * TAU / 40 + t * 0.2f
                glow(p, cx + cos(a) * 200 * k, cy + sin(a) * 200 * k, cx + cos(a) * (200 + 14 + v(i) * 50) * k, cy + sin(a) * (200 + 14 + v(i) * 50) * k, Col.alpha(hsv(i / 40f), 0.8f), 2f)
            }
            for (n in 0 until 3) note(p, cx + (n - 1) * 130 * k, cy - 150 * k - ((t * 30 + n * 40) % 60) * k, 32 * k, Col.alpha(hsv(n / 3f), 0.9f))
        }
        16 -> { // Retro boombox
            val bw = min(w * 0.88f, 600f * k); val bh = bw * 0.5f
            val top = cy - bh / 2 - 10 * k
            p.rect(cx - bw / 2, top, bw, bh, Col.alpha(hsv(0.9f), 0.1f), 24f)
            p.rect(cx - bw / 2, top, bw, bh, hsv(0.88f + t * 0.02f), 24f, 3f)
            for (side in intArrayOf(-1, 1)) {
                val x = cx + side * bw * 0.28f; val y = top + bh * 0.5f
                ring(p, x, y, bh * 0.36f, hsv(0.55f), 3f)
                ring(p, x, y, bh * 0.22f + bass * 12 * k, hsv(0.9f), 3f)
                p.circle(x, y, bh * 0.08f + bass * 10 * k, Col.alpha(Col.WHITE, 0.8f))
            }
            for (i in 0 until 8) { val h = 8 + v(i * 3) * 40; p.rect(cx - 56 * k + i * 15 * k, top + bh * 0.5f - h * k / 2, 10 * k, h * k, hsv(0.6f - i / 20f), 3f) }
            eqSide(inset + 8, 1f, 10, 0); eqSide(vw - 8, -1f, 10, 16)
            for (g in 0..5) glow(p, inset, vh - 4 - g * g * 3 * k, vw, vh - 4 - g * g * 3 * k, Col.alpha(hsv(0.8f), 0.4f), 1f)
        }
        17 -> { // DJ masası
            for (side in intArrayOf(-1, 1)) {
                val x = cx + side * w * 0.26f; val y = cy - 10 * k; val r = min(w * 0.22f, 120f * k)
                p.save(); p.rotate(t * 200 * side, x, y)
                ring(p, x, y, r, hsv(0.55f + side * 0.12f), 4f)
                ring(p, x, y, r * 0.6f, Col.alpha(hsv(0.9f), 0.7f), 2f)
                glow(p, x, y, x + r, y, Col.WHITE, 3f)
                p.restore()
                p.circle(x, y, 8 * k, Col.WHITE)
            }
            for (c in 0 until 3) {
                val h = (v(c * 6) * 10).toInt()
                for (r in 0 until 10) p.rect(cx - 40 * k + c * 28 * k, cy + 100 * k - r * 14 * k, 22 * k, 10 * k, if (r <= h) hsv(0.9f - r / 14f) else Col.alpha(Col.WHITE, 0.07f), 2f)
            }
            wave(vh - 55 * k, 40 * k, hsv(0.5f + t * 0.05f), 3.5f, 7f, 0.25f)
            for (i in 0 until 24) p.rect(inset + i * w / 24 + 2, vh - 10 - v(i) * 30 * k, w / 24 - 4, 6f + v(i) * 30 * k, hsv(i / 24f), 3f)
        }
        18 -> { // Perspektif ekolayzer
            val n = 20; val hz = cy - 70 * k
            for (g in 0..6) { val y = hz + g * g * 9 * k; glow(p, inset, y, vw, y, Col.alpha(hsv(0.75f), 0.35f), 1f) }
            for (i in 0 until n) {
                val f = i / (n - 1f) - 0.5f
                val vv = v(i * 31 / n)
                val x1 = cx + f * w * 0.25f; val x2 = cx + f * w * 1.1f
                val bw = 14 * k
                val h = (20 + vv * 220) * k
                val col = hsv(i / n.toFloat() * 0.8f + t * 0.05f)
                glow(p, x1, hz, x2, vh - 10, Col.alpha(col, 0.35f), 1f)
                p.rect(x2 - bw / 2, vh - 10 - h, bw, h, col, 4f)
                p.rect(x2 - bw / 2, vh - 14 - pk[i * 31 / n] * 220 * k, bw, 5f, Col.WHITE, 2f)
            }
            for (l in 0..2) wave(hz - l * 10 * k, 50 * k, hsv(0.55f + l * 0.12f), 2.5f, 4f + l, 0.2f)
            ring(p, cx, hz - 90 * k, (30 + bass * 30) * k, hsv(0.9f), 3f)
        }
    }
}
