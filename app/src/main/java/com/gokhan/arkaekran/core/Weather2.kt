package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** "Sinematik" hava teması: katmanlı gökyüzü, hacimli bulutlar, derinlikli yağmur ve kar. Eski temalara dokunmaz. */
object CinemaWeather {
    private fun mix(a: Int, b: Int, k: Float): Int {
        val kk = k.coerceIn(0f, 1f)
        fun ch(s: Int) = (((a shr s) and 255) * (1 - kk) + ((b shr s) and 255) * kk).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun bloom(p: Painter, x: Float, y: Float, r: Float, c: Int, a: Float) {
        for (i in 0 until 16) {
            val k = i / 15f
            p.circle(x, y, r * (1f - k * 0.92f), Col.alpha(c, a * (0.02f + 0.07f * k * k)))
        }
    }

    fun draw(p: Painter, env: Env, vw: Float, vh: Float, kind: Int, day: Boolean, wind: Float, tilt: Float) {
        val t = env.uptime() / 1000f
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = env.now() }
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY) + cal.get(java.util.Calendar.MINUTE) / 60f
        // Altın saat: gün doğumu ve batımı çevresinde ufuk turuncuya döner.
        val golden = if (!day) 0f else maxOf(1f - abs(hour - 7f) / 1.6f, 1f - abs(hour - 18.2f) / 1.8f).coerceIn(0f, 1f)
        val overcast = when (kind) { 0 -> 0f; 1 -> 0.3f; 2 -> 0.65f; 3 -> 0.75f; 4 -> 0.85f; 5 -> 0.7f; else -> 1f }
        var top = if (day) 0xFF0F5CB8.toInt() else 0xFF03060F.toInt()
        var mid = if (day) 0xFF3C8FDB.toInt() else 0xFF0B1735.toInt()
        var low = if (day) 0xFF9FD0F2.toInt() else 0xFF233A66.toInt()
        top = mix(top, if (day) 0xFF39414D.toInt() else 0xFF080B12.toInt(), overcast)
        mid = mix(mid, if (day) 0xFF697480.toInt() else 0xFF121822.toInt(), overcast)
        low = mix(low, if (day) 0xFFA9B3BD.toInt() else 0xFF2A313D.toInt(), overcast)
        low = mix(low, 0xFFFF8A3D.toInt(), golden * 0.75f * (1 - overcast * 0.6f))
        mid = mix(mid, 0xFFB35A7A.toInt(), golden * 0.45f * (1 - overcast))
        val bands = 40
        for (i in 0 until bands) {
            val k = i / (bands - 1f)
            val c = if (k < 0.55f) mix(top, mid, k / 0.55f) else mix(mid, low, (k - 0.55f) / 0.45f)
            p.rect(0f, i * vh / bands, vw, vh / bands + 2, c)
        }
        val sx = vw * 0.72f + tilt * 0.9f
        val sy = if (golden > 0.2f) vh * (0.52f - 0.12f * (1 - golden)) else 140f
        // Güneş / ay
        if (kind <= 2 || kind == 3) {
            val vis = 1f - overcast * 0.75f
            if (day) {
                val sc = mix(0xFFFFF0B5.toInt(), 0xFFFFA24A.toInt(), golden)
                bloom(p, sx, sy, 330f, sc, vis)
                if (kind <= 1) for (i in 0 until 12) {
                    val a = i * PI.toFloat() / 6 + t * 0.05f
                    val l = 260f + 90f * sin(t * 0.7f + i)
                    p.line(sx, sy, sx + cos(a) * l, sy + sin(a) * l, Col.alpha(sc, 0.05f * vis), 22f)
                }
                p.circle(sx, sy, 58f, Col.alpha(sc, 0.95f * (0.5f + 0.5f * vis)))
                p.circle(sx, sy, 46f, Col.alpha(Col.WHITE, 0.85f * vis))
            } else {
                for (i in 0 until 130) {
                    val tw = 0.3f + 0.7f * abs(sin(t * (0.5f + noise(i, 2) * 1.5f) + i))
                    p.circle(noise(i) * vw, noise(i, 1) * vh * 0.66f, 0.8f + 1.8f * noise(i, 3), Col.alpha(0xFFE8F0FF.toInt(), tw * (1 - overcast)))
                }
                bloom(p, sx, sy, 230f, 0xFFB8CCFF.toInt(), 0.9f * vis)
                p.circle(sx, sy, 54f, 0xFFF4F1DE.toInt())
                p.circle(sx + 16f, sy - 6f, 50f, Col.alpha(mix(top, mid, 0.3f), 0.18f))
                for ((dx, dy, r) in listOf(Triple(-16f, -10f, 11f), Triple(14f, 14f, 8f), Triple(16f, -20f, 6f), Triple(-8f, 22f, 7f)))
                    p.circle(sx + dx, sy + dy, r, Col.alpha(0xFFB0AA92.toInt(), 0.5f))
                val k = (t % 11f) / 11f
                if (k < 0.1f && overcast < 0.5f) {
                    val x0 = vw * 0.15f + k * 3600; val y0 = 30f + k * 1100
                    for (j in 0 until 8) p.line(x0 - j * 12, y0 - j * 4, x0 - (j + 1) * 12, y0 - (j + 1) * 4, Col.alpha(Col.WHITE, 0.8f * (1 - j / 8f)), 3f - j * 0.3f)
                }
            }
        }
        // Uzak dağlar ve sis
        val farC = mix(low, if (day) 0xFF27506E.toInt() else 0xFF0A1424.toInt(), 0.45f)
        val midC = mix(low, if (day) 0xFF1A3C55.toInt() else 0xFF070F1B.toInt(), 0.7f)
        val nearC = mix(low, if (day) 0xFF0D2233.toInt() else 0xFF04080F.toInt(), 0.88f)
        ridge(p, vw, vh, vh - 120f, 90f, 1.3f, farC)
        for (i in 0 until 6) p.rect(0f, vh - 200f + i * 16, vw, 22f, Col.alpha(low, 0.08f))
        ridge(p, vw, vh, vh - 70f, 70f, 4.1f, midC)
        // Bulutlar: 3 derinlik katmanı, altları gölgeli, güneş tarafı aydınlık
        val cloudCount = intArrayOf(2, 4, 7, 5, 8, 7, 9)[kind.coerceIn(0, 6)]
        val lightC = if (day) mix(Col.WHITE, 0xFF7E8894.toInt(), overcast * 0.7f) else 0xFF3B4558.toInt()
        val shadeC = if (day) mix(0xFFB9C6D6.toInt(), 0xFF3A424D.toInt(), overcast) else 0xFF1B2230.toInt()
        val warm = if (golden > 0.1f) 0xFFFFB070.toInt() else lightC
        for (i in 0 until cloudCount) {
            val layer = i % 3
            val speed = 4f + layer * 5f + wind * 16f
            val cx = ((t * speed + i * 277f) % (vw + 700f)) - 350f
            val cy = 48f + (i % 4) * 44f + layer * 16f
            val s = 0.9f + layer * 0.45f
            for (j in 0 until 16) {
                val ox = (noise(i * 31 + j) - 0.5f) * 240f * s
                val oy = (noise(i * 31 + j, 1) - 0.5f) * 40f * s
                val r = (26f + noise(i * 31 + j, 2) * 42f) * s
                p.circle(cx + ox, cy + oy + r * 0.32f, r, Col.alpha(shadeC, 0.72f))
            }
            for (j in 0 until 16) {
                val ox = (noise(i * 31 + j) - 0.5f) * 240f * s
                val oy = (noise(i * 31 + j, 1) - 0.5f) * 40f * s
                val r = (26f + noise(i * 31 + j, 2) * 42f) * s
                val sun = ((sx - (cx + ox)) / vw).coerceIn(-1f, 1f)
                p.circle(cx + ox + sun * r * 0.18f, cy + oy - r * 0.12f, r * 0.82f, Col.alpha(mix(lightC, warm, golden * (0.5f + 0.5f * sun)), 0.9f))
            }
        }
        if (kind == 3) for (i in 0 until 9) {
            val yy = vh * 0.3f + i * 34f
            for (j in 0 until 6) p.rect(sin(t * 0.18f + i + j * 0.6f) * 160f - 160f + j * 0.1f, yy + j * 3f, vw + 320f, 44f, Col.alpha(if (day) 0xFFE8EDF2.toInt() else 0xFF8A95A5.toInt(), 0.035f), 22f)
        }
        ridge(p, vw, vh, vh - 22f, 46f, 7.3f, nearC)
        // Ön plan: çam ağaçları siluetleri
        var tx = -10f
        var n = 0
        while (tx < vw + 20) {
            val h = 46f + noise(n) * 60f
            val sway = sin(t * (0.6f + wind) + n) * (1.5f + wind * 5f)
            val bx = tx
            for (l in 0 until 4) {
                val w = (h * 0.34f) * (1f - l * 0.2f)
                val yy = vh - 6f - h * (0.22f + l * 0.23f)
                p.poly(floatArrayOf(bx + sway * l * 0.4f, yy - h * 0.3f, bx - w + sway * l * 0.2f, yy, bx + w + sway * l * 0.2f, yy), nearC)
            }
            tx += 26f + noise(n, 4) * 34f; n++
        }
        p.rect(0f, vh - 10f, vw, 14f, nearC)
        val slant = (wind * 0.45f + tilt * 0.012f).coerceIn(-0.6f, 0.6f)
        if (kind == 4 || kind == 6) {
            val heavy = kind == 6
            for (layer in 0..3) {
                val cnt = (if (heavy) 46 else 32) + layer * 10
                val sp = 620f + layer * 300f
                val len = 10f + layer * 12f
                val a = 0.12f + layer * 0.13f
                for (i in 0 until cnt) {
                    val sd = i + layer * 200
                    val y = (t * sp * (0.85f + noise(sd) * 0.3f) + noise(sd, 1) * 900f) % (vh + 100f) - 50f
                    val x = (noise(sd, 2) * (vw + 300f) + y * slant) % (vw + 300f) - 100f
                    p.line(x, y, x - slant * len, y - len, Col.alpha(0xFFD5E8FF.toInt(), a), 1f + layer * 0.7f)
                    p.line(x, y - len, x - slant * len * 1.6f, y - len * 1.7f, Col.alpha(0xFFD5E8FF.toInt(), a * 0.35f), 0.8f + layer * 0.5f)
                }
            }
            for (i in 0 until 26) {
                val k = (t * 2.4f + noise(i)) % 1f
                val gx = noise(i, 5) * vw
                val gy = vh - 8f + noise(i, 6) * 6f
                p.arc(gx, gy, 3f + k * 22f, 200f, 140f, Col.alpha(Col.WHITE, 0.5f * (1 - k)), 1.6f)
                p.arc(gx, gy, 1f + k * 12f, 200f, 140f, Col.alpha(Col.WHITE, 0.3f * (1 - k)), 1f)
            }
            for (i in 0 until 5) p.rect(0f, vh - 70f + i * 12, vw, 16f, Col.alpha(0xFFC5D8EA.toInt(), 0.05f))
        }
        if (kind == 5) {
            for (layer in 0..3) {
                val cnt = 44 - layer * 6
                for (i in 0 until cnt) {
                    val sd = i + layer * 90
                    val sp = 24f + layer * 34f + noise(sd) * 22f
                    val y = (t * sp + noise(sd, 1) * 700f) % (vh + 40f) - 20f
                    val x = ((noise(sd, 2) * (vw + 120f) + y * slant * 0.6f + sin(t * 0.7f + sd) * (10f + layer * 9f)) % (vw + 120f) + vw + 120f) % (vw + 120f) - 60f
                    val r = 1.6f + layer * 2.4f + noise(sd, 3) * 1.8f
                    if (layer == 3) p.circle(x, y, r * 3.2f, Col.alpha(Col.WHITE, 0.07f))
                    p.circle(x, y, r * 1.8f, Col.alpha(Col.WHITE, 0.10f))
                    p.circle(x, y, r, Col.alpha(Col.WHITE, 0.55f + 0.1f * layer))
                }
            }
            p.rect(0f, vh - 14f, vw, 16f, Col.alpha(0xFFF4F8FC.toInt(), 0.9f))
            var x = 0f
            while (x < vw) { p.circle(x, vh - 12f, 14f + 6f * sin(x / 47f), Col.alpha(0xFFFFFFFF.toInt(), 0.85f)); x += 18f }
        }
        if (kind == 6) {
            val period = 4.6f
            val k = t % period
            val n = (t / period).toInt()
            if (k < 0.5f) {
                val bx = vw * (0.2f + 0.6f * noise(n))
                val f = if (k < 0.08f) 1f else if (k < 0.16f) 0.2f else if (k < 0.24f) 0.8f else (0.5f - k) / 0.26f
                p.rect(0f, 0f, vw, vh, Col.alpha(0xFFDCE6FF.toInt(), 0.40f * f.coerceIn(0f, 1f)))
                bloom(p, bx, 60f, 260f, 0xFFCFE0FF.toInt(), f.coerceIn(0f, 1f))
                bolt2(p, bx, 0f, bx + (noise(n, 1) - 0.5f) * 140f, vh - 20f, n * 13, f.coerceIn(0f, 1f), 0)
            }
        }
        if (kind == 0 && day && golden < 0.3f) {
            for (i in 0 until 4) {
                val bx = ((t * (18f + i * 6f) + i * 310f) % (vw + 200f)) - 100f
                val by = 90f + i * 40f + sin(t * 0.8f + i) * 12f
                val fl = sin(t * 7f + i * 2f) * 6f
                p.line(bx - 12f, by - fl * 0.5f, bx, by + 4f, 0xFF10202B.toInt(), 2.2f)
                p.line(bx + 12f, by - fl * 0.5f, bx, by + 4f, 0xFF10202B.toInt(), 2.2f)
            }
        }
        // Son rötuş: kenar karartma (vinyet)
        for (i in 0 until 5) {
            val a = 0.025f + i * 0.006f
            p.rect(0f, 0f, 18f * (5 - i), vh, Col.alpha(0xFF000000.toInt(), a))
            p.rect(vw - 18f * (5 - i), 0f, 18f * (5 - i), vh, Col.alpha(0xFF000000.toInt(), a))
        }
    }

    private fun ridge(p: Painter, vw: Float, vh: Float, base: Float, amp: Float, seed: Float, c: Int) {
        val pts = ArrayList<Float>()
        var x = 0f
        while (x <= vw + 30) {
            pts.add(x); pts.add(base - amp * (0.5f + 0.5f * sin(x / 170f + seed)) - amp * 0.45f * sin(x / 67f + seed * 2.1f) - amp * 0.12f * sin(x / 23f + seed * 3f))
            x += 30f
        }
        pts.add(vw + 30); pts.add(vh); pts.add(0f); pts.add(vh)
        p.poly(pts.toFloatArray(), c)
    }

    private fun bolt2(p: Painter, x0: Float, y0: Float, x1: Float, y1: Float, seed: Int, a: Float, depth: Int) {
        var x = x0; var y = y0
        val steps = 14
        for (i in 1..steps) {
            val k = i / steps.toFloat()
            val nx = x0 + (x1 - x0) * k + (noise(seed + i) - 0.5f) * 64f * (1f - k * 0.3f)
            val ny = y0 + (y1 - y0) * k
            p.line(x, y, nx, ny, Col.alpha(0xFF9DB8FF.toInt(), 0.35f * a), 9f - depth * 3f)
            p.line(x, y, nx, ny, Col.alpha(Col.WHITE, a), 3.4f - depth)
            if (depth < 1 && i % 4 == 2) bolt2(p, nx, ny, nx + (noise(seed + i, 1) - 0.5f) * 220f, ny + (y1 - ny) * 0.5f, seed * 3 + i, a * 0.7f, depth + 1)
            x = nx; y = ny
        }
    }
}
