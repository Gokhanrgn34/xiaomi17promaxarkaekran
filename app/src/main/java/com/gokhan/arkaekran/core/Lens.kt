package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Kameraların çevresine çizilen süsler. */
val LENS_MODES = listOf("Otomatik (tam ekran sayfada gizli)", "Her zaman göster (tam ekranda da)", "Yalnızca tam ekranda")

// ---------------------------------------------------------------------------------------------
// Renk, zamanlama ve yeni süs aileleri
// ---------------------------------------------------------------------------------------------

val LENS_TIMING = listOf("Aynı anda", "Sıralı (alt kamera biraz geç)", "Birbirinden bağımsız", "Zıt yönlü (alt kamera ters döner)")
val LENS_COLORS = listOf(
    "Orijinal (süsün kendi renkleri)", "Tema rengi", "RGB (renk değiştirir)", "Rastgele (kendiliğinden değişir)",
    "Kırmızı", "Turuncu", "Sarı", "Yeşil", "Camgöbeği", "Mavi", "Mor", "Pembe", "Beyaz",
)
private val FIXED_COLORS = intArrayOf(Col.RED, Col.ORANGE, Col.YELLOW, Col.GREEN, Col.CYAN, Col.BLUE, Col.PURPLE, Col.PINK, Col.WHITE)
private const val TWO_PI = 6.2831855f
private const val HALF_PI = 1.5707964f
private const val VS = 1.6f

private fun blend(a: Int, b: Int, m: Float): Int {
    fun ch(sh: Int) = (((a shr sh and 255) * (1 - m) + (b shr sh and 255) * m).toInt() and 255) shl sh
    return ch(24) or ch(16) or ch(8) or ch(0)
}

/** 0 orijinal, 1 tema, 2 RGB, 3 rastgele, 4.. sabit renk. n = 0 üst kamera, 1 alt kamera. */
private fun colorMode(env: Env, n: Int): Int {
    val c1 = env.getInt("lens.c1", 0)
    if (n == 0) return c1
    val v = env.getInt("lens.c2", 0)
    return if (v == 0) c1 else v - 1
}

private fun randomPalette(env: Env, n: Int): IntArray {
    val bucket = (env.uptime() / 8000L).toInt()
    return PALS[(noise(bucket, 31 + n * 17) * PALS.size).toInt().coerceIn(0, PALS.size - 1)]
}

private fun palette(env: Env, n: Int, base: IntArray): IntArray = when (val m = colorMode(env, n)) {
    0 -> base
    1 -> intArrayOf(env.accent, blend(env.accent, Col.WHITE, 0.5f))
    2 -> PALS[8]
    3 -> randomPalette(env, n)
    else -> { val c = FIXED_COLORS[(m - 4).coerceIn(0, FIXED_COLORS.size - 1)]; intArrayOf(c, blend(c, Col.WHITE, 0.55f)) }
}

private fun lensCol(env: Env, n: Int, k: Float): Int = when (colorMode(env, n)) {
    0, 1 -> env.accent
    else -> palCol(palette(env, n, PALS[0]), k)
}

/** (zaman, yön): iki kameranın birbirinden farklı çalışması için. */
private fun lensTime(env: Env, n: Int, t: Float): Pair<Float, Float> = when (env.getInt("lens.zaman", 0)) {
    1 -> Pair(t - n * 0.7f, 1f)
    2 -> Pair(if (n == 0) t else t * 0.77f + 5.3f, 1f)
    3 -> Pair(t, if (n == 0) 1f else -1f)
    else -> Pair(t, 1f)
}

// ---- araçlar ----

private fun xf(p: Painter, pos: FloatArray, color: Int, vararg pts: Float) {
    val c = cos(pos[2]); val s = sin(pos[2])
    val o = FloatArray(pts.size)
    var i = 0
    while (i < pts.size) {
        val lx = pts[i] * VS; val ly = pts[i + 1] * VS
        o[i] = pos[0] + lx * c - ly * s; o[i + 1] = pos[1] + lx * s + ly * c
        i += 2
    }
    p.poly(o, color)
}

private fun xc(p: Painter, pos: FloatArray, lx: Float, ly: Float, rad: Float, color: Int) {
    val c = cos(pos[2]); val s = sin(pos[2])
    p.circle(pos[0] + lx * VS * c - ly * VS * s, pos[1] + lx * VS * s + ly * VS * c, rad * VS, color)
}

val LENS_VEHICLES = listOf(
    "Uçak", "Tren", "Kuş", "Roket", "Araba", "UFO", "Kelebek", "Balık",
    "Arı", "Helikopter", "Kayan yıldız", "Sıcak hava balonu", "Uğur böceği", "Kuyruklu yıldız", "Yılan", "Hayalet",
)

