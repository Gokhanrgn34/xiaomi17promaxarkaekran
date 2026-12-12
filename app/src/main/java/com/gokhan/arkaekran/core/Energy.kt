package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val W = Page.W
private const val H = Page.H

/** Onlarca şarj animasyonu: şekil × renk düzeni. */
object Charge {
    val SHAPES = listOf(
        "Halka", "Sıvı", "Pil", "Baloncuk", "Şimşek", "Parçacık", "Yörünge", "Bloklar", "Dalga", "LED sütun",
        "Spiral", "Kalp", "Roket", "Çay bardağı", "Gösterge", "Yıldızlar",
        "Plazma küresi", "Enerji çekirdeği", "DNA", "Galaksi", "Pil hücreleri", "Devre", "Hologram", "Reaktör", "Dalga tankı", "Radar", "Yıldırım ağı", "Işık hızı",
        "Fizik topları", "Küre içinde sıvı", "Paralaks yıldızlar", "Jiro küre", "Cam damlaları", "Manyetik toz",
    )
    val PALETTES = listOf("Yeşil", "Neon", "Gökkuşağı")
    val STYLES: List<String> = PALETTES.flatMap { palette -> SHAPES.map { "$it · $palette" } }

    internal fun color(palette: Int, i: Float, t: Float): Int = when (palette) {
        0 -> hsv(0.28f + 0.08f * sin(i * 3), 0.85f)
        1 -> hsv(0.52f + 0.33f * (0.5f + 0.5f * sin(i * 4 + t)), 0.9f)
        else -> hsv(i + t * 0.15f)
    }

