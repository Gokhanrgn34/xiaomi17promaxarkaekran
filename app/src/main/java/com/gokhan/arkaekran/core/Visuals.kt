package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAU = (2 * PI).toFloat()

/** İki nokta arasına kıvrımlı şimşek çizer. */
internal fun bolt(p: Painter, x1: Float, y1: Float, x2: Float, y2: Float, seed: Int, color: Int, width: Float) {
    val steps = 9
    val dx = x2 - x1
    val dy = y2 - y1
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    var px = x1
    var py = y1
    for (i in 1..steps) {
        val k = i / steps.toFloat()
        val j = if (i == steps) 0f else (noise(seed, i) - 0.5f) * len * 0.22f
        val x = x1 + dx * k + nx * j
        val y = y1 + dy * k + ny * j
        p.line(px, py, x, y, Col.alpha(color, 0.35f), width * 3)
        p.line(px, py, x, y, color, width)
        px = x; py = y
    }
}

/** Parlayan küre (üst üste soluk daireler). */
internal fun glow(p: Painter, cx: Float, cy: Float, r: Float, color: Int, strength: Float = 1f) {
    for (k in 8 downTo 0) p.circle(cx, cy, r * (0.35f + k * 0.09f), Col.alpha(color, strength * (0.05f + 0.06f * (8 - k) / 8f)))
}

/** Gelişmiş şarj animasyonları (şekil numarası 16'dan başlar). */
private val bx = FloatArray(90)
private val by = FloatArray(90)
private val bvx = FloatArray(90)
private val bvy = FloatArray(90)
private var ballsReady = false
private var ballsAt = 0f