/** [place] geriye doğru [back] kadar uzaklıktaki konumu (x, y, yön) verir. */
private fun drawVehicle(p: Painter, env: Env, n: Int, kind: Int, place: (Float) -> FloatArray, t: Float) {
    val pl = { b: Float -> place(b * VS) }
    val h = place(0f)
    val flap = sin(t * 14f)
    when (kind) {
        0 -> {
            for (j in 1..10) { val q = pl(j * 9f + 14f); p.circle(q[0], q[1], (3.2f - j * 0.2f) * VS, Col.alpha(Col.WHITE, 0.55f - j * 0.05f)) }
            xf(p, h, 0xFFCFD8E3.toInt(), 4f, -3f, -6f, -17f, -10f, -17f, -4f, -3f)
            xf(p, h, 0xFFCFD8E3.toInt(), 4f, 3f, -6f, 17f, -10f, 17f, -4f, 3f)
            xf(p, h, Col.RED, -11f, -3f, -16f, -9f, -18f, -9f, -14f, -3f)
            xf(p, h, Col.RED, -11f, 3f, -16f, 9f, -18f, 9f, -14f, 3f)
            xf(p, h, Col.WHITE, 17f, 0f, 9f, -3.6f, -12f, -3.6f, -17f, 0f, -12f, 3.6f, 9f, 3.6f)
            xc(p, h, 8f, 0f, 2.6f, Col.CYAN)
        }
        1 -> for (k in 3 downTo 0) {
            val q = pl(k * 31f)
            val body = if (k == 0) Col.RED else 0xFF2F6BFF.toInt()
            xf(p, q, body, -14f, -7f, 14f, -7f, 14f, 7f, -14f, 7f)
            if (k == 0) { xf(p, q, 0xFF8E1B14.toInt(), 2f, -7f, 14f, -7f, 14f, 7f, 2f, 7f); xc(p, q, 15f, 0f, 3f, Col.YELLOW) }
            else for (w in -1..1) xf(p, q, 0xFFBFE0FF.toInt(), w * 8f - 2.5f, -3f, w * 8f + 2.5f, -3f, w * 8f + 2.5f, 3f, w * 8f - 2.5f, 3f)
            xc(p, q, -8f, -7.5f, 2.6f, Col.DARK); xc(p, q, 8f, -7.5f, 2.6f, Col.DARK)
            xc(p, q, -8f, 7.5f, 2.6f, Col.DARK); xc(p, q, 8f, 7.5f, 2.6f, Col.DARK)
        }
        2 -> {
            val f = 0.5f + 0.5f * flap
            xf(p, h, 0xFF3AA0FF.toInt(), 2f, -3f, -4f, -16f * f - 2f, -9f, -14f * f - 2f, -8f, -3f)
            xf(p, h, 0xFF3AA0FF.toInt(), 2f, 3f, -4f, 16f * f + 2f, -9f, 14f * f + 2f, -8f, 3f)
            xf(p, h, Col.YELLOW, 10f, 0f, 6f, -4f, -4f, -5f, -11f, 0f, -4f, 5f, 6f, 4f)
            xc(p, h, 9f, 0f, 4f, Col.YELLOW)
            xf(p, h, Col.ORANGE, 12f, -1.5f, 18f, 0f, 12f, 1.5f)
            xc(p, h, 10f, -2f, 1.2f, Col.DARK)
        }
        3 -> {
            for (j in 1..9) { val q = pl(j * 7f + 12f); p.circle(q[0], q[1], (5f - j * 0.45f) * VS, Col.alpha(if (j < 4) Col.ORANGE else Col.WHITE, 0.7f - j * 0.07f)) }
            val fl = 8f + 6f * sin(t * 30f)
            xf(p, h, Col.ORANGE, -10f, -3.5f, -10f - fl - 4f, 0f, -10f, 3.5f)
            xf(p, h, Col.YELLOW, -10f, -2f, -10f - fl, 0f, -10f, 2f)
            xf(p, h, Col.RED, -4f, -5f, -13f, -11f, -13f, -5f)
            xf(p, h, Col.RED, -4f, 5f, -13f, 11f, -13f, 5f)
            xf(p, h, Col.WHITE, 17f, 0f, 9f, -5f, -10f, -5f, -10f, 5f, 9f, 5f)
            xf(p, h, Col.RED, 17f, 0f, 10f, -4.2f, 10f, 4.2f)
            xc(p, h, 0f, 0f, 3.2f, Col.CYAN)
        }
        4 -> {
            xf(p, h, Col.RED, -15f, -7.5f, 15f, -7.5f, 15f, 7.5f, -15f, 7.5f)
            xf(p, h, 0xFF14325C.toInt(), -6f, -5.5f, 7f, -5.5f, 7f, 5.5f, -6f, 5.5f)
            xf(p, h, 0xFF7FB6FF.toInt(), 1f, -4.5f, 6f, -4.5f, 6f, 4.5f, 1f, 4.5f)
            for (sx in intArrayOf(-9, 9)) for (sy in intArrayOf(-8, 8)) xc(p, h, sx.toFloat(), sy.toFloat(), 3.6f, Col.DARK)
            xc(p, h, 15f, -4.5f, 2.2f, Col.YELLOW); xc(p, h, 15f, 4.5f, 2.2f, Col.YELLOW)
        }
        5 -> {
            xf(p, h, 0xFF9AA5B1.toInt(), -19f, 0f, -11f, -5f, 11f, -5f, 19f, 0f, 11f, 6f, -11f, 6f)
            xc(p, h, 0f, -4f, 7.5f, Col.alpha(Col.CYAN, 0.8f))
            for (i in -1..1) xc(p, h, i * 10f, 1f, 2.2f, hsv((t * 0.8f + i * 0.3f + n * 0.5f) % 1f))
        }
        6 -> {
            val f = 0.4f + 0.6f * abs(sin(t * 10f))
            xc(p, h, 2f, -8f * f, 7.5f, 0xFFFF6AD5.toInt()); xc(p, h, 2f, 8f * f, 7.5f, 0xFFFF6AD5.toInt())
            xc(p, h, -5f, -6f * f, 5.5f, 0xFFBF5AF2.toInt()); xc(p, h, -5f, 6f * f, 5.5f, 0xFFBF5AF2.toInt())
            xf(p, h, 0xFF2B1B3A.toInt(), 9f, -1.3f, -9f, -1.3f, -9f, 1.3f, 9f, 1.3f)
        }
        7 -> {
            for (j in 1..4) { val q = pl(j * 12f + 14f); p.circle(q[0], q[1], (4.5f - j * 0.8f) * VS, Col.alpha(Col.CYAN, 0.7f - j * 0.12f), 1.6f) }
            val w = 1f + 0.3f * sin(t * 9f)
            xf(p, h, Col.ORANGE, -8f, 0f, -18f, -8f * w, -18f, 8f * w)
            xf(p, h, Col.ORANGE, 15f, 0f, 7f, -6.5f, -4f, -6.5f, -10f, 0f, -4f, 6.5f, 7f, 6.5f)
            xf(p, h, Col.RED, 3f, -6f, -3f, -11f, -6f, -6f)
            xc(p, h, 8f, -2f, 2f, Col.WHITE); xc(p, h, 8.4f, -2f, 0.9f, Col.DARK)
        }
        8 -> {
            val f = 0.6f + 0.4f * flap
            xc(p, h, 0f, -8f * f, 6f, Col.alpha(Col.WHITE, 0.65f)); xc(p, h, 0f, 8f * f, 6f, Col.alpha(Col.WHITE, 0.65f))
            xf(p, h, Col.YELLOW, 10f, 0f, 6f, -6f, -6f, -6f, -10f, 0f, -6f, 6f, 6f, 6f)
            xf(p, h, Col.DARK, -3f, -6f, 0f, -6f, 0f, 6f, -3f, 6f)
            xf(p, h, Col.DARK, 3f, -5.8f, 6f, -5.8f, 6f, 5.8f, 3f, 5.8f)
            xc(p, h, 11f, 0f, 3.6f, Col.DARK)
        }
        9 -> {
            xf(p, h, 0xFF2E7D4F.toInt(), -10f, -1.6f, -26f, -1.6f, -26f, 1.6f, -10f, 1.6f)
            xf(p, h, Col.GREEN, 13f, 0f, 7f, -7f, -9f, -7f, -11f, 0f, -9f, 7f, 7f, 7f)
            xc(p, h, 6f, 0f, 3f, Col.alpha(Col.CYAN, 0.9f))
            xf(p, h, Col.RED, -24f, -4f, -26f, -4f, -26f, 4f, -24f, 4f)
            val a = t * 28f
            for (k in 0..1) {
                val ang = a + k * HALF_PI
                p.line(h[0] + cos(ang) * 34f, h[1] + sin(ang) * 34f, h[0] - cos(ang) * 34f, h[1] - sin(ang) * 34f, Col.alpha(Col.WHITE, 0.8f), 3f)
            }
        }
        10 -> {
            for (j in 1..18) { val q = pl(j * 5f); p.circle(q[0], q[1], (7f * (1 - j / 18f) + 0.5f) * VS, Col.alpha(blend(Col.YELLOW, Col.ORANGE, j / 18f), 0.8f * (1 - j / 18f))) }
            p.circle(h[0], h[1], 16f, Col.alpha(Col.YELLOW, 0.3f)); p.circle(h[0], h[1], 9f, Col.WHITE)
        }
        11 -> {
            val bx = h[0]; val by = h[1] + 2f * sin(t * 2f)
            p.save(); p.scale(VS, VS, bx, by)
            p.line(bx - 9f, by - 4f, bx - 4f, by + 6f, Col.alpha(Col.WHITE, 0.8f), 1.5f)
            p.line(bx + 9f, by - 4f, bx + 4f, by + 6f, Col.alpha(Col.WHITE, 0.8f), 1.5f)
            p.rect(bx - 5f, by + 6f, 10f, 7f, 0xFF9C6B3E.toInt(), 2f)
            p.circle(bx, by - 12f, 15f, Col.RED)
            p.circle(bx, by - 12f, 9f, Col.YELLOW)
            p.circle(bx, by - 12f, 4f, Col.BLUE)
            p.restore()
        }
        12 -> {
            xc(p, h, 9f, 0f, 4.5f, Col.DARK)
            xc(p, h, 0f, 0f, 8f, Col.RED)
            xf(p, h, Col.DARK, -8f, -0.7f, 8f, -0.7f, 8f, 0.7f, -8f, 0.7f)
            xc(p, h, -3f, -3.5f, 1.7f, Col.DARK); xc(p, h, -3f, 3.5f, 1.7f, Col.DARK)
            xc(p, h, 3f, -3f, 1.4f, Col.DARK); xc(p, h, 3f, 3f, 1.4f, Col.DARK)
        }
        13 -> {
            val pal = palette(env, n, PALS[0])
            for (j in 1..24) { val q = pl(j * 4f); p.circle(q[0], q[1], (10f * (1 - j / 24f) + 1f) * VS, Col.alpha(palCol(pal, j / 24f), 0.55f * (1 - j / 24f))) }
            p.circle(h[0], h[1], 21f, Col.alpha(palCol(pal, 0f), 0.3f)); p.circle(h[0], h[1], 13f, palCol(pal, 0f)); p.circle(h[0], h[1], 6f, Col.WHITE)
        }
        14 -> for (k in 17 downTo 0) {
            val q = pl(k * 8.5f)
            p.circle(q[0], q[1], (if (k == 0) 8f else 7f - k * 0.2f) * VS, if (k % 2 == 0) Col.GREEN else 0xFF1E8E3E.toInt())
            if (k == 0) { xc(p, q, 3f, -3.5f, 1.8f, Col.WHITE); xc(p, q, 3f, 3.5f, 1.8f, Col.WHITE); xf(p, q, Col.RED, 8f, 0f, 14f, -1.5f, 14f, 1.5f) }
        }
        else -> {
            val bx = h[0]; val by = h[1] + 3f * sin(t * 3f)
            p.save(); p.scale(VS, VS, bx, by)
            p.circle(bx, by - 3f, 10f, Col.alpha(Col.WHITE, 0.92f))
            p.rect(bx - 10f, by - 3f, 20f, 11f, Col.alpha(Col.WHITE, 0.92f))
            for (i in -1..1) p.circle(bx + i * 6.7f, by + 8f, 3.4f, Col.alpha(Col.WHITE, 0.92f))
            p.circle(bx - 4f, by - 4f, 2f, Col.DARK); p.circle(bx + 4f, by - 4f, 2f, Col.DARK)
            p.circle(bx, by + 1f, 1.8f, Col.DARK)
            p.restore()
        }
    }
}