    /** [cx],[cy] merkezli yaklaşık 440×440'lık alana çizer. */
    fun draw(p: Painter, env: Env, style: Int, cx: Float, cy: Float) {
        val shape = style % SHAPES.size
        val pal = style / SHAPES.size
        val level = env.battery().level.coerceIn(0, 100) / 100f
        val t = env.uptime() / 1000f
        val tilt = env.tilt()?.first?.coerceIn(-45f, 45f) ?: (sin(t) * 6)
        val tiltY = env.tilt()?.second?.coerceIn(-45f, 45f) ?: (cos(t * 0.8f) * 5)
        val main = color(pal, 0.1f, t)
        when (shape) {
            0 -> {
                p.arc(cx, cy, 190f, 0f, 360f, Col.DARK, 40f)
                val n = (level * 72).toInt()
                for (i in 0 until n) p.arc(cx, cy, 190f, -90f + i * 5, 5.6f, color(pal, i / 72f, t), 40f)
                p.arc(cx, cy, 150f, t * 200 % 360, 70f, Col.alpha(main, 0.7f), 10f)
            }
            1 -> {
                // Sıvı yüzeyi telefonun eğimine göre yatay kalır.
                val r = 200f
                val surface = cy + r - level * 2 * r
                val slope = kotlin.math.tan(Math.toRadians(tilt.toDouble())).toFloat()
                var x = -r
                while (x <= r) {
                    val mid = minOf(r, abs(x + 4))
                    val half = kotlin.math.sqrt(maxOf(0f, r * r - mid * mid))
                    val top = maxOf(cy - half, surface + x * slope + sin(x / 40 + t * 3) * 9)
                    if (top < cy + half) p.rect(cx + x, top, 9f, cy + half - top, color(pal, x / 500, t))
                    x += 8f
                }
                p.circle(cx, cy, r + 6, Col.WHITE, 8f)
            }
            2 -> {
                p.rect(cx - 110, cy - 190, 220f, 400f, Col.WHITE, 36f, 12f)
                p.rect(cx - 45, cy - 216, 90f, 24f, Col.WHITE, 8f)
                val h = 376 * level
                p.rect(cx - 98, cy + 198 - h, 196f, h, main, 24f)
                for (i in 0 until 6) {
                    val k = (t * 0.5f + i / 6f) % 1f
                    if (k * 376 < h) p.circle(cx - 70 + noise(i) * 140, cy + 190 - k * 376, 8f, Col.alpha(Col.WHITE, 0.5f))
                }
            }
            3 -> for (i in 0 until 40) {
                val k = (t * (0.12f + noise(i) * 0.25f) + noise(i, 1)) % 1f
                p.circle(cx - 200 + noise(i, 2) * 400 + sin(t * 2 + i) * 10 + tilt * k * 2, cy + 220 - k * 440, 8 + noise(i, 3) * 26,
                    Col.alpha(color(pal, i / 40f, t), 1 - k), if (i % 2 == 0) 5f else 0f)
            }
            4 -> {
                val glow = 0.6f + 0.4f * abs(sin(t * 5))
                p.poly(floatArrayOf(cx + 40, cy - 210, cx - 100, cy + 30, cx - 5, cy + 30, cx - 50, cy + 210, cx + 110, cy - 40, cx + 15, cy - 40), Col.alpha(main, glow))
                for (i in 0 until 10) {
                    val a = noise(i, (t * 6).toInt()) * 2 * PI.toFloat()
                    p.line(cx + cos(a) * 150, cy + sin(a) * 150, cx + cos(a + 0.1f) * 215, cy + sin(a + 0.1f) * 215, color(pal, i / 10f, t), 6f)
                }
            }
            5 -> for (i in 0 until 90) {
                val k = 1 - (t * (0.3f + noise(i) * 0.5f) + noise(i, 1)) % 1f
                val a = noise(i, 2) * 2 * PI.toFloat()
                p.circle(cx + cos(a) * k * 230, cy + sin(a) * k * 230, 3 + k * 7, color(pal, i / 90f, t))
            }
            6 -> for (ring in 0..2) {
                val r = 100f + ring * 55
                p.circle(cx, cy, r, Col.DARK, 3f)
                for (i in 0 until 3 + ring * 2) {
                    val a = t * (2.2f - ring * 0.6f) + i * 2 * PI.toFloat() / (3 + ring * 2)
                    p.circle(cx + cos(a) * r, cy + sin(a) * r, 15f, color(pal, ring / 3f + i / 9f, t))
                }
            }
            7 -> for (i in 0 until 100) {
                val x = cx - 200 + (i % 10) * 40
                val y = cy + 160 - (i / 10) * 40
                val on = i < level * 100
                val next = i == (level * 100).toInt() && (t * 3).toInt() % 2 == 0
                p.rect(x + 3, y + 3, 34f, 34f, if (on || next) color(pal, i / 100f, t) else Col.DARK, 8f)
            }
            8 -> for (layer in 0..3) {
                var x = -220f
                var py = 0f
                while (x <= 220f) {
                    val y = cy + 180 - level * 340 + layer * 22 + sin(x / 60 + t * (2 + layer) + layer) * (28 - layer * 4) + x * tilt / 120
                    if (x > -220f) p.line(cx + x - 10, py, cx + x, y, color(pal, layer / 4f + x / 900, t), 8f)
                    py = y
                    x += 10f
                }
            }
            9 -> for (c in 0 until 14) {
                val h = ((level * 14) + sin(t * 4 + c * 0.7f) * 2).toInt().coerceIn(1, 15)
                for (r in 0 until 15) p.circle(cx - 195 + c * 30, cy + 200 - r * 28, 11f, if (r < h) color(pal, r / 15f + c / 40f, t) else 0xFF161618.toInt())
            }
            10 -> for (i in 0 until (30 + level * 170).toInt()) {
                val a = i * 0.28f + t * 2
                val r = 20 + i * 0.95f
                p.circle(cx + cos(a) * r, cy + sin(a) * r, 4 + i * 0.03f, color(pal, i / 200f, t))
            }
            11 -> {
                val beat = 1 + 0.08f * abs(sin(t * 3.4f))
                val pts = FloatArray(80)
                for (i in 0 until 40) {
                    val a = i * 2 * PI.toFloat() / 40
                    val s = sin(a)
                    pts[i * 2] = cx + 13 * beat * 16 * s * s * s
                    pts[i * 2 + 1] = cy - 13 * beat * (13 * cos(a) - 5 * cos(2 * a) - 2 * cos(3 * a) - cos(4 * a))
                }
                p.poly(pts, if (pal == 0) Col.PINK else main)
            }
            12 -> {
                val y = cy + 40 - sin(t * 2) * 18
                for (i in 0 until 26) {
                    val k = (t * 1.4f + noise(i)) % 1f
                    p.circle(cx + (noise(i, 1) - 0.5f) * 80 * (0.4f + k), y + 120 + k * 130, 16 * (1 - k), Col.alpha(color(pal, k, t), 1 - k))
                }
                p.poly(floatArrayOf(cx, y - 230, cx + 65, y - 110, cx + 65, y + 100, cx - 65, y + 100, cx - 65, y - 110), Col.WHITE)
                p.poly(floatArrayOf(cx - 65, y + 20, cx - 125, y + 130, cx - 65, y + 100), main)
                p.poly(floatArrayOf(cx + 65, y + 20, cx + 125, y + 130, cx + 65, y + 100), main)
                p.circle(cx, y - 80, 34f, main)
            }
            13 -> {
                val tea = if (pal == 0) 0xFFB0390E.toInt() else main
                fun width(k: Float) = 95 + 40 * cos(k * 5.2f)
                val steps = 40
                for (i in 0 until (level * steps).toInt()) {
                    val k = i / steps.toFloat()
                    val w = width(k)
                    p.rect(cx - w, cy + 160 - (i + 1) * 8f, w * 2, 9f, tea)
                }
                for (i in 0 until steps) {
                    val y = cy + 160 - i * 8f
                    p.line(cx - width(i / 40f), y, cx - width((i + 1) / 40f), y - 8, Col.WHITE, 6f)
                    p.line(cx + width(i / 40f), y, cx + width((i + 1) / 40f), y - 8, Col.WHITE, 6f)
                }
                p.rect(cx - 170, cy + 170, 340f, 20f, Col.RED, 10f)
                for (i in 0..2) {
                    val k = (t * 0.4f + i / 3f) % 1f
                    p.circle(cx - 50 + i * 50 + sin(k * 8) * 20, cy - 170 - k * 60, 14 * (1 - k) + 3, Col.alpha(Col.WHITE, 0.5f * (1 - k)))
                }
            }
            14 -> {
                p.arc(cx, cy + 40, 200f, 180f, 180f, Col.DARK, 44f)
                for (i in 0 until (level * 36).toInt()) p.arc(cx, cy + 40, 200f, 180f + i * 5, 5.5f, color(pal, i / 36f, t), 44f)
                val a = PI.toFloat() * (1 + level) + sin(t * 9) * 0.015f
                p.line(cx, cy + 40, cx + cos(a) * 170, cy + 40 + sin(a) * 170, Col.WHITE, 10f)
                p.circle(cx, cy + 40, 24f, Col.WHITE)
            }
            else -> if (shape >= 16) drawMoreCharge(p, shape, pal, cx, cy, level, t, tilt, tiltY, main) else for (i in 0 until 60) {
                val k = (noise(i) + t * 0.1f) % 1f
                val r = 4 + 9 * abs(sin(t * 2 + i))
                val x = cx - 220 + noise(i, 1) * 440
                val y = cy - 220 + k * 440
                p.line(x - r, y, x + r, y, color(pal, i / 60f, t), 4f)
                p.line(x, y - r, x, y + r, color(pal, i / 60f, t), 4f)
            }
        }
    }
}