internal fun drawMoreCharge(p: Painter, shape: Int, pal: Int, cx: Float, cy: Float, level: Float, t: Float, tilt: Float, tiltY: Float, main: Int) {
    fun col(i: Float) = Charge.color(pal, i, t)
    when (shape) {
        16 -> { // Plazma küresi
            glow(p, cx, cy, 210f, main, 1.2f)
            p.circle(cx, cy, 150f, Col.alpha(Col.BG, 0.65f))
            p.circle(cx, cy, 150f, Col.alpha(main, 0.8f), 5f)
            val seed = (t * 9).toInt()
            for (i in 0 until 5) {
                val a = noise(i, seed) * TAU
                bolt(p, cx, cy, cx + cos(a) * 146, cy + sin(a) * 146, i * 31 + seed, col(i / 5f), 3f)
            }
            p.circle(cx, cy, 22f, Col.WHITE)
            p.arc(cx, cy, 185f, -90f, 360f * level, col(0.3f), 14f)
            p.arc(cx, cy, 185f, -90f + 360f * level, 360f * (1 - level), Col.DARK, 14f)
        }
        17 -> { // Enerji çekirdeği: dönen altıgen halkalar
            for (ring in 0 until 3) {
                val r = 70f + ring * 55f
                val lit = ((level * 6 * 3) - ring * 6).coerceIn(0f, 6f)
                for (s in 0 until 6) {
                    val a0 = s * TAU / 6 + t * (0.5f - ring * 0.35f)
                    val a1 = a0 + TAU / 6 * 0.86f
                    p.line(cx + cos(a0) * r, cy + sin(a0) * r, cx + cos(a1) * r, cy + sin(a1) * r, if (s < lit) col(ring / 3f + s / 18f) else 0xFF242428.toInt(), 22f)
                }
            }
            glow(p, cx, cy, 70f + 20f * abs(sin(t * 3)), main)
            p.circle(cx, cy, 26f, Col.WHITE)
        }
        18 -> { // DNA sarmalı
            val top = cy - 210
            val bottom = cy + 210
            val fillY = bottom - level * (bottom - top)
            var y = top
            while (y <= bottom) {
                val a = (y - top) / 46f + t * 2.2f
                val x1 = cx + sin(a) * 90
                val x2 = cx - sin(a) * 90
                val on = y >= fillY
                if (cos(a) > -0.2f && (y - top).toInt() % 24 < 12) p.line(x1, y, x2, y, if (on) Col.alpha(col(y / 500f), 0.8f) else 0xFF2A2A2E.toInt(), 5f)
                p.circle(x1, y, 8f + 4f * cos(a), if (on) col(y / 500f) else 0xFF3A3A40.toInt())
                p.circle(x2, y, 8f - 4f * cos(a), if (on) col(y / 500f + 0.5f) else 0xFF3A3A40.toInt())
                y += 6f
            }
        }
        19 -> { // Galaksi
            val n = (80 + level * 420).toInt()
            for (i in 0 until n) {
                val arm = i % 3
                val d = (i / 3f) / (n / 3f)
                val a = arm * TAU / 3 + d * 5.5f + t * 0.35f * (1.2f - d)
                val r = 14 + d * 205
                val jx = (noise(i, 1) - 0.5f) * 26 * d
                val jy = (noise(i, 2) - 0.5f) * 26 * d
                p.circle(cx + cos(a) * r + jx, cy + sin(a) * r * 0.9f + jy, 1.5f + noise(i, 3) * 3.5f, Col.alpha(col(d), 0.4f + 0.6f * noise(i, 4)))
            }
            glow(p, cx, cy, 70f, Col.WHITE, 1.4f)
        }
        20 -> { // Pil hücreleri
            p.rect(cx - 120, cy - 190, 240f, 380f, Col.WHITE, 30f, 10f)
            p.rect(cx - 40, cy - 214, 80f, 22f, Col.WHITE, 8f)
            for (c in 0 until 5) {
                val y = cy + 150 - c * 70f
                val f = (level * 5 - c).coerceIn(0f, 1f)
                p.rect(cx - 100, y - 30, 200f, 60f, 0xFF1E1E22.toInt(), 12f)
                if (f > 0) {
                    p.rect(cx - 100, y - 30, 200f * (0.35f + 0.65f * f), 60f, col(c / 5f), 12f)
                    p.rect(cx - 96, y - 26, 190f * (0.35f + 0.65f * f), 14f, Col.alpha(Col.WHITE, 0.25f), 8f)
                }
                if (f in 0.01f..0.99f) for (s in 0 until 3) p.circle(cx - 100 + 200f * ((t * 1.3f + s / 3f) % 1f), y + (noise(s, c) - 0.5f) * 40, 4f, Col.WHITE)
            }
            for (i in 0 until 3) {
                val k = (t * 0.8f + i / 3f) % 1f
                p.poly(floatArrayOf(cx + 150, cy + 150 - k * 300, cx + 135, cy + 175 - k * 300, cx + 165, cy + 175 - k * 300), Col.alpha(main, 1 - k))
            }
        }
        21 -> { // Devre kartı
            val chip = 90f
            val tracks = 12
            for (i in 0 until tracks) {
                val a = i * TAU / tracks
                val on = i < level * tracks + 0.5f
                val ex = cx + cos(a) * 205
                val ey = cy + sin(a) * 205
                val mx = cx + cos(a) * 125
                val my = cy + sin(a) * 125
                val c = if (on) col(i / tracks.toFloat()) else 0xFF2A2A2E.toInt()
                p.line(cx + cos(a) * chip * 0.8f, cy + sin(a) * chip * 0.8f, mx, my, c, 6f)
                p.line(mx, my, ex, ey + (if (i % 2 == 0) 0 else 0).toFloat(), c, 6f)
                p.circle(ex, ey, 10f, c)
                if (on) {
                    val k = (t * 0.9f + noise(i)) % 1f
                    p.circle(ex + (cx - ex) * k, ey + (cy - ey) * k, 6f, Col.WHITE)
                }
            }
            p.rect(cx - chip, cy - chip, chip * 2, chip * 2, 0xFF1C1C20.toInt(), 18f)
            p.rect(cx - chip, cy - chip, chip * 2, chip * 2, main, 18f, 5f)
            for (i in 0 until 6) { p.line(cx - chip + 18 + i * 29, cy - chip, cx - chip + 18 + i * 29, cy - chip - 14, main, 5f); p.line(cx - chip + 18 + i * 29, cy + chip, cx - chip + 18 + i * 29, cy + chip + 14, main, 5f) }
        }
        22 -> { // Hologram silindir
            val h = 300f
            val base = cy + 150
            val layers = 26
            for (i in 0 until layers) {
                val y = base - i * h / layers + (t * 30 % (h / layers))
                val k = (base - y) / h
                if (k < 0 || k > 1) continue
                val on = k <= level
                val a = if (on) 0.85f else 0.15f
                p.arc(cx, y, 120f, 0f, 360f, Col.alpha(if (on) col(k) else Col.WHITE, a), 4f)
            }
            p.rect(cx - 150, base + 20, 300f, 10f, Col.alpha(main, 0.7f), 5f)
            p.line(cx - 120, base - level * h, cx + 120, base - level * h, Col.WHITE, 4f)
            for (i in 0 until 4) p.line(cx - 120 + i * 80, base, cx - 120 + i * 80, base - h, Col.alpha(main, 0.25f), 3f)
        }
        23 -> { // Reaktör
            p.arc(cx, cy, 200f, 0f, 360f, 0xFF202024.toInt(), 22f)
            p.arc(cx, cy, 200f, -90f, 360f * level, col(0.2f), 22f)
            p.save(); p.rotate(t * 160f * (0.4f + level), cx, cy)
            for (b in 0 until 3) {
                val a = b * TAU / 3
                p.poly(floatArrayOf(cx, cy, cx + cos(a - 0.45f) * 150, cy + sin(a - 0.45f) * 150, cx + cos(a + 0.45f) * 150, cy + sin(a + 0.45f) * 150), Col.alpha(col(b / 3f), 0.85f))
            }
            p.restore()
            p.circle(cx, cy, 34f, Col.BG)
            p.circle(cx, cy, 34f, Col.WHITE, 6f)
        }
        24 -> { // Dalga tankı
            val w = 330f
            val top = cy - 190
            val bottom = cy + 190
            val surface = bottom - level * (bottom - top)
            for (layer in 0..1) {
                var x = -w / 2
                while (x < w / 2) {
                    val y = surface + sin(x / 38 + t * (2.2f + layer) + layer * 2) * (12f - layer * 4) + x * tilt / 110 + layer * 14
                    p.rect(cx + x, y, 9f, bottom - y, Col.alpha(col(layer * 0.35f + x / 900), 0.55f + layer * 0.2f))
                    x += 8f
                }
            }
            for (i in 0 until 14) {
                val k = (t * (0.15f + noise(i) * 0.2f) + noise(i, 1)) % 1f
                val by = bottom - k * (bottom - surface)
                if (by > surface + 10) p.circle(cx - w / 2 + noise(i, 2) * w + sin(t + i) * 8, by, 4f + noise(i, 3) * 8, Col.alpha(Col.WHITE, 0.45f), 3f)
            }
            p.rect(cx - w / 2 - 8, top - 8, w + 16, bottom - top + 16, Col.WHITE, 22f, 8f)
        }
        25 -> { // Radar
            for (r in 1..4) p.circle(cx, cy, r * 50f, Col.alpha(main, 0.35f), 3f)
            p.line(cx - 200, cy, cx + 200, cy, Col.alpha(main, 0.3f), 3f)
            p.line(cx, cy - 200, cx, cy + 200, Col.alpha(main, 0.3f), 3f)
            val sweep = t * 220f
            for (k in 0 until 24) p.arc(cx, cy, 100f, sweep - k * 3f, 4f, Col.alpha(main, 0.9f - k * 0.037f), 200f)
            for (i in 0 until (3 + level * 12).toInt()) {
                val a = noise(i, 7) * TAU
                val r = 40 + noise(i, 8) * 150
                val seen = ((sweep - a * 180 / PI.toFloat()) % 360 + 360) % 360
                p.circle(cx + cos(a) * r, cy + sin(a) * r, 8f, Col.alpha(Col.WHITE, (1 - seen / 360f)))
            }
            p.arc(cx, cy, 215f, -90f, 360f * level, col(0.5f), 12f)
        }
        26 -> { // Yıldırım ağı
            val seed = (t * 7).toInt()
            glow(p, cx, cy, 120f, main, 0.8f)
            for (i in 0 until 8) {
                val a = noise(i, seed) * TAU
                val mid = 70 + noise(i, seed + 3) * 60
                val ex = cx + cos(a) * 200
                val ey = cy + sin(a) * 200
                bolt(p, cx, cy, ex, ey, i * 17 + seed, col(i / 8f), 3.5f)
                val b = a + (noise(i, seed + 5) - 0.5f) * 1.2f
                bolt(p, cx + cos(a) * mid, cy + sin(a) * mid, cx + cos(b) * 190, cy + sin(b) * 190, i * 5 + seed, Col.alpha(col(i / 8f), 0.8f), 2f)
            }
            p.circle(cx, cy, 30f, Col.WHITE)
            p.arc(cx, cy, 220f, -90f, 360f * level, Col.WHITE, 6f)
        }
        28 -> { // Fizik topları: eğime göre yuvarlanır
            val r = 200f
            if (!ballsReady) {
                for (i in 0 until 90) { bx[i] = (noise(i) - 0.5f) * 200; by[i] = (noise(i, 1) - 0.5f) * 200; bvx[i] = 0f; bvy[i] = 0f }
                ballsReady = true
            }
            val dt = (t - ballsAt).coerceIn(0f, 0.04f)
            ballsAt = t
            val gx = sin(Math.toRadians(tilt.toDouble())).toFloat() * 900f
            val gy = 500f + sin(Math.toRadians(tiltY.toDouble())).toFloat() * 700f
            val n = (12 + level * 78).toInt().coerceAtMost(90)
            for (i in 0 until n) {
                bvx[i] += gx * dt; bvy[i] += gy * dt
                bvx[i] *= 0.995f; bvy[i] *= 0.995f
                bx[i] += bvx[i] * dt; by[i] += bvy[i] * dt
                val rr = 13f + (i % 3) * 3
                val d = sqrt(bx[i] * bx[i] + by[i] * by[i])
                if (d > r - rr) {
                    val nx = bx[i] / d; val ny = by[i] / d
                    bx[i] = nx * (r - rr); by[i] = ny * (r - rr)
                    val dot = bvx[i] * nx + bvy[i] * ny
                    if (dot > 0) { bvx[i] -= 1.7f * dot * nx; bvy[i] -= 1.7f * dot * ny }
                }
            }
            p.circle(cx, cy, r + 8, Col.alpha(main, 0.25f), 6f)
            for (i in 0 until n) {
                val rr = 13f + (i % 3) * 3
                p.circle(cx + bx[i], cy + by[i], rr, col(i / 90f))
                p.circle(cx + bx[i] - rr * 0.3f, cy + by[i] - rr * 0.3f, rr * 0.35f, Col.alpha(Col.WHITE, 0.5f))
            }
        }
        29 -> { // Küre içinde sıvı: yüzey yerçekimine dik kalır
            val r = 200f
            val a = Math.toRadians(tilt.toDouble()).toFloat()
            val gx = sin(a); val gy = cos(a)
            val d = (1 - 2 * level) * r * 0.98f
            var y = -r
            while (y < r) {
                val hw = sqrt(maxOf(0f, r * r - y * y))
                var x0 = -hw; var x1 = hw
                // gx*x + gy*y >= d bölgesi
                if (abs(gx) > 0.001f) {
                    val edge = (d - gy * y) / gx
                    if (gx > 0) x0 = maxOf(x0, edge) else x1 = minOf(x1, edge)
                } else if (gy * y < d) { x0 = 1f; x1 = 0f }
                if (x1 > x0) {
                    val wave = sin(y / 30 + t * 3) * 4
                    p.rect(cx + x0 + wave, cy + y, x1 - x0, 9f, col((y + r) / (2 * r)))
                }
                y += 8f
            }
            for (i in 0 until 10) {
                val k = (t * 0.3f + noise(i)) % 1f
                val bxx = (noise(i, 1) - 0.5f) * r
                val byy = r * 0.6f - k * r * 1.2f
                if (gx * bxx + gy * byy > d + 10) p.circle(cx + bxx, cy + byy, 4f + noise(i, 2) * 7, Col.alpha(Col.WHITE, 0.5f), 2f)
            }
            p.circle(cx, cy, r + 6, Col.WHITE, 8f)
            p.arc(cx, cy, r + 22, -90f, 360f * level, main, 8f)
        }
        30 -> { // Paralaks yıldızlar: katmanlar eğimle kayar
            for (layer in 0..3) {
                val k = (layer + 1) / 4f
                for (i in 0 until 40) {
                    val x = (noise(i, layer) - 0.5f) * 520 + tilt * 5 * k
                    val y = (noise(i, layer + 9) - 0.5f) * 520 + tiltY * 5 * k + (t * 8 * k) % 40
                    p.circle(cx + x, cy + y, 1.5f + k * 3f, Col.alpha(col(noise(i, layer + 3)), 0.3f + 0.6f * k))
                }
            }
            glow(p, cx + tilt * 2, cy + tiltY * 2, 100f, main, 1f)
            p.circle(cx + tilt * 2, cy + tiltY * 2, 26f, Col.WHITE)
            p.arc(cx, cy, 190f, -90f, 360f * level, col(0.4f), 12f)
        }
        31 -> { // Jiro küre: dönen tel kafes
            val ry = Math.toRadians(tilt.toDouble()).toFloat() * 2.2f + t * 0.5f
            val rx = Math.toRadians(tiltY.toDouble()).toFloat() * 2.2f + 0.4f
            val r = 170f
            fun pt(lat: Float, lon: Float): FloatArray {
                val x = cos(lat) * sin(lon); val y = sin(lat); val z = cos(lat) * cos(lon)
                val x1 = x * cos(ry) + z * sin(ry); val z1 = -x * sin(ry) + z * cos(ry)
                val y2 = y * cos(rx) - z1 * sin(rx); val z2 = y * sin(rx) + z1 * cos(rx)
                return floatArrayOf(cx + x1 * r, cy + y2 * r, z2)
            }
            val lit = (level * 9).toInt()
            for (la in -4..4) {
                val lat = la * PI.toFloat() / 10
                var prev = pt(lat, 0f)
                for (s in 1..36) {
                    val cur = pt(lat, s * TAU / 36)
                    val on = la + 4 < lit
                    p.line(prev[0], prev[1], cur[0], cur[1], Col.alpha(if (on) col((la + 4) / 9f) else 0xFF5A5A62.toInt(), if (cur[2] > 0) 0.95f else 0.3f), if (cur[2] > 0) 4f else 2f)
                    prev = cur
                }
            }
            for (lo in 0 until 10) {
                val lon = lo * TAU / 10
                var prev = pt(-1.5f, lon)
                for (s in 1..20) {
                    val cur = pt(-1.5f + s * 3f / 20, lon)
                    p.line(prev[0], prev[1], cur[0], cur[1], Col.alpha(main, if (cur[2] > 0) 0.7f else 0.2f), 2f)
                    prev = cur
                }
            }
        }
        32 -> { // Cam damlaları: eğime doğru kayar
            val gl = 330f
            p.rect(cx - gl / 2, cy - 200, gl, 400f, Col.alpha(Col.WHITE, 0.06f), 28f)
            p.rect(cx - gl / 2, cy + 200 - level * 400, gl, level * 400, Col.alpha(col(0.5f), 0.5f), 20f)
            for (i in 0 until 16) {
                val k = (t * (0.07f + noise(i) * 0.1f) + noise(i, 1)) % 1f
                val x = cx - gl / 2 + 20 + noise(i, 2) * (gl - 40) + (tilt * 3 * k)
                val y = cy - 190 + k * 380
                for (tr in 0 until 8) p.circle(x - tilt * 0.9f * tr * 0.25f, y - tr * 7f, (7 + noise(i, 3) * 5) * (1 - tr / 9f), Col.alpha(Col.WHITE, 0.08f))
                p.circle(x, y, 7 + noise(i, 3) * 5, Col.alpha(col(noise(i, 4)), 0.55f))
                p.circle(x - 2, y - 3, 3f, Col.alpha(Col.WHITE, 0.8f))
            }
            p.rect(cx - gl / 2, cy - 200, gl, 400f, Col.WHITE, 28f, 6f)
        }
        33 -> { // Manyetik toz: eğimle hareket eden mıknatıs
            val mx = cx + tilt * 5
            val my = cy + tiltY * 5
            for (i in 0 until 220) {
                val x = cx + (noise(i) - 0.5f) * 440
                val y = cy + (noise(i, 1) - 0.5f) * 440
                val dx = mx - x; val dy = my - y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                val len = (4f + 3000f / (d + 40f)).coerceAtMost(46f)
                p.line(x, y, x + dx / d * len, y + dy / d * len, Col.alpha(col(i / 220f), 0.35f + 0.6f * (1 - (d / 330f).coerceIn(0f, 1f))), 3f)
            }
            glow(p, mx, my, 70f, main, 1.2f)
            p.circle(mx, my, 20f, Col.WHITE)
            p.arc(cx, cy, 210f, -90f, 360f * level, col(0.3f), 8f)
        }
        else -> { // Işık hızı
            val speed = 0.25f + level * 0.9f
            for (i in 0 until 90) {
                val a = noise(i) * TAU
                val k = (t * speed * (0.5f + noise(i, 1)) + noise(i, 2)) % 1f
                val r0 = 30 + k * k * 200
                val r1 = r0 + 8 + k * k * 60 * (0.5f + level)
                p.line(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, Col.alpha(col(noise(i, 3)), 0.3f + 0.7f * k), 2f + k * 5)
            }
            p.circle(cx, cy, 60f, Col.alpha(Col.BG, 0.9f))
            p.arc(cx, cy, 60f, -90f, 360f * level, col(0.6f), 10f)
        }
    }
}