private fun track(s0: Float, x: Float, y1: Float, y2: Float, rr: Float): FloatArray {
    val d = y2 - y1
    val arc = PI.toFloat() * rr
    val total = 2 * d + 2 * arc
    var s = ((s0 % total) + total) % total
    if (s < d) return floatArrayOf(x + rr, y1 + s, HALF_PI)
    s -= d
    if (s < arc) { val a = s / rr; return floatArrayOf(x + cos(a) * rr, y2 + sin(a) * rr, a + HALF_PI) }
    s -= arc
    if (s < d) return floatArrayOf(x - rr, y2 - s, -HALF_PI)
    s -= d
    val a = PI.toFloat() + s / rr
    return floatArrayOf(x + cos(a) * rr, y1 + sin(a) * rr, a + HALF_PI)
}

// ---- kamera başına yeni aileler (nefes, dans, dönüşler, flaş) ----

private fun drawGen2(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float, dir: Float) {
    val g = style - 130
    val pal = palette(env, n, PALS[g % 10])
    when (g / 10) {
        0 -> {
            val k = 0.5f + 0.5f * sin(t * 1.6f)
            p.circle(x, y, r, Col.alpha(palCol(pal, k), 0.10f + 0.22f * k))
            for (w in 3 downTo 1) p.circle(x, y, r + 10 + k * 16, Col.alpha(palCol(pal, k), 0.10f * (4 - w)), 6f * w + 4f * k)
            p.circle(x, y, r + 10 + k * 16, Col.alpha(Col.WHITE, 0.85f), 3f)
        }
        1 -> for (i in 0 until 18) {
            val v = abs(sin(t * (3f + (i % 4)) + i * 1.3f))
            val a = i * TWO_PI / 18 + 0.35f * sin(t * 2f) * dir
            val r1 = r + 8 + 6f * v
            val r2 = r1 + 8f + 26f * v
            val c = palCol(pal, i / 18f + t * 0.1f)
            p.line(x + cos(a) * r1, y + sin(a) * r1, x + cos(a) * r2, y + sin(a) * r2, c, 6f)
            p.circle(x + cos(a) * r2, y + sin(a) * r2, 5f, Col.WHITE)
        }
        2 -> for (k in 0 until 4) for (j in 0 until 4) {
            val base = t * 400f * dir + k * 90f - j * 12f
            p.arc(x, y, r + 14, base, 22f, Col.alpha(palCol(pal, k / 4f), 1f - j * 0.25f), 14f)
        }
        3 -> {
            p.arc(x, y, r + 16, 0f, 360f, Col.alpha(palCol(pal, 0f), 0.15f), 8f)
            for (k in 0..1) p.arc(x, y, r + 16, t * 25f * dir + k * 180f, 110f, palCol(pal, k * 0.5f), 18f)
        }
        else -> {
            val b = (t * 2.5f).toInt()
            val frac = (t * 2.5f) % 1f
            val on = noise(b, n + 77) > 0.5f
            p.circle(x, y, r + 14, Col.alpha(palCol(pal, noise(b, 5)), 0.12f), 8f)
            if (on) {
                val a = 1f - frac
                p.circle(x, y, r, Col.alpha(palCol(pal, noise(b, 6)), 0.35f * a))
                p.circle(x, y, r + 14, Col.alpha(palCol(pal, noise(b, 6)), a), 22f)
                p.circle(x, y, r + 14, Col.alpha(Col.WHITE, a), 6f)
            }
        }
    }
}

// ---- iki kamerayı birlikte kullanan desenler ----