class ChargePage : Page("sarj", "Şarj Animasyonu", "Enerji") {
    override val fps get() = 30
    override val full get() = true
    override val alwaysFull get() = true
    override val needs get() = setOf(Need.TILT)
    private var nameUntil = 0L
    private fun change(env: Env, d: Int) {
        choose(env, "sarj.stil", (pick(env, "sarj.stil", Charge.STYLES.size) + d).mod(Charge.STYLES.size))
        nameUntil = env.uptime() + 1500
    }
    override val usesSwipe get() = true
    override fun tap(x: Float, y: Float, env: Env) = change(env, 1)
    override fun swipe(dir: Dir, env: Env) = change(env, if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1)
    override fun draw(p: Painter, env: Env) = drawCharge(p, env, null)

    /** [event] takıldı/çıkarıldı yazısı. */
    fun drawCharge(p: Painter, env: Env, event: String?) {
        val style = pick(env, "sarj.stil", Charge.STYLES.size)
        val b = env.battery()
        // Animasyon kameraların sağındaki alanın tam ortasında, büyütülmüş; yüzde ve bilgiler üstünde.
        val left = inset
        val cx = left + (vw - left) / 2
        val cy = vh / 2
        val scale = minOf((vw - left) / 470f, vh / 470f).coerceIn(0.8f, 1.35f)
        p.save()
        p.scale(scale, scale, cx, cy)
        Charge.draw(p, env, style, cx, cy)
        p.restore()
        fun shadow(s: String, y: Float, size: Float, color: Int, bold: Boolean = false) {
            p.text(s, cx + 2, y + 3, size, Col.alpha(Col.BG, 0.7f), Align.CENTER, bold)
            p.text(s, cx, y, size, color, Align.CENTER, bold)
        }
        shadow("%${b.level}", cy - 20, 130f, Col.WHITE, true)
        val time = b.minutesToFull?.takeIf { b.charging }?.let { "Dolmasına ${if (it >= 60) "${it / 60} sa " else ""}${it % 60} dk" }
        val power = b.watts?.takeIf { b.charging && it > 0.5f }?.let { String.format(TR, "%.0f W", it) }
        shadow(listOfNotNull(if (b.charging) "Şarj oluyor" else "Pilde", time).joinToString(" · "), cy + 66, 30f, env.accent, true)
        shadow(listOfNotNull(power, String.format(TR, "%.1f °C", b.tempC)).joinToString(" · "), cy + 104, 28f, Col.WHITE)
        if (event != null) {
            p.rect(cx - 190, 18f, 380f, 56f, Col.alpha(Col.DARK, 0.9f), 28f)
            p.text(event, cx, 46f, 30f, Col.WHITE, bold = true)
        }
        if (env.uptime() < nameUntil) {
            p.rect(cx - 200, vh - 150, 400f, 50f, Col.alpha(Col.DARK, 0.9f), 25f)
            p.text(Charge.STYLES[style], cx, vh - 125, 26f, Col.WHITE)
        }
    }
}

class UsagePage : Page("kullanim", "Kullanım İstatistiği", "Enerji") {
    override fun draw(p: Painter, env: Env) {
        val u = env.usage()
        fun time(m: Int) = if (m >= 60) "${m / 60} sa ${m % 60} dk" else "$m dk"
        p.text("Arka ekran bugün", W / 2, 34f, 30f, Col.GRAY)
        p.text(time(u.todayMin), W / 2, 100f, 80f, env.accent, bold = true)
        p.text("Toplam ${time(u.totalMin)} · ${u.sessions} açılış", W / 2, 168f, 28f, Col.WHITE)
        val max = maxOf(1, u.days.maxOrNull() ?: 1)
        for ((i, m) in u.days.takeLast(7).withIndex()) {
            val h = 150f * m / max
            p.rect(60f + i * 78f, 360f - h, 52f, maxOf(4f, h), env.accent, 10f)
            p.text(m.toString(), 86f + i * 78f, 384f, 22f, Col.GRAY)
        }
        p.text("Açıkken pilde harcanan: %${u.batteryUsed}", W / 2, 428f, 30f, Col.WHITE)
        p.text("(telefonun tamamı; ekran ayrı ölçülemez)", W / 2, 465f, 20f, Col.GRAY)
    }
}