/** Müzik gösterileri (stil 17'den). [s] 32 bantlık ses, [pk] tepe noktaları, [bass] bas seviyesi. */
internal fun drawMoreMusic(p: Painter, env: Env, style: Int, vw: Float, vh: Float, inset: Float, s: FloatArray, pk: FloatArray, bass: Float, t: Float) {
    val cx = inset + (vw - inset) / 2
    val cy = vh / 2
    val w = vw - inset
    fun v(i: Int) = s[i.mod(32)]
    val (lx, ly1, ly2) = Panel.lenses(env)
    val lr = Panel.lensRadius(env)
    when (style - 17) {
        0 -> for (i in 0 until 200) { // Spiral galaksi
            val a = i * 0.21f + t * (0.4f + bass)
            val r = 10 + i * 1.7f * (0.6f + v(i % 32) * 0.7f)
            p.circle(cx + cos(a) * r, cy + sin(a) * r * 0.8f, 3 + v(i) * 9, hsv(i / 200f + t * 0.05f))
        }
        1 -> { // Kalp atışı (EKG)
            var px = inset; var py = cy
            for (i in 0..140) {
                val x = inset + i * w / 140
                val ph = (i / 140f * 3 + t * 0.8f) % 1f
                val spike = if (ph in 0.42f..0.5f) -(ph - 0.42f) * 8 else if (ph in 0.5f..0.58f) (ph - 0.5f) * 14 - 0.6f else 0f
                val y = cy + spike * (140 + bass * 260) + (noise(i) - 0.5f) * 6
                if (i > 0) { p.line(px, py, x, y, Col.alpha(Col.GREEN, 0.3f), 14f); p.line(px, py, x, y, Col.GREEN, 4f) }
                px = x; py = y
            }
            p.text("♥", cx, 70f, 60f + bass * 60f, Col.RED)
        }
        2 -> for (i in 0 until 28) { // Piyano tuşları
            val x = inset + i * w / 28
            val h = 120 + v(i) * (vh - 160)
            p.rect(x + 2, 0f, w / 28 - 4, h, Col.WHITE, 8f)
            p.rect(x + 2, h - 14, w / 28 - 4, 14f, hsv(i / 28f), 6f)
            if (i % 7 != 2 && i % 7 != 6) p.rect(x + w / 56 + 6, 0f, w / 28 * 0.6f, h * 0.6f, 0xFF111114.toInt(), 5f)
        }
        3 -> for (i in 0 until 32) { // Ateş
            val x = inset + (i + 0.5f) * w / 32
            for (k in 0 until 6) {
                val h = (20 + v(i) * 340) * (1 - k * 0.14f) * (0.85f + 0.15f * sin(t * 12 + i + k))
                p.circle(x + sin(t * 6 + i * 2 + k) * 8, vh - h * 0.5f, (w / 32) * (0.95f - k * 0.12f), Col.alpha(hsv(0.02f + k * 0.035f), 0.35f))
            }
        }
        4 -> for (i in 0 until 10) { // Su damlası halkaları
            val k = (t * 0.5f + i * 0.1f) % 1f
            val ox = cx + (noise(i, (t * 0.5f + i * 0.1f).toInt()) - 0.5f) * w * 0.8f
            val oy = cy + (noise(i, 9 + (t * 0.5f + i * 0.1f).toInt()) - 0.5f) * vh * 0.6f
            for (r in 0..2) p.circle(ox, oy, k * (140 + v(i * 3) * 180) - r * 22, Col.alpha(hsv(i / 10f), (1 - k) * 0.9f), 5f)
        }
        5 -> for (b in 0 until 8) { // Dişliler
            val bx = inset + (b + 0.5f) * w / 8
            val by = if (b % 2 == 0) vh * 0.3f else vh * 0.7f
            val r = 30 + v(b * 4) * 55
            p.save(); p.rotate(t * 60f * (if (b % 2 == 0) 1 else -1) + b * 10, bx, by)
            for (k in 0 until 10) { p.rect(bx - 6, by - r - 14, 12f, 20f, hsv(b / 8f), 3f); p.rotate(36f, bx, by) }
            p.circle(bx, by, r, hsv(b / 8f), 10f)
            p.restore()
        }
        6 -> for (i in 0 until 12) { // Yıldız patlaması
            val a = i * TAU / 12 + t * 0.3f
            for (k in 0 until 10) {
                val d = (k + 1) * 24 + v(i * 2 + k) * 120
                p.circle(cx + cos(a) * d, cy + sin(a) * d, 3 + v(i + k) * 14, Col.alpha(hsv(i / 12f + k / 30f), 1 - k / 12f))
            }
        }
        7 -> for (r in 0 until 14) { // Izgara yüzey (3D hissi)
            var px = 0f; var py = 0f
            for (c in 0..32) {
                val depth = r / 14f
                val x = inset + (0.1f + 0.8f * (c / 32f) * (0.5f + depth * 0.5f) + (1 - (0.5f + depth * 0.5f)) * 0.5f * 0.8f) * w
                val y = vh * 0.25f + depth * vh * 0.7f - v(c) * (1 - depth) * 150 * (0.5f + bass)
                if (c > 0) p.line(px, py, x, y, Col.alpha(hsv(0.55f + depth * 0.3f), 0.4f + depth * 0.6f), 3f)
                px = x; py = y
            }
        }
        8 -> for (ring in 0 until 2) { // Çift halka çubuk
            val base = 70f + ring * 95f
            for (i in 0 until 64) {
                val a = i * TAU / 64 + t * 0.2f * (if (ring == 0) 1 else -1)
                val len = 6 + v(i / 2 + ring * 5) * (80 - ring * 20)
                p.line(cx + cos(a) * base, cy + sin(a) * base, cx + cos(a) * (base + len), cy + sin(a) * (base + len), hsv(i / 64f + ring * 0.4f), 6f)
            }
        }
        9 -> for (i in 0 until 70) { // Kar taneleri
            val k = (t * (0.08f + noise(i) * 0.12f) + noise(i, 1)) % 1f
            val x = inset + noise(i, 2) * w + sin(t + i) * 20
            val y = k * vh
            val r = 6 + noise(i, 3) * 10 + v(i) * 14
            for (arm in 0 until 3) { p.save(); p.rotate(arm * 60f + t * 30, x, y); p.line(x - r, y, x + r, y, Col.alpha(Col.WHITE, 0.8f), 3f); p.restore() }
        }
        10 -> for (i in 0 until 14) { // Elmaslar
            val x = inset + (i + 0.5f) * w / 14
            val h = 40 + v(i * 2) * 240
            p.poly(floatArrayOf(x, cy - h / 2, x + 26, cy, x, cy + h / 2, x - 26, cy), Col.alpha(hsv(i / 14f + t * 0.05f), 0.85f))
            p.poly(floatArrayOf(x, cy - h / 2, x + 26, cy, x, cy), Col.alpha(Col.WHITE, 0.25f))
        }
        11 -> for (c in 0 until 26) { // Dijital yağmur
            val x = inset + (c + 0.5f) * w / 26
            for (k in 0 until 12) {
                val y = ((t * (140 + v(c) * 400) + c * 77) % (vh + 200)) - k * 26
                p.text(if (noise(c * 9 + k, (t * 6).toInt()) > 0.5f) "1" else "0", x, y, 24f, Col.alpha(Col.GREEN, (1 - k / 12f) * (0.3f + v(c))))
            }
        }
        12 -> for (i in 0 until 5) { // Sinüs telleri
            var px = inset; var py = cy
            for (k in 0..80) {
                val x = inset + k * w / 80
                val y = cy + (i - 2) * 70 + sin(k * 0.25f + t * (2 + i)) * v(i * 6 + 2) * 120 * sin(k / 80f * PI.toFloat())
                if (k > 0) p.line(px, py, x, y, hsv(i / 5f + t * 0.05f), 5f)
                px = x; py = y
            }
        }
        13 -> { // Nabız ızgarası
            val cols = 16
            val rows = 8
            for (r in 0 until rows) for (c in 0 until cols) {
                val x = inset + (c + 0.5f) * w / cols
                val y = (r + 0.5f) * vh / rows
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / 500f
                val k = (0.5f + 0.5f * sin(d * 10 - t * 5)) * (0.3f + bass * 1.4f + v(c * 2) * 0.5f)
                p.circle(x, y, 4 + k.coerceIn(0f, 1.3f) * 22, Col.alpha(hsv(d + t * 0.1f), 0.4f + 0.5f * k.coerceIn(0f, 1f)))
            }
        }
        14 -> for (i in 0 until 130) { // Işık hızı çizgileri
            val a = noise(i) * TAU
            val k = (t * (0.3f + bass) * (0.4f + noise(i, 1)) + noise(i, 2)) % 1f
            val r0 = k * k * 520
            val r1 = r0 + 14 + k * 80 * (0.5f + bass * 2)
            p.line(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, Col.alpha(hsv(noise(i, 3) + t * 0.1f), k), 2f + k * 4)
        }
        15 -> for (i in 0 until 16) { // Yatay çubuklar
            val y = (i + 0.5f) * vh / 16
            val len = 20 + v(i * 2) * (w - 60)
            p.rect(inset, y - vh / 40, len, vh / 20, hsv(i / 16f), 8f)
            p.rect(inset + len + 6, y - vh / 40, 10f, vh / 20, Col.WHITE, 4f)
        }
        16 -> { // Dalgalanan blob
            val pts = FloatArray(96)
            for (i in 0 until 48) {
                val a = i * TAU / 48
                val r = 110 + v(i * 32 / 48) * 120 + sin(a * 3 + t * 2) * 14
                pts[i * 2] = cx + cos(a) * r; pts[i * 2 + 1] = cy + sin(a) * r
            }
            p.poly(pts, Col.alpha(hsv(t * 0.08f), 0.75f))
            p.circle(cx, cy, 60 + bass * 60, Col.alpha(Col.WHITE, 0.8f))
        }
        17 -> for (b in 0 until 4) { // Zikzak şimşekler
            val seed = (t * 8).toInt() + b * 13
            val x0 = inset + (b + 0.5f) * w / 4
            bolt(p, x0, 0f, x0 + (noise(b, seed) - 0.5f) * 160, vh, seed, hsv(b / 4f + t * 0.1f), 2f + v(b * 8) * 10)
        }
        18 -> for (ring in 1..8) { // Örümcek ağı
            val r = ring * 38f
            for (i in 0 until 12) {
                val a0 = i * TAU / 12; val a1 = (i + 1) * TAU / 12
                val k0 = r * (0.7f + v(i * 2) * 0.8f * (ring / 8f)); val k1 = r * (0.7f + v(i * 2 + 2) * 0.8f * (ring / 8f))
                p.line(cx + cos(a0) * k0, cy + sin(a0) * k0, cx + cos(a1) * k1, cy + sin(a1) * k1, Col.alpha(hsv(ring / 8f + t * 0.05f), 0.8f), 3f)
            }
        }
        19 -> for (i in 0 until 9) { // Neon üçgenler
            val r = 40 + i * 34 + v(i * 3) * 50
            p.save(); p.rotate(t * (20 + i * 8) * (if (i % 2 == 0) 1 else -1), cx, cy)
            val pts = FloatArray(6) { k -> if (k % 2 == 0) cx + cos(k / 2 * TAU / 3 - 1.57f) * r else cy + sin(k / 2 * TAU / 3 - 1.57f) * r }
            for (k in 0 until 3) { val n = (k + 1) % 3; p.line(pts[k * 2], pts[k * 2 + 1], pts[n * 2], pts[n * 2 + 1], hsv(i / 9f + t * 0.1f), 5f) }
            p.restore()
        }
        20 -> for (i in 0 until 32) { // Ayna dikey (üst-alt) çubuk
            val x = inset + i * w / 32
            val h = 8 + v(i) * vh * 0.45f
            p.rect(x + 2, cy - h, w / 32 - 4, h * 2, hsv(0.9f - v(i) * 0.5f), 6f)
        }
        21 -> for (i in 0 until 90) { // Konfeti
            val bx = (noise(i) * w)
            val k = (t * (0.15f + noise(i, 1) * 0.3f + bass * 0.4f) + noise(i, 2)) % 1f
            val y = k * vh
            p.save(); p.rotate(t * 200 * noise(i, 3), inset + bx, y)
            p.rect(inset + bx - 7, y - 4, 14f, 8f, hsv(noise(i, 4)), 2f)
            p.restore()
        }
        22 -> { // Güneş doğuşu
            val horizon = vh * 0.7f
            for (k in 6 downTo 0) p.circle(cx, horizon, 90f + k * 40 + bass * 80, Col.alpha(hsv(0.08f - k * 0.01f), 0.12f))
            p.circle(cx, horizon - bass * 20, 90f + bass * 30, hsv(0.1f))
            for (i in 0 until 24) p.line(cx, horizon, cx + cos(PI.toFloat() + i * PI.toFloat() / 23) * (200 + v(i) * 300), horizon - sin(i * PI.toFloat() / 23) * (200 + v(i) * 300), Col.alpha(hsv(0.1f), 0.35f), 4f)
            p.rect(inset, horizon, w, vh - horizon, Col.BG)
            for (i in 0 until 32) p.rect(inset + i * w / 32 + 2, horizon + 6, w / 32 - 4, v(i) * (vh - horizon - 10), Col.alpha(hsv(0.08f), 0.6f), 4f)
        }
        23 -> for (i in 0 until 10) { // Gökkuşağı şeritleri
            val h = vh / 10
            val shift = sin(t * 2 + i * 0.5f) * 40 * v(i * 3)
            p.rect(inset + shift, i * h, w * (0.35f + v(i * 3) * 0.65f), h - 4, hsv(i / 10f + t * 0.05f), 8f)
        }
        24 -> { // Lazer ışınları (kameralardan)
            for ((n, y) in floatArrayOf(ly1, ly2).withIndex()) for (i in 0 until 14) {
                val a = -0.9f + i * 1.8f / 13 + sin(t * 2 + i + n) * 0.1f * (1 + bass * 3)
                val len = 300 + v(i * 2) * 600
                p.line(lx, y, lx + cos(a) * len, y + sin(a) * len, hsv(i / 14f + n * 0.5f + t * 0.1f), 3f + v(i) * 6)
            }
        }
        25 -> for (y in floatArrayOf(ly1, ly2)) { // Kamera gözleri: bebekler basla büyür
            p.circle(lx, y, lr + 14 + bass * 30, Col.alpha(hsv(t * 0.2f), 0.9f), 10f)
            for (k in 0 until 24) p.line(lx + cos(k * TAU / 24) * (lr + 14), y + sin(k * TAU / 24) * (lr + 14), lx + cos(k * TAU / 24) * (lr + 30 + v(k) * 90), y + sin(k * TAU / 24) * (lr + 30 + v(k) * 90), hsv(k / 24f + t * 0.1f), 5f)
        }
        26 -> for (i in 0 until 40) { // Hücreler
            val x = inset + noise(i, 1) * w + sin(t * 0.5f + i) * 40
            val y = noise(i, 2) * vh + cos(t * 0.4f + i) * 40
            val r = 24 + v(i) * 70
            p.circle(x, y, r, Col.alpha(hsv(i / 40f + t * 0.03f), 0.25f))
            p.circle(x, y, r, Col.alpha(hsv(i / 40f + t * 0.03f), 0.9f), 3f)
        }
        27 -> { // Sonsuzluk eğrisi
            var px = 0f; var py = 0f
            for (i in 0..200) {
                val a = i / 200f * TAU
                val k = 1 + sin(a) * sin(a)
                val x = cx + cos(a) * 250 * (0.6f + bass) / k
                val y = cy + sin(a) * cos(a) * 250 * (0.6f + bass) / k + sin(a * 8 + t * 6) * v(i % 32) * 40
                if (i > 0) p.line(px, py, x, y, hsv(i / 200f + t * 0.1f), 7f)
                px = x; py = y
            }
        }
        28 -> for (i in 0 until 9) { // Dönen yelpaze kolları
            p.save(); p.rotate(t * 40f + i * 40f, cx, cy)
            p.poly(floatArrayOf(cx, cy, cx + 40 + v(i * 3) * 260, cy - 24, cx + 40 + v(i * 3) * 260, cy + 24), Col.alpha(hsv(i / 9f + t * 0.1f), 0.8f))
            p.restore()
        }
        29 -> for (i in 0 until 6) { // Su dalgaları (aurora)
            var px = inset; var py = 0f
            for (k in 0..60) {
                val x = inset + k * w / 60
                val y = vh * (0.2f + i * 0.1f) + sin(k * 0.18f + t * (0.8f + i * 0.2f) + i) * (30 + v(k % 32) * 130)
                if (k > 0) p.poly(floatArrayOf(px, py, x, y, x, y + 50 + v(i * 5) * 60, px, py + 50 + v(i * 5) * 60), Col.alpha(hsv(0.35f + i * 0.08f), 0.28f))
                px = x; py = y
            }
        }
        30 -> for (i in 0 until 80) { // Piksel patlaması
            val a = noise(i) * TAU
            val k = (t * (0.4f + bass) + noise(i, 1)) % 1f
            val d = k * (80 + v(i % 32) * 420)
            val sz = 18 * (1 - k) + 4
            p.rect(((cx + cos(a) * d) / 12).toInt() * 12f, ((cy + sin(a) * d) / 12).toInt() * 12f, sz, sz, Col.alpha(hsv(noise(i, 2) + t * 0.1f), 1 - k))
        }
        31 -> for (i in 0 until 32) { // Nota yağmuru
            val x = inset + (i + 0.5f) * w / 32
            val y = ((t * (80 + v(i) * 380) + i * 53) % (vh + 80)) - 40
            p.text(if (i % 2 == 0) "♪" else "♫", x, y, 34f + v(i) * 36, hsv(i / 32f + t * 0.1f))
        }
        32 -> { // Dairesel spektrum
            for (i in 0 until 96) {
                val a = i * TAU / 96 - 1.57f
                val sv = v(if (i < 48) i * 32 / 48 else (95 - i) * 32 / 48)
                val r0 = 90f
                val r1 = r0 + 10 + sv * 190
                p.line(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, hsv(i / 96f + t * 0.06f), 7f)
            }
            p.circle(cx, cy, 70 + bass * 24, Col.alpha(Col.WHITE, 0.85f))
        }
        33 -> { // Parlayan halka (bloom)
            val base = 100f + bass * 30
            for (layer in 0..2) for (i in 0 until 120) {
                val a = i * TAU / 120 - 1.57f
                val sv = v(if (i < 60) i * 32 / 60 else (119 - i) * 32 / 60)
                val len = 8 + sv * (160 - layer * 45)
                p.line(cx + cos(a) * base, cy + sin(a) * base, cx + cos(a) * (base + len), cy + sin(a) * (base + len),
                    Col.alpha(hsv(i / 120f + t * 0.05f + layer * 0.08f), 0.16f + layer * 0.3f), 14f - layer * 4)
            }
            glow(p, cx, cy, base * 1.4f, hsv(t * 0.1f), 0.9f)
            p.circle(cx, cy, base - 6, Col.alpha(Col.WHITE, 0.9f), 4f)
        }
        34 -> { // Yansımalı neon çubuklar
            val base = vh * 0.58f
            for (i in 0 until 32) {
                val x = inset + i * w / 32
                val h = 8 + v(i) * base * 0.9f
                val c = hsv(0.55f + i / 90f + t * 0.03f)
                p.rect(x + 3, base - h, w / 32 - 6, h, Col.alpha(c, 0.35f), 6f)
                p.rect(x + 3, base - h, w / 32 - 6, h, c, 6f, 3f)
                p.rect(x + 1, base - h - 10, w / 32 - 2, 8f, Col.WHITE, 4f)
                for (k in 0 until 6) p.rect(x + 3, base + 6 + k * (h / 6f) * 0.5f, w / 32 - 6, (h / 6f) * 0.4f, Col.alpha(c, 0.28f - k * 0.04f), 4f)
            }
            p.line(inset, base + 2, vw, base + 2, Col.alpha(Col.WHITE, 0.5f), 3f)
        }
        35 -> { // Plazma ağı
            val cols = 16; val rows = 9
            fun px(c: Int, r: Int) = inset + (c + 0.5f) * w / cols + sin(t * 1.5f + r * 0.8f + c * 0.3f) * 14 * (0.5f + v(c * 2))
            fun py(c: Int, r: Int) = (r + 0.5f) * vh / rows + cos(t * 1.2f + c * 0.5f) * 12 * (0.5f + bass) - v(c * 2) * 30 * (r % 2)
            for (r in 0 until rows) for (c in 0 until cols) {
                val col = hsv((c + r) / 24f + t * 0.07f)
                if (c + 1 < cols) p.line(px(c, r), py(c, r), px(c + 1, r), py(c + 1, r), Col.alpha(col, 0.6f), 3f)
                if (r + 1 < rows) p.line(px(c, r), py(c, r), px(c, r + 1), py(c, r + 1), Col.alpha(col, 0.6f), 3f)
                p.circle(px(c, r), py(c, r), 3f + v(c * 2) * 7, col)
            }
        }
        36 -> { // Şehir silüeti
            p.rect(inset, 0f, w, vh, hsv(0.7f + bass * 0.1f, 0.6f, 0.18f))
            for (i in 0 until 22) {
                val bw = w / 22
                val h = 60 + v(i) * (vh * 0.7f)
                val x = inset + i * bw
                p.rect(x + 2, vh - h, bw - 4, h, 0xFF0A0A12.toInt())
                for (wy in 0 until (h / 22).toInt()) for (wx in 0 until 2) if (noise(i * 31 + wy, wx + (t * 2).toInt() / 5) > 0.45f) p.rect(x + 8 + wx * (bw / 2 - 4), vh - h + 10 + wy * 22, bw / 2 - 12, 11f, Col.alpha(0xFFFFE08A.toInt(), 0.9f))
            }
            p.circle(inset + w * 0.8f, 90f, 40f + bass * 18, Col.alpha(0xFFF3F0DC.toInt(), 0.9f))
        }
        37 -> { // 3B dalga yüzeyi
            val rows = 10; val cols = 24
            for (r in rows - 1 downTo 0) for (c in 0 until cols - 1) {
                val d0 = r / rows.toFloat(); val d1 = (r + 1) / rows.toFloat()
                fun x(cc: Int, d: Float) = cx + (cc - cols / 2f) * (w / cols) * (0.45f + d * 0.75f)
                fun y(cc: Int, d: Float, hh: Float) = vh * 0.35f + d * vh * 0.62f - hh * (60 + d * 120)
                val h0 = v(c) * (1 - d0); val h1 = v(c + 1) * (1 - d0); val h2 = v(c + 1) * (1 - d1); val h3 = v(c) * (1 - d1)
                p.poly(floatArrayOf(x(c, d0), y(c, d0, h0), x(c + 1, d0), y(c + 1, d0, h1), x(c + 1, d1), y(c + 1, d1, h2), x(c, d1), y(c, d1, h3)),
                    hsv(0.62f - (h0 + h2) * 0.4f, 0.9f, 0.35f + d1 * 0.6f))
            }
        }
        38 -> { // Kristal küre
            val ry = t * 0.6f + bass; val rx = 0.5f
            val r = 120f + bass * 70
            fun pt(lat: Float, lon: Float, amp: Float): FloatArray {
                val rr = r * (1 + amp * 0.4f)
                val x = cos(lat) * sin(lon) * rr; val y = sin(lat) * rr; val z = cos(lat) * cos(lon) * rr
                val x1 = x * cos(ry) + z * sin(ry); val z1 = -x * sin(ry) + z * cos(ry)
                return floatArrayOf(cx + x1, cy + y * cos(rx) - z1 * sin(rx), y * sin(rx) + z1 * cos(rx))
            }
            for (la in -4..4) {
                val lat = la * PI.toFloat() / 10
                var prev = pt(lat, 0f, v(la + 4))
                for (sIdx in 1..36) {
                    val cur = pt(lat, sIdx * TAU / 36, v((la + 4) * 3 + sIdx / 4))
                    p.line(prev[0], prev[1], cur[0], cur[1], Col.alpha(hsv((la + 4) / 9f + t * 0.1f), if (cur[2] > 0) 0.95f else 0.25f), if (cur[2] > 0) 4f else 2f)
                    prev = cur
                }
            }
        }
        39 -> for (i in 0 until 180) { // Parçacık akışı
            val k = (t * (0.08f + noise(i) * 0.12f) + noise(i, 1)) % 1f
            val x = inset + k * w
            val y = cy + sin(k * 9 + i * 0.7f + t) * (40 + v(i % 32) * 180) * (0.4f + noise(i, 2))
            p.circle(x, y, 2f + v(i % 32) * 10, Col.alpha(hsv(noise(i, 3) + t * 0.06f), 0.4f + 0.5f * (1 - abs(k - 0.5f) * 2)))
        }
        40 -> { // Gezegen ve halkalar
            for (i in 0 until 60) p.circle(inset + noise(i) * w, noise(i, 1) * vh, 1.5f, Col.alpha(Col.WHITE, 0.3f + 0.6f * abs(sin(t + i))))
            val r = 90f + bass * 25
            for (band in 0 until 6) p.arc(cx, cy, r - band * 14, 0f, 360f, hsv(0.08f + band * 0.03f, 0.7f, 0.9f - band * 0.08f), 14f)
            for (ring in 0 until 4) {
                var prev = floatArrayOf(0f, 0f)
                for (sIdx in 0..60) {
                    val a = sIdx * TAU / 60 + t * 0.2f
                    val rr = r + 50 + ring * 20 + v(ring * 7) * 40
                    val cur = floatArrayOf(cx + cos(a) * rr * 1.5f, cy + sin(a) * rr * 0.32f)
                    if (sIdx > 0) p.line(prev[0], prev[1], cur[0], cur[1], Col.alpha(hsv(0.12f + ring * 0.05f), 0.8f), 5f)
                    prev = cur
                }
            }
            for (m in 0 until 3) { val a = t * (0.8f + m * 0.4f) + m * 2; p.circle(cx + cos(a) * (r + 140 + m * 30), cy + sin(a) * (r + 140 + m * 30) * 0.6f, 8f + v(m * 9) * 14, hsv(m / 3f + 0.5f)) }
        }
        41 -> { // Stereo dalga dolgusu
            for (i in 0 until 110) {
                val x = inset + i * w / 110
                val h = 6 + v(i * 32 / 110) * (vh * 0.42f) * (0.6f + 0.4f * sin(i * 0.4f + t * 6))
                p.line(x, cy - h, x, cy + h, Col.alpha(hsv(i / 110f + t * 0.08f), 0.9f), w / 110 + 1)
                p.line(x, cy - h * 1.15f, x, cy - h, Col.WHITE, w / 110 + 1)
                p.line(x, cy + h, x, cy + h * 1.15f, Col.WHITE, w / 110 + 1)
            }
        }
        42 -> { // Kuantum yörüngeleri
            glow(p, cx, cy, 70f + bass * 40, hsv(t * 0.1f), 1.2f)
            p.circle(cx, cy, 16f + bass * 12, Col.WHITE)
            for (o in 0 until 5) {
                val tilt = o * PI.toFloat() / 5 + t * 0.1f
                var prev = floatArrayOf(0f, 0f)
                for (sIdx in 0..48) {
                    val a = sIdx * TAU / 48
                    val x = cos(a) * 230; val y = sin(a) * 70
                    val cur = floatArrayOf(cx + x * cos(tilt) - y * sin(tilt), cy + x * sin(tilt) + y * cos(tilt))
                    if (sIdx > 0) p.line(prev[0], prev[1], cur[0], cur[1], Col.alpha(hsv(o / 5f), 0.35f), 2f)
                    prev = cur
                }
                val a = t * (1.4f + o * 0.35f + v(o * 6) * 2)
                val x = cos(a) * 230; val y = sin(a) * 70
                val ex = cx + x * cos(tilt) - y * sin(tilt); val ey = cy + x * sin(tilt) + y * cos(tilt)
                glow(p, ex, ey, 26f + v(o * 6) * 26, hsv(o / 5f), 1f)
                p.circle(ex, ey, 7f, Col.WHITE)
            }
        }
        else -> {}
    }
}