private fun drawPanelLevel(p: Painter, env: Env, style: Int, x: Float, y1: Float, y2: Float, r: Float, t0: Float) {
    val rr = r + 26f
    if (style < 212) {
        val k = style - 196
        val (t, _) = lensTime(env, 0, t0)
        val len = 2 * (y2 - y1) + 2 * PI.toFloat() * rr
        val s = t * 150f
        drawVehicle(p, env, 0, k, { back -> track(s - back, x, y1, y2, rr) }, t)
        return
    }
    val g = style - 212
    val pal = palette(env, 0, PALS[g % 10])
    val t = t0
    val d = y2 - y1
    val tr = r + 16f
    val total = 2 * d + 2 * PI.toFloat() * tr
    when (g / 10) {
        0, 1 -> {
            val nDots = 64
            val heads = if (g / 10 == 0) 1 else 2
            for (i in 0 until nDots) {
                var best = 99f
                for (h in 0 until heads) {
                    val hf = (t * 10f * (if (h == 0) 1f else -1f) + h * nDots / 2f)
                    val dd = if (h == 0) ((hf - i) % nDots + nDots) % nDots else ((i - hf) % nDots + nDots) % nDots
                    if (dd < best) best = dd
                }
                val q = track(i * total / nDots, x, y1, y2, tr)
                if (best < 16f) p.circle(q[0], q[1], 8f - best * 0.28f, Col.alpha(palCol(pal, best / 16f), 1f - best / 20f))
                else p.circle(q[0], q[1], 3.5f, Col.alpha(palCol(pal, i / nDots.toFloat()), 0.18f))
            }
        }
        2 -> {
            val k = 0.5f + 0.5f * sin(t * 1.7f)
            for (pass in 0..1) {
                val w = if (pass == 0) 20f + 12f * k else 5f + 5f * k
                val c = if (pass == 0) Col.alpha(palCol(pal, k), 0.28f) else palCol(pal, k)
                p.arc(x, y1, tr, 180f, 180f, c, w); p.arc(x, y2, tr, 0f, 180f, c, w)
                p.line(x - tr, y1, x - tr, y2, c, w); p.line(x + tr, y1, x + tr, y2, c, w)
            }
        }
        3 -> {
            val ph = (t * 0.4f) % 2f
            val f = if (ph < 1f) ph else 2f - ph
            val sgn = if (ph < 1f) 1f else -1f
            val top = y1 - tr - 10f; val bot = y2 + tr + 10f
            val yy = top + f * (bot - top)
            for (j in 0 until 12) {
                val yj = yy - sgn * j * 6f
                p.line(x - tr - 18f, yj, x + tr + 18f, yj, Col.alpha(palCol(pal, f), 1f - j / 12f), 7f)
            }
            p.line(x - tr - 18f, yy, x + tr + 18f, yy, Col.WHITE, 3f)
        }
        4 -> for (i in 0 until 28) {
            val xi = x - tr - 20f + noise(i, 1) * (2 * tr + 40f)
            val k = (t * (0.45f + 0.4f * noise(i, 4)) + noise(i, 2)) % 1f
            val top = y1 - tr - 20f; val bot = y2 + tr + 20f
            val yy = top + k * (bot - top)
            p.line(xi, yy - 24f, xi, yy, Col.alpha(palCol(pal, noise(i, 3)), 0.9f), 4f)
            p.circle(xi, yy, 3f, Col.WHITE)
        }
        5 -> for (i in 0 until 18) {
            val k = (t * (0.25f + 0.2f * noise(i, 9)) + noise(i, 5)) % 1f
            val top = y1 - tr - 20f; val bot = y2 + tr + 20f
            val yy = bot - k * (bot - top)
            val xi = x + (noise(i, 6) - 0.5f) * (2 * tr + 30f) + 8f * sin(t * 2f + i)
            p.circle(xi, yy, 5f + noise(i, 7) * 7f, Col.alpha(palCol(pal, noise(i, 8)), sin(k * PI.toFloat())), 2.5f)
        }
        6 -> {
            val ph = (t * 0.7f) % 2f
            val f0 = if (ph < 1f) ph else 2f - ph
            val f = f0 * f0 * (3f - 2f * f0)
            val yy = y1 + f * d
            for (j in 1..8) {
                val f2 = (f0 - (if (ph < 1f) 1 else -1) * j * 0.03f).coerceIn(0f, 1f)
                val s2 = f2 * f2 * (3f - 2f * f2)
                p.circle(x, y1 + s2 * d, 11f - j, Col.alpha(palCol(pal, f0), 0.45f - j * 0.05f))
            }
            p.circle(x, yy, 12f, palCol(pal, f0)); p.circle(x, yy, 5f, Col.WHITE)
            if (f0 < 0.1f) p.circle(x, y1, r + 14f + (0.1f - f0) * 120f, Col.alpha(palCol(pal, 0f), f0 * 10f), 8f)
            if (f0 > 0.9f) p.circle(x, y2, r + 14f + (f0 - 0.9f) * 120f, Col.alpha(palCol(pal, 0.5f), (1f - f0) * 10f), 8f)
        }
        7 -> {
            val seed = (t * 14f).toInt()
            val steps = 16
            var px = x; var py = y1 + r * 0.6f
            val c = palCol(pal, (t * 0.2f) % 1f)
            for (i in 1..steps) {
                val f = i / steps.toFloat()
                val nx = x + (if (i == steps) 0f else (noise(i, seed) - 0.5f) * 30f)
                val ny = y1 + r * 0.6f + f * (d - r * 1.2f)
                p.line(px, py, nx, ny, Col.alpha(c, 0.5f), 9f)
                p.line(px, py, nx, ny, c, 4f)
                p.line(px, py, nx, ny, Col.WHITE, 1.5f)
                px = nx; py = ny
            }
            for (b in 0..2) {
                val f = (t * 0.6f + b / 3f) % 1f
                p.circle(x + 22f * sin(t * 5f + b), y1 + r * 0.6f + f * (d - r * 1.2f), 6f, palCol(pal, f))
            }
        }
        8 -> {
            val nDots = 64
            val prog = (t * 0.22f) % 2f
            for (i in 0 until nDots) {
                val f = i / nDots.toFloat()
                val lit = if (prog < 1f) f < prog else f >= prog - 1f
                val q = track(i * total / nDots, x, y1, y2, tr)
                p.circle(q[0], q[1], if (lit) 7f else 3.5f, Col.alpha(palCol(pal, f), if (lit) 1f else 0.15f))
            }
        }
        else -> {
            val span = d + 2 * tr
            val ph = (t * 0.45f) % 2f
            val f = if (ph < 1f) ph else 2f - ph
            for (side in 0..1) {
                val ff = if (side == 0) f else 1f - f
                val yy = y1 - tr + ff * span
                val xx = x + (if (side == 0) -tr else tr)
                for (j in 0 until 8) p.line(xx, yy - 50f + j * 12.5f, xx, yy - 37.5f + j * 12.5f, Col.alpha(palCol(pal, side * 0.5f + j / 16f), 0.15f + j * 0.12f), 12f)
                p.circle(xx, yy + 50f, 8f, Col.WHITE)
            }
        }
    }
}

// ---- liste ----

private val LENS_PAL_NAMES = listOf("Ateş", "Buz", "Orman", "Gün batımı", "Okyanus", "Neon", "Altın", "Mor rüya", "Gökkuşağı", "Şeker")
private val LENS_GEN_FAMS = listOf("Dönen noktalar", "Kuyruklu yıldız", "Parlayan halka", "Işın demeti", "Dalga halka", "Yıldız yağmuru", "Dolan parçalar", "Spiral kollar", "Dönen çokgen", "Yanıp sönen LED")
private val LENS_NEW_FAMS = listOf("Nefes alma", "Dans", "Hızlı dönüş", "Yavaş dönüş", "Flaş")
private val LENS_OUTER_FAMS = listOf("Pist kovalamaca", "Çift yönlü pist", "Pist nefesi", "Yukarıdan aşağı tarama", "Yağmur", "Baloncuklar", "Pinpon topu", "Köprü yıldırımı", "Ardışık dolum", "Çift ışın")
private val LENS_OLD = listOf("Yok", "Halka", "Nabız", "Gökkuşağı", "Gözler", "Radar", "Yörünge", "Pil halkası", "Saat halkası", "Ses halkası", "Kıvılcım",
    "RGB LED çember", "Sıralı LED", "Komple LED kaplama", "RGB nefes", "Çift dönen halka", "Kesik çizgiler", "Renk dalgası",
    "Polis ışığı", "Neon tüp", "Ateş halkası", "Yıldız parıltısı", "Elektrik", "Çift yönlü kovalamaca", "Kalp atışı",
    "Disko", "Dalgalı halka", "Dolan halka", "Tik tak çizgileri", "Çift katman RGB")

private val RGB_PALS: List<Pair<String, IntArray>> = run {
    fun mono(c: Long) = intArrayOf(c.toInt(), blend(c.toInt(), 0xFFFFFFFF.toInt(), 0.45f), c.toInt())
    fun duo(a: Long, b: Long) = intArrayOf(a.toInt(), b.toInt())
    listOf(
        "RGB" to intArrayOf(0xFFFF1E1E.toInt(), 0xFF1EFF3C.toInt(), 0xFF2864FF.toInt()),
        "Kırmızı" to mono(0xFFFF2A2A), "Turuncu" to mono(0xFFFF8A1E), "Sarı" to mono(0xFFFFE01E), "Limon" to mono(0xFFC8FF1E),
        "Yeşil" to mono(0xFF1EFF4A), "Zümrüt" to mono(0xFF1EE69A), "Turkuaz" to mono(0xFF1EF0E0), "Camgöbeği" to mono(0xFF1EC8FF),
        "Gök mavisi" to mono(0xFF4AA8FF), "Mavi" to mono(0xFF2A5CFF), "Lacivert" to mono(0xFF3A3AFF), "İndigo" to mono(0xFF6A3AFF),
        "Mor" to mono(0xFFA03AFF), "Eflatun" to mono(0xFFD06AFF), "Pembe" to mono(0xFFFF4AC8), "Gül" to mono(0xFFFF4A7A),
        "Beyaz" to mono(0xFFFFFFFF), "Kırmızı-Mavi" to duo(0xFFFF2A2A, 0xFF2A5CFF), "Yeşil-Mor" to duo(0xFF1EFF4A, 0xFFA03AFF),
        "Sarı-Pembe" to duo(0xFFFFE01E, 0xFFFF4AC8), "Turkuaz-Pembe" to duo(0xFF1EF0E0, 0xFFFF4AC8), "Turuncu-Mor" to duo(0xFFFF8A1E, 0xFFA03AFF),
        "Gökkuşağı" to intArrayOf(0xFFFF3B30.toInt(), 0xFFFFD60A.toInt(), 0xFF32D74B.toInt(), 0xFF0A84FF.toInt(), 0xFFBF5AF2.toInt()),
        "Beyaz-Mavi" to duo(0xFFFFFFFF, 0xFF2A8CFF),
    )
}
private val RGB_FAMS = listOf("Parlayan halka (RGB)", "Neon tüp (RGB)", "Nefes alan halka (RGB)", "Flaş (RGB)")

private fun drawRgbRing(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float, dir: Float) {
    val g = style - 312
    val fam = g / 25; val pi = g % 25
    val pal = palette(env, n, RGB_PALS[pi].second)
    val R = r + 14f
    when (fam) {
        0 -> {
            val seg = 72
            for (i in 0 until seg) {
                val c = palCol(pal, i / seg.toFloat() + t * 0.15f * dir)
                val a = i * 360f / seg
                p.arc(x, y, R, a, 360f / seg + 0.8f, Col.alpha(c, 0.13f), 34f)
                p.arc(x, y, R, a, 360f / seg + 0.8f, Col.alpha(c, 0.3f), 20f)
                p.arc(x, y, R, a, 360f / seg + 0.8f, c, 9f)
            }
            p.circle(x, y, R, Col.alpha(Col.WHITE, 0.55f), 2.5f)
        }
        1 -> {
            val segs = 6; val span = 360f / segs
            val flick = if (noise((t * 9f).toInt(), n + pi) > 0.9f) 0.35f else 1f
            for (i in 0 until segs) {
                val a0 = i * span + 6f + t * 8f * dir
                val c = palCol(pal, i / segs.toFloat() + t * 0.05f)
                p.arc(x, y, R, a0, span - 14f, Col.alpha(0xFF2A2A30.toInt(), 0.9f), 17f)
                p.arc(x, y, R, a0, span - 14f, Col.alpha(c, 0.22f * flick), 32f)
                p.arc(x, y, R, a0, span - 14f, Col.alpha(c, 0.9f * flick), 11f)
                p.arc(x, y, R, a0, span - 14f, Col.alpha(Col.WHITE, 0.85f * flick), 3.5f)
            }
        }
        2 -> {
            val k = 0.5f + 0.5f * sin(t * 1.8f + n * 0.8f)
            val c = palCol(pal, t * 0.08f)
            val rr = R - 6f + k * 14f
            p.circle(x, y, r, Col.alpha(c, 0.06f + 0.2f * k))
            for (w in 4 downTo 1) p.circle(x, y, rr, Col.alpha(c, 0.07f * (5 - w) * (0.5f + k)), 7f * w + 8f * k)
            p.circle(x, y, rr, c, 5f + 6f * k)
            p.circle(x, y, rr, Col.alpha(Col.WHITE, 0.7f), 2f)
        }
        3 -> {
            val rate = 1.1f
            val ph = (t * rate + n * 0.25f) % 1f
            val idx = (t * rate + n * 0.25f).toInt()
            val c = palCol(pal, idx * 0.27f)
            val a = kotlin.math.exp(-ph * 4.5f)
            p.circle(x, y, R, Col.alpha(c, 0.14f), 6f)
            for (w in 3 downTo 1) p.circle(x, y, R + ph * 26f, Col.alpha(c, a * 0.18f * (4 - w)), 12f * w + 8f)
            p.circle(x, y, R, Col.alpha(c, 0.25f + 0.75f * a), 10f)
            p.circle(x, y, R, Col.alpha(Col.WHITE, a), 3.5f)
        }
    }
}

private val RGB_FAMS2 = listOf("Çift halka (RGB)", "Dönen neon tüp (RGB)", "Çift neon tüp (RGB)", "Nefes alan çift halka (RGB)", "Nabız dalgası (RGB)", "Flaş parlaması (RGB)", "Strobo (RGB)", "Kuyruklu ışık (RGB)")

private fun drawRgbRing2(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float, dir: Float) {
    val g = style - 412
    val fam = g / 25; val pi = g % 25
    val pal = palette(env, n, RGB_PALS[pi].second)
    val R = r + 14f
    fun band(rr: Float, a0: Float, span: Float, c: Int, w: Float, al: Float = 1f) {
        p.arc(x, y, rr, a0, span, Col.alpha(c, 0.2f * al), w * 3f)
        p.arc(x, y, rr, a0, span, Col.alpha(c, 0.9f * al), w)
        p.arc(x, y, rr, a0, span, Col.alpha(Col.WHITE, 0.7f * al), kotlin.math.max(1.5f, w * 0.3f))
    }
    when (fam) {
        0 -> {
            val seg = 40
            for (i in 0 until seg) {
                val a = i * 360f / seg
                band(R, a, 360f / seg + 0.8f, palCol(pal, i / seg.toFloat() + t * 0.2f * dir), 8f)
                band(R - 20f, a, 360f / seg + 0.8f, palCol(pal, i / seg.toFloat() - t * 0.2f * dir + 0.5f), 5f, 0.85f)
            }
        }
        1 -> {
            p.circle(x, y, R, Col.alpha(0xFF2A2A30.toInt(), 0.85f), 13f)
            val head = t * 140f * dir + n * 50f
            for (i in 0 until 14) {
                val al = 1f - i / 14f
                band(R, head - i * 9f * dir - 8f, 9f, palCol(pal, i * 0.04f + t * 0.1f), 9f, al)
            }
        }
        2 -> {
            val flick = if (noise((t * 8f).toInt(), n + pi) > 0.88f) 0.3f else 1f
            for (i in 0 until 4) band(R, i * 90f + 8f + t * 10f * dir, 70f, palCol(pal, i / 4f), 10f, flick)
            for (i in 0 until 3) band(R - 22f, i * 120f + 10f - t * 18f * dir, 95f, palCol(pal, i / 3f + 0.5f), 6f, 0.9f)
        }
        3 -> {
            val k = 0.5f + 0.5f * sin(t * 1.7f + n * 0.9f)
            val c1 = palCol(pal, t * 0.07f); val c2 = palCol(pal, t * 0.07f + 0.5f)
            p.circle(x, y, R + k * 10f, Col.alpha(c1, 0.12f + 0.12f * k), 24f)
            p.circle(x, y, R + k * 10f, c1, 5f + 4f * k)
            p.circle(x, y, R - 18f - k * 10f, Col.alpha(c2, 0.12f + 0.12f * (1 - k)), 20f)
            p.circle(x, y, R - 18f - k * 10f, c2, 4f + 4f * (1 - k))
        }
        4 -> {
            p.circle(x, y, R, Col.alpha(palCol(pal, 0f), 0.35f), 4f)
            for (i in 0 until 3) {
                val k = (t * 0.5f + i / 3f + n * 0.17f) % 1f
                p.circle(x, y, R + k * 55f, Col.alpha(palCol(pal, i / 3f + t * 0.1f), (1 - k) * 0.9f), 6f * (1 - k) + 2f)
            }
            p.circle(x, y, R, Col.alpha(Col.WHITE, 0.5f), 2f)
        }
        5 -> {
            val ph = (t * 1.0f + n * 0.3f) % 1f
            val idx = (t * 1.0f + n * 0.3f).toInt()
            val c = palCol(pal, idx * 0.31f)
            val a = kotlin.math.exp(-ph * 4f)
            p.circle(x, y, R, Col.alpha(c, 0.2f + 0.8f * a), 8f)
            p.circle(x, y, R + 6f, Col.alpha(c, 0.5f * a), 16f)
            p.circle(x, y, R + 14f, Col.alpha(c, 0.25f * a), 24f)
            p.circle(x, y, R, Col.alpha(Col.WHITE, a), 3f)
        }
        6 -> {
            val cyc = (t * 4f + n * 0.5f).toInt()
            val c = palCol(pal, cyc * 0.23f)
            val on = cyc % 2
            band(R, 0f + on * 180f, 175f, c, 10f)
            band(R, 180f - on * 180f, 175f, Col.alpha(c, 0.25f), 5f, 0.5f)
        }
        7 -> {
            val head = t * 210f * dir + n * 70f
            p.circle(x, y, R, Col.alpha(palCol(pal, 0f), 0.14f), 5f)
            for (i in 0 until 40) {
                val al = 1f - i / 40f
                band(R, head - i * 4f * dir, 5f, palCol(pal, i * 0.02f + t * 0.12f), 8f * (0.4f + 0.6f * al), al * al)
            }
            val ha = head * 0.0174533f
            p.circle(x + cos(ha) * R, y + sin(ha) * R, 9f, Col.WHITE)
        }
    }
}

private fun buildLensList(): Triple<IntArray, List<String>, List<String>> {
    val ids = ArrayList<Int>(); val names = ArrayList<String>(); val groups = ArrayList<String>()
    for (i in LENS_OLD.indices) if (i != 17 && i != 26) { ids.add(i); names.add(LENS_OLD[i]); groups.add("Klasik") }
    for (f in LENS_GEN_FAMS.indices) if (f != 4) for (pi in 0 until 10) { ids.add(30 + f * 10 + pi); names.add("${LENS_PAL_NAMES[pi]} · ${LENS_GEN_FAMS[f]}"); groups.add(LENS_GEN_FAMS[f]) }
    for (f in LENS_NEW_FAMS.indices) for (pi in 0 until 10) { ids.add(130 + f * 10 + pi); names.add("${LENS_PAL_NAMES[pi]} · ${LENS_NEW_FAMS[f]}"); groups.add(LENS_NEW_FAMS[f]) }
    for (k in LENS_VEHICLES.indices) { ids.add(180 + k); names.add("${LENS_VEHICLES[k]} · her kameranın etrafında"); groups.add("Araçlar · her kameranın etrafında") }
    for (k in LENS_VEHICLES.indices) { ids.add(196 + k); names.add("${LENS_VEHICLES[k]} · iki kamerayı dolaşır"); groups.add("Araçlar · iki kamerayı dolaşır") }
    for (f in LENS_OUTER_FAMS.indices) for (pi in 0 until 10) { ids.add(212 + f * 10 + pi); names.add("${LENS_PAL_NAMES[pi]} · ${LENS_OUTER_FAMS[f]}"); groups.add("${LENS_OUTER_FAMS[f]} (iki kamera birlikte)") }
    for (f in RGB_FAMS.indices) for (pi in RGB_PALS.indices) { ids.add(312 + f * 25 + pi); names.add("${RGB_PALS[pi].first} · ${RGB_FAMS[f]}"); groups.add(RGB_FAMS[f]) }
    for (f in RGB_FAMS2.indices) for (pi in RGB_PALS.indices) { ids.add(412 + f * 25 + pi); names.add("${RGB_PALS[pi].first} · ${RGB_FAMS2[f]}"); groups.add(RGB_FAMS2[f]) }
    return Triple(ids.toIntArray(), names, groups)
}
private val LENS_LIST = buildLensList()
/** Listedeki sıra -> süsün iç numarası. */
val LENS_IDS: IntArray get() = LENS_LIST.first
val LENS_STYLES: List<String> get() = LENS_LIST.second
/** Listedeki her süsün ait olduğu grup (ayar ekranında başlık olarak gösterilir). */
val LENS_GROUPS: List<String> get() = LENS_LIST.third

private fun dot(p: Painter, x: Float, y: Float, r: Float, a: Float, rad: Float, color: Int, size: Float) =
    p.circle(x + cos(a) * rad, y + sin(a) * rad, size, color)

private val PALS: List<IntArray> = listOf(
    longArrayOf(0xFFFF3B30, 0xFFFF9500, 0xFFFFD60A), longArrayOf(0xFFFFFFFF, 0xFF64D2FF, 0xFF0A84FF),
    longArrayOf(0xFF1E8E3E, 0xFF32D74B, 0xFFB8F5A0), longArrayOf(0xFFFF9F0A, 0xFFFF375F, 0xFFBF5AF2),
    longArrayOf(0xFF0A84FF, 0xFF64D2FF, 0xFF30D5C8), longArrayOf(0xFFFF2D95, 0xFF00F0FF, 0xFFFF2D95),
    longArrayOf(0xFFFFD60A, 0xFFFF9F0A, 0xFFFFF3B0), longArrayOf(0xFF7B2FF7, 0xFFBF5AF2, 0xFFFF6AD5),
    longArrayOf(0xFFFF3B30, 0xFFFFD60A, 0xFF32D74B, 0xFF0A84FF, 0xFFBF5AF2), longArrayOf(0xFFFF8FB8, 0xFFFFFFFF, 0xFF8FE9FF),
).map { a -> IntArray(a.size) { a[it].toInt() } }
private fun palCol(pal: IntArray, k: Float): Int {
    val f = (((k % 1f) + 1f) % 1f) * pal.size
    val i = f.toInt() % pal.size; val j = (i + 1) % pal.size; val m = f - f.toInt()
    fun ch(sh: Int) = (((pal[i] shr sh and 255) * (1 - m) + (pal[j] shr sh and 255) * m).toInt() and 255) shl sh
    return ch(24) or ch(16) or ch(8) or ch(0)
}
private fun drawGen(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float, dir: Float) {
    val g = style - 30
    val pal = palette(env, n, PALS[g % 10])
    val tp = 2 * PI.toFloat()
    when (g / 10) {
        0 -> for (i in 0 until 24) {
            val a = i * tp / 24 + t * 1.2f * dir
            dot(p, x, y, r, a, r + 16, palCol(pal, i / 24f + t * 0.1f), 6f + 3f * sin(t * 3 + i))
        }
        1 -> for (c in 0..1) for (j in 0 until 26) {
            val a = t * 3f * dir + c * PI.toFloat() - j * 0.07f
            dot(p, x, y, r, a, r + 16, Col.alpha(palCol(pal, j / 26f), 1f - j / 26f), 11f - j * 0.38f)
        }
        2 -> {
            val k = 0.5f + 0.5f * sin(t * 2f + n)
            for (w in 3 downTo 1) p.circle(x, y, r + 14, Col.alpha(palCol(pal, k), 0.10f * (4 - w) + 0.05f), 8f * w + 6f * k)
            p.circle(x, y, r + 14, Col.alpha(Col.WHITE, 0.9f), 3f)
        }
        3 -> for (i in 0 until 48) {
            val a = i * tp / 48
            val l = 8f + 26f * abs(sin(t * 2f + i * 0.5f))
            p.line(x + cos(a) * (r + 6), y + sin(a) * (r + 6), x + cos(a) * (r + 6 + l), y + sin(a) * (r + 6 + l), palCol(pal, i / 48f + t * 0.1f), 5f)
        }
        4 -> for (ring in 0..1) {
            var px = x + r + 16; var py = y
            for (i in 1..80) {
                val a = i * tp / 80
                val rr = r + 14 + ring * 14 + 7f * sin(a * (6 + ring * 3) + t * 3f * (if (ring == 0) 1 else -1))
                val nx = x + cos(a) * rr; val ny = y + sin(a) * rr
                p.line(px, py, nx, ny, palCol(pal, i / 80f + ring * 0.5f), 5f); px = nx; py = ny
            }
        }
        5 -> for (i in 0 until 22) {
            val k = (t * 0.8f + noise(i, n)) % 1f
            val a = noise(i, n + 5) * tp
            dot(p, x, y, r, a, r + 8 + k * 42, Col.alpha(palCol(pal, noise(i, 2)), 1 - k), 6f * (1 - k) + 1.5f)
        }
        6 -> {
            val head = (t * 3f).toInt() % 14
            for (i in 0 until 12) p.arc(x, y, r + 14, i * 30f - 90f, 26f, Col.alpha(palCol(pal, i / 12f), if (i <= head) 1f else 0.12f), 16f)
        }
        7 -> for (arm in 0 until 3) for (j in 0 until 22) {
            val a = arm * tp / 3 + j * 0.13f + t * 1.5f * dir
            dot(p, x, y, r, a, r + 8 + j * 1.6f, Col.alpha(palCol(pal, j / 22f), j / 22f), 2.5f + j * 0.2f)
        }
        8 -> for (poly in 0..1) {
            val sides = 5 + poly
            val rot = t * (0.8f + poly * 0.4f) * dir * (if (poly == 0) 1 else -1)
            val rr = r + 20 + poly * 12
            for (i in 0 until sides) {
                val a1 = rot + i * tp / sides; val a2 = rot + (i + 1) * tp / sides
                p.line(x + cos(a1) * rr, y + sin(a1) * rr, x + cos(a2) * rr, y + sin(a2) * rr, palCol(pal, i / sides.toFloat() + poly * 0.5f), 5f)
                p.circle(x + cos(a1) * rr, y + sin(a1) * rr, 5f, Col.WHITE)
            }
        }
        else -> for (ring in 0..1) for (i in 0 until 36) {
            val on = (i + (t * 6f).toInt() + ring) % 2 == 0
            dot(p, x, y, r, i * tp / 36, r + 10 + ring * 14, Col.alpha(palCol(pal, i / 36f + ring * 0.5f), if (on) 1f else 0.15f), 5f)
        }
    }
}
private fun drawLensExtra(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float, dir: Float) {
    if (style >= 30) { drawGen(p, env, style, x, y, r, n, t, dir); return }
    val tp = 2 * PI.toFloat()
    when (style) {
        11 -> for (i in 0 until 48) dot(p, x, y, r, i * tp / 48, r + 16, hsv((i / 48f + t * 0.3f) % 1f), 7f)
        12 -> for (i in 0 until 40) {
            val head = (t * 14f + n * 20) % 40
            val d = ((head - i) % 40 + 40) % 40
            val c = lensCol(env, n, i / 40f)
            dot(p, x, y, r, i * tp / 40, r + 16, if (d < 10) Col.alpha(c, 1f - d / 10f) else Col.alpha(c, 0.12f), if (d < 1) 10f else 7f)
        }
        13 -> {
            val k = 0.55f + 0.25f * sin(t * 3f)
            p.circle(x, y, r, Col.alpha(lensCol(env, n, 0f), k))
            for (i in 0 until 36) dot(p, x, y, r, i * tp / 36, r + 12, hsv((i / 36f + t * 0.4f) % 1f), 8f)
        }
        14 -> {
            val k = 0.5f + 0.5f * sin(t * 2.2f)
            for (i in 0 until 36) p.arc(x, y, r + 14, i * 10f, 10.5f, hsv((i / 36f + t * 0.15f) % 1f), 8f + 14f * k)
        }
        15 -> {
            for (i in 0 until 3) p.arc(x, y, r + 10, t * 120 + i * 120f, 80f, lensCol(env, n, i / 3f), 10f)
            for (i in 0 until 3) p.arc(x, y, r + 28, -t * 160 + i * 120f, 80f, lensCol(env, n, 0.5f + i / 3f), 10f)
        }
        16 -> for (i in 0 until 16) p.arc(x, y, r + 16, t * 70 + i * 22.5f, 13f, lensCol(env, n, i / 16f), 14f)
        17 -> for (i in 0 until 60) {
            val v = 0.5f + 0.5f * sin(t * 4f - i * 0.35f)
            p.arc(x, y, r + 14, i * 6f, 6.5f, Col.alpha(lensCol(env, n, i / 60f), 0.1f + 0.9f * v), 8f + 10f * v)
        }
        18 -> {
            val on = (t * 5f).toInt() % 2 == 0
            val a = if (on) 0f else 180f
            p.arc(x, y, r + 14, a + 90, 180f, Col.alpha(Col.RED, if (on) 1f else 0.15f), 18f)
            p.arc(x, y, r + 14, a + 270, 180f, Col.alpha(Col.BLUE, if (on) 0.15f else 1f), 18f)
        }
        19 -> {
            val fl = if (sin(t * 23f + n) > 0.93f) 0.6f else 1f
            val c = lensCol(env, n, 0f)
            p.circle(x, y, r + 14, Col.alpha(c, 0.12f * fl), 34f)
            p.circle(x, y, r + 14, Col.alpha(c, 0.3f * fl), 20f)
            p.circle(x, y, r + 14, Col.alpha(Col.WHITE, 0.95f * fl), 5f)
        }
        20 -> for (i in 0 until 40) {
            val k = (t * 1.6f + noise(i, n + 9)) % 1f
            val a = i * tp / 40
            val col = if (k < 0.4f) Col.YELLOW else if (k < 0.7f) Col.ORANGE else Col.RED
            dot(p, x, y, r, a, r + 6 + k * 34, Col.alpha(col, 1 - k), 9f * (1 - k) + 2f)
        }
        21 -> for (i in 0 until 12) {
            val a = i * tp / 12
            val v = (0.5f + 0.5f * sin(t * 3f + i * 1.7f)).coerceIn(0f, 1f)
            val cx = x + cos(a) * (r + 18); val cy = y + sin(a) * (r + 18)
            val c = Col.alpha(lensCol(env, n, i / 12f), 0.3f + 0.7f * v); val l = 6f + 14f * v
            p.line(cx - l, cy, cx + l, cy, c, 4f); p.line(cx, cy - l, cx, cy + l, c, 4f)
            p.circle(cx, cy, 4f, Col.WHITE)
        }
        22 -> {
            val seg = 72
            var px = x + (r + 14); var py = y
            val c = lensCol(env, n, 0f)
            val seed = (t * 12).toInt()
            for (i in 1..seg) {
                val a = i * tp / seg
                val j = if (i == seg) 0f else (noise(i, seed + n * 50) - 0.5f) * 22f
                val nx = x + cos(a) * (r + 14 + j); val ny = y + sin(a) * (r + 14 + j)
                p.line(px, py, nx, ny, c, 4f)
                p.line(px, py, nx, ny, Col.alpha(Col.WHITE, 0.7f), 1.5f)
                px = nx; py = ny
            }
        }
        23 -> for (i in 0 until 40) {
            val head = (t * 12f) % 40
            val d1 = ((head - i) % 40 + 40) % 40
            val d2 = ((i - (40 - head)) % 40 + 40) % 40
            val v = maxOf(if (d1 < 8) 1f - d1 / 8f else 0f, if (d2 < 8) 1f - d2 / 8f else 0f)
            dot(p, x, y, r, i * tp / 40, r + 16, Col.alpha(lensCol(env, n, i / 40f), 0.12f + 0.88f * v), 7f + 3f * v)
        }
        24 -> {
            val ph = (t * 1.1f) % 1f
            val b = if (ph < 0.12f) ph / 0.12f else if (ph < 0.25f) 1f - (ph - 0.12f) / 0.13f
                else if (ph < 0.37f) (ph - 0.25f) / 0.12f * 0.8f else if (ph < 0.55f) 0.8f * (1f - (ph - 0.37f) / 0.18f) else 0f
            p.circle(x, y, r + 12 + b * 12, Col.alpha(lensCol(env, n, 0f), 0.25f + 0.75f * b), 8f + 10f * b)
        }
        25 -> for (i in 0 until 24) {
            val f = (t * 6f + noise(i, n)).toInt()
            dot(p, x, y, r, i * tp / 24, r + 16, hsv(noise(i, f + n * 7)), 9f)
        }
        26 -> {
            val seg = 90
            var px = x + (r + 16 + 8 * sin(t * 4f)); var py = y
            for (i in 1..seg) {
                val a = i * tp / seg
                val rr = r + 16 + 9 * sin(a * 8 + t * 4f)
                val nx = x + cos(a) * rr; val ny = y + sin(a) * rr
                p.line(px, py, nx, ny, lensCol(env, n, i / seg.toFloat()), 6f)
                px = nx; py = ny
            }
        }
        27 -> {
            val k = (t * 0.35f + n * 0.5f) % 2f
            val fill = if (k < 1f) k else 2f - k
            p.arc(x, y, r + 14, 0f, 360f, Col.alpha(Col.WHITE, 0.1f), 14f)
            if (k < 1f) p.arc(x, y, r + 14, -90f, 360f * fill, lensCol(env, n, 0f), 14f)
            else p.arc(x, y, r + 14, -90f + 360f * (1 - fill), 360f * fill, lensCol(env, n, 0f), 14f)
        }
        28 -> {
            val sec = (t * 4f).toInt() % 60
            for (i in 0 until 60) {
                val a = i * tp / 60 - PI.toFloat() / 2
                val big = i % 5 == 0
                val on = i == sec
                val r1 = r + 8; val r2 = r + (if (big) 26 else 18) + (if (on) 8 else 0)
                p.line(x + cos(a) * r1, y + sin(a) * r1, x + cos(a) * r2, y + sin(a) * r2,
                    if (on) lensCol(env, n, 0f) else Col.alpha(Col.WHITE, if (big) 0.7f else 0.35f), if (big) 5f else 3f)
            }
        }
        else -> {
            for (i in 0 until 36) p.arc(x, y, r + 10, i * 10f + t * 100, 10.5f, hsv((i / 36f + t * 0.2f) % 1f), 9f)
            for (i in 0 until 36) p.arc(x, y, r + 26, -i * 10f - t * 140, 10.5f, hsv((i / 36f - t * 0.2f + 0.5f) % 1f), 9f)
        }
    }
}

fun drawLenses(p: Painter, env: Env, position: Int) {
    drawLensesBase(p, env, position)
    if (env.get("lens.ses", "0") == "1" && env.get("lens.acik", "1") != "0") soundRings(p, env)
}

/** "Sese tepki ver" açıkken seçili süsün üstüne müziğin ritmiyle atan halkalar. */
private fun soundRings(p: Painter, env: Env) {
    val sp = env.spectrum() ?: return
    val lvl = (0 until 16).map { sp[it.coerceAtMost(sp.size - 1)] }.average().toFloat()
    val bass = (0 until 4).map { sp[it.coerceAtMost(sp.size - 1)] }.average().toFloat()
    val (x, y1, y2) = Panel.lenses(env)
    val r = Panel.lensRadius(env)
    val t = env.uptime() / 1000f
    for (y in floatArrayOf(y1, y2)) {
        for (k in 0 until 3) {
            val rr = r + 6f + k * 9f + bass * 26f * (k + 1) * 0.5f
            p.circle(x, y, rr, Col.alpha(hsv((t * 0.1f + k * 0.12f) % 1f), (0.25f + lvl * 0.7f) / (k + 1)), 3f + bass * 7f)
        }
        for (i in 0 until 24) {
            val a = i * 2 * PI.toFloat() / 24f + t * 0.4f
            val v = sp[(i * 2).coerceAtMost(sp.size - 1)]
            p.line(x + cos(a) * (r + 8f), y + sin(a) * (r + 8f), x + cos(a) * (r + 8f + v * 46f), y + sin(a) * (r + 8f + v * 46f), hsv(i / 24f), 3f)
        }
    }
}

private fun drawLensesBase(p: Painter, env: Env, position: Int) {
    val style = LENS_IDS.getOrElse(position) { 0 }
    if (style <= 0) return
    val (x, y1, y2) = Panel.lenses(env)
    val r = Panel.lensRadius(env)
    val t0 = env.uptime() / 1000f
    if (style in 196..311) { drawPanelLevel(p, env, style, x, y1, y2, r, t0); return }
    for ((n, y) in floatArrayOf(y1, y2).withIndex()) {
        val (t, dir) = lensTime(env, n, t0)
        when (style) {
            1 -> p.circle(x, y, r + 8, env.accent, 8f)
            2 -> for (i in 0..2) {
                val k = (t * 0.7f + i / 3f) % 1f
                p.circle(x, y, r + k * 34, Col.alpha(env.accent, 1 - k), 6f)
            }
            3 -> for (i in 0 until 36) p.arc(x, y, r + 12, i * 10f + t * 90, 10.5f, hsv(i / 36f), 14f)
            4 -> {
                p.circle(x, y, r + 30, Col.WHITE, 40f)
                val a = t * 1.7f + n * 0.3f
                p.circle(x + cos(a) * (r + 24), y + sin(a * 0.8f) * (r + 24), 20f, Col.BG)
            }
            5 -> for (i in 0 until 12) p.arc(x, y, r + 14, t * 160 - i * 12 + n * 180, 12f, Col.alpha(Col.GREEN, 1 - i / 12f), 18f)
            6 -> for (i in 0 until 6) {
                val a = t * (1.5f + n * 0.4f) + i * PI.toFloat() / 3
                p.circle(x + cos(a) * (r + 18), y + sin(a) * (r + 18), 10f, Col.ACCENTS[i % 7])
            }
            7 -> {
                val b = env.battery()
                p.arc(x, y, r + 12, 0f, 360f, Col.DARK, 12f)
                p.arc(x, y, r + 12, -90f, b.level * 3.6f, if (b.charging) Col.GREEN else env.accent, 12f)
            }
            8 -> {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = env.now() }
                val frac = if (n == 0) (c.get(java.util.Calendar.HOUR) * 60 + c.get(java.util.Calendar.MINUTE)) / 720f
                else (c.get(java.util.Calendar.MINUTE) * 60 + c.get(java.util.Calendar.SECOND)) / 3600f
                p.arc(x, y, r + 12, 0f, 360f, Col.DARK, 12f)
                p.arc(x, y, r + 12, -90f, frac * 360, env.accent, 12f)
            }
            9 -> {
                val s = env.spectrum()
                for (i in 0 until 32) {
                    val v = s?.getOrNull((i + n * 7) % s.size) ?: (0.3f + 0.3f * sin(t * 6 + i))
                    val a = i * PI.toFloat() / 16
                    p.line(x + cos(a) * (r + 6), y + sin(a) * (r + 6), x + cos(a) * (r + 8 + v * 34), y + sin(a) * (r + 8 + v * 34), hsv(i / 32f), 7f)
                }
            }
            10 -> for (i in 0 until 14) {
                val k = (t * 1.3f + noise(i, n)) % 1f
                val a = noise(i, n + 3) * 2 * PI.toFloat()
                p.circle(x + cos(a) * (r + 6 + k * 36), y + sin(a) * (r + 6 + k * 36), 6 * (1 - k) + 1, Col.alpha(Col.YELLOW, 1 - k))
            }
            in 180..195 -> {
                val rr = r + 30f
                val a0 = t * 0.9f * dir + n * 1.0f
                drawVehicle(p, env, n, style - 180, { back -> val a = a0 - dir * back / rr; floatArrayOf(x + cos(a) * rr, y + sin(a) * rr, a + dir * HALF_PI) }, t)
            }
            in 312..411 -> drawRgbRing(p, env, style, x, y, r, n, t, dir)
            in 412..611 -> drawRgbRing2(p, env, style, x, y, r, n, t, dir)
            in 130..179 -> drawGen2(p, env, style, x, y, r, n, t, dir)
            else -> drawLensExtra(p, env, style, x, y, r, n, t, dir)
        }
    }
}

