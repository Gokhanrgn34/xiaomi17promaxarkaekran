package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Ortak palet: 3 renk. */
internal val SCENE_PALS = listOf(
    "Okyanus" to intArrayOf(0xFF021B3A.toInt(), 0xFF0E7CB8.toInt(), 0xFF7FE0FF.toInt()),
    "Gün batımı" to intArrayOf(0xFF2B0B3A.toInt(), 0xFFE0456A.toInt(), 0xFFFFB347.toInt()),
    "Orman" to intArrayOf(0xFF031A10.toInt(), 0xFF1F8A4C.toInt(), 0xFFB6F27A.toInt()),
    "Mor gece" to intArrayOf(0xFF0B0620.toInt(), 0xFF6B3FD4.toInt(), 0xFFFF7AD9.toInt()),
    "Ateş" to intArrayOf(0xFF1A0500.toInt(), 0xFFE8410C.toInt(), 0xFFFFD84A.toInt()),
)

private fun lerpC(a: Int, b: Int, k: Float): Int {
    val kk = k.coerceIn(0f, 1f)
    fun ch(s: Int) = (((a shr s) and 255) * (1 - kk) + ((b shr s) and 255) * kk).toInt()
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}
private fun palAt(c: IntArray, k: Float): Int {
    val x = (k - Math.floor(k.toDouble()).toFloat()) * 2f
    return if (x < 1f) lerpC(c[0], c[1], x) else lerpC(c[1], c[2], x - 1f)
}

/** 50 canlı duvar kâğıdı: 10 tür × 5 renk. */
class LiveWallpaper : Page("duvar", "Canlı Duvar Kâğıdı", "Canlı") {
    override val fps get() = 30
    override val full get() = true
    override val alwaysFull get() = true
    override val usesSwipe get() = false
    override fun tap(x: Float, y: Float, env: Env) = choose(env, "duvar.stil", (pick(env, "duvar.stil", NAMES.size) + 1).mod(NAMES.size))

    companion object {
        val FAMILIES = listOf("Kutup ışığı", "Dalgalanan su", "Yıldız tüneli", "Lav lambası", "Şehir ışıkları", "Kum tepeleri", "Ateş böcekleri", "Galaksi", "Kabarcıklar", "Dönen çokgenler")
        val NAMES = FAMILIES.flatMap { f -> SCENE_PALS.map { "${it.first} · $f" } }
        val GROUPS = FAMILIES.flatMap { f -> SCENE_PALS.map { f } }
    }

    override fun draw(p: Painter, env: Env) {
        val i = pick(env, "duvar.stil", NAMES.size)
        val fam = i / SCENE_PALS.size
        val pal = SCENE_PALS[i % SCENE_PALS.size].second
        val t = env.uptime() / 1000f
        val speed = (env.getInt("duvar.hiz", 2) + 1) / 3f
        scene(p, fam, pal, t * speed)
    }

    private fun bg(p: Painter, a: Int, b: Int) {
        val n = 24
        for (i in 0 until n) p.rect(0f, i * vh / n, vw, vh / n + 2, lerpC(a, b, i / (n - 1f)))
    }

    private fun scene(p: Painter, fam: Int, c: IntArray, t: Float) {
        when (fam) {
            0 -> { // Kutup ışığı
                bg(p, 0xFF02040C.toInt(), lerpC(c[0], 0xFF02040C.toInt(), 0.4f))
                for (i in 0 until 70) p.circle(noise(i) * vw, noise(i, 1) * vh * 0.7f, 0.8f + noise(i, 2) * 1.4f, Col.alpha(Col.WHITE, 0.3f + 0.6f * abs(sin(t * 0.8f + i))))
                for (b in 0 until 4) for (x in 0 until 56) {
                    val xx = x * vw / 55f
                    val h = 140f + 90f * sin(xx / 120f + t * 0.5f + b * 1.7f) + 50f * sin(xx / 47f - t * 0.9f + b)
                    val y0 = vh * 0.2f + b * 46f + 30f * sin(xx / 200f + t * 0.3f)
                    val col = palAt(c, 0.55f + b * 0.18f + 0.1f * sin(t * 0.4f + x * 0.1f))
                    for (k in 0 until 6) p.rect(xx - 9f, y0 + k * h / 6f, 20f, h / 6f + 2, Col.alpha(col, 0.09f * (1f - k / 6f) + 0.01f))
                }
            }
            1 -> { // Dalgalanan su
                bg(p, c[0], lerpC(c[0], c[1], 0.5f))
                for (l in 0 until 14) {
                    val y = vh * 0.18f + l * 32f
                    val pts = ArrayList<Float>()
                    var x = -20f
                    while (x <= vw + 20f) { pts.add(x); pts.add(y + sin(x / (60f + l * 6f) + t * (0.9f + l * 0.07f)) * (8f + l * 1.6f)); x += 24f }
                    pts.add(vw + 20f); pts.add(vh + 10f); pts.add(-20f); pts.add(vh + 10f)
                    p.poly(pts.toFloatArray(), Col.alpha(palAt(c, 0.5f + l * 0.035f), 0.22f))
                }
                for (i in 0 until 22) {
                    val x = (noise(i) * vw + t * 12f) % vw
                    val y = vh * 0.25f + noise(i, 1) * vh * 0.7f
                    p.circle(x, y, 2f, Col.alpha(c[2], 0.5f * abs(sin(t + i))))
                }
            }
            2 -> { // Yıldız tüneli
                p.rect(0f, 0f, vw, vh, c[0])
                val cx = vw * 0.5f; val cy = vh * 0.5f
                for (i in 0 until 160) {
                    val k = (t * 0.35f * (0.5f + noise(i, 1)) + noise(i)) % 1f
                    val a = noise(i, 2) * 2 * PI.toFloat()
                    val r1 = k * k * vw * 0.75f
                    val r0 = maxOf(0f, (k - 0.07f) * (k - 0.07f) * vw * 0.75f)
                    p.line(cx + cos(a) * r0, cy + sin(a) * r0 * 0.75f, cx + cos(a) * r1, cy + sin(a) * r1 * 0.75f, Col.alpha(palAt(c, 0.6f + noise(i, 3) * 0.4f), k), 1f + k * 3f)
                }
                p.circle(cx, cy, 80f, Col.alpha(c[1], 0.08f)); p.circle(cx, cy, 36f, Col.alpha(c[2], 0.10f))
            }
            3 -> { // Lav lambası
                p.rect(0f, 0f, vw, vh, c[0])
                for (i in 0 until 9) {
                    val x = vw * (0.5f + 0.42f * sin(t * (0.15f + i * 0.03f) + i * 2f))
                    val y = vh * (0.5f + 0.46f * sin(t * (0.19f + i * 0.02f) + i * 3.1f))
                    val r = 70f + 50f * noise(i)
                    for (k in 0 until 6) p.circle(x, y, r * (1.5f - k * 0.16f), Col.alpha(palAt(c, 0.4f + i * 0.07f), 0.10f + k * 0.035f))
                }
            }
            4 -> { // Şehir ışıkları (bokeh)
                bg(p, c[0], lerpC(c[0], c[1], 0.35f))
                for (i in 0 until 70) {
                    val sp = 6f + noise(i, 3) * 16f
                    val x = (noise(i) * (vw + 200f) + t * sp) % (vw + 200f) - 100f
                    val y = vh * (0.3f + noise(i, 1) * 0.65f)
                    val r = 8f + noise(i, 2) * 34f
                    val pulse = 0.6f + 0.4f * sin(t * 0.8f + i)
                    val col = palAt(c, 0.5f + noise(i, 4) * 0.5f)
                    p.circle(x, y, r, Col.alpha(col, 0.10f * pulse)); p.circle(x, y, r * 0.7f, Col.alpha(col, 0.18f * pulse)); p.circle(x, y, r * 0.3f, Col.alpha(Col.WHITE, 0.16f * pulse))
                }
            }
            5 -> { // Kum tepeleri
                bg(p, lerpC(c[0], c[1], 0.4f), lerpC(c[1], c[2], 0.6f))
                for (l in 0 until 7) {
                    val pts = ArrayList<Float>()
                    val base = vh * 0.42f + l * 48f
                    var x = -20f
                    while (x <= vw + 20f) { pts.add(x); pts.add(base + sin(x / (120f + l * 22f) + l * 1.9f + t * 0.05f * (l + 1)) * (26f + l * 6f)); x += 26f }
                    pts.add(vw + 20f); pts.add(vh + 10f); pts.add(-20f); pts.add(vh + 10f)
                    p.poly(pts.toFloatArray(), lerpC(c[1], c[0], l / 7f * 0.9f))
                }
                p.circle(vw * 0.75f, vh * 0.22f, 44f, Col.alpha(c[2], 0.85f)); p.circle(vw * 0.75f, vh * 0.22f, 90f, Col.alpha(c[2], 0.12f))
            }
            6 -> { // Ateş böcekleri
                bg(p, 0xFF020806.toInt(), c[0])
                for (i in 0 until 55) {
                    val x = (noise(i) * vw + sin(t * 0.4f + i * 1.3f) * 60f + vw) % vw
                    val y = (noise(i, 1) * vh + cos(t * 0.33f + i * 0.9f) * 50f + vh) % vh
                    val g = (sin(t * (0.8f + noise(i, 2)) + i * 2f) * 0.5f + 0.5f)
                    val col = palAt(c, 0.7f + noise(i, 3) * 0.3f)
                    p.circle(x, y, 16f, Col.alpha(col, 0.10f * g)); p.circle(x, y, 7f, Col.alpha(col, 0.35f * g)); p.circle(x, y, 2.4f, Col.alpha(Col.WHITE, 0.9f * g))
                }
            }
            7 -> { // Galaksi
                p.rect(0f, 0f, vw, vh, 0xFF020208.toInt())
                val cx = vw / 2; val cy = vh / 2
                for (i in 0 until 420) {
                    val arm = i % 3
                    val r = 14f + (i / 3) * 1.6f
                    val a = arm * 2.094f + r * 0.022f + t * 0.12f
                    val x = cx + cos(a) * r * 1.35f + (noise(i) - 0.5f) * r * 0.35f
                    val y = cy + sin(a) * r * 0.82f + (noise(i, 1) - 0.5f) * r * 0.25f
                    p.circle(x, y, 1f + noise(i, 2) * 1.8f, Col.alpha(palAt(c, r / 330f), 0.35f + 0.5f * noise(i, 3)))
                }
                p.circle(cx, cy, 70f, Col.alpha(c[2], 0.10f)); p.circle(cx, cy, 30f, Col.alpha(Col.WHITE, 0.25f))
            }
            8 -> { // Kabarcıklar
                bg(p, c[0], lerpC(c[0], c[1], 0.6f))
                for (i in 0 until 40) {
                    val r = 6f + noise(i) * 30f
                    val y = vh + r - ((t * (20f + noise(i, 1) * 50f) + noise(i, 2) * vh * 2f) % (vh + r * 2))
                    val x = noise(i, 3) * vw + sin(t + i) * 16f
                    p.circle(x, y, r, Col.alpha(c[2], 0.10f)); p.circle(x, y, r, Col.alpha(c[2], 0.45f), 1.6f)
                    p.circle(x - r * 0.3f, y - r * 0.3f, r * 0.2f, Col.alpha(Col.WHITE, 0.6f))
                }
            }
            else -> { // Dönen çokgenler
                p.rect(0f, 0f, vw, vh, c[0])
                val cx = vw / 2; val cy = vh / 2
                for (k in 0 until 12) {
                    val r = 40f + k * 34f
                    val sides = 3 + k % 4
                    val pts = FloatArray(sides * 2)
                    val rot = t * (0.3f + k * 0.04f) * (if (k % 2 == 0) 1 else -1)
                    for (s in 0 until sides) { pts[s * 2] = cx + cos(rot + s * 2 * PI.toFloat() / sides) * r * 1.4f; pts[s * 2 + 1] = cy + sin(rot + s * 2 * PI.toFloat() / sides) * r }
                    for (s in 0 until sides) { val n = (s + 1) % sides; p.line(pts[s * 2], pts[s * 2 + 1], pts[n * 2], pts[n * 2 + 1], Col.alpha(palAt(c, k / 12f + t * 0.05f), 0.8f - k * 0.04f), 3f) }
                }
            }
        }
    }
}

/** 100 ambiyans ışığı: 20 tür × 5 renk; kenar ışıkları, sese ve çalan parçaya göre değişebilir. */
class AmbientLights : Page("ambiyans", "Ambiyans Işıkları", "Canlı") {
    override val fps get() = 40
    override val full get() = true
    override val alwaysFull get() = true
    override val needs get() = setOf(Need.AUDIO)
    override fun tap(x: Float, y: Float, env: Env) = choose(env, "ambiyans.stil", (pick(env, "ambiyans.stil", NAMES.size) + 1).mod(NAMES.size))

    companion object {
        val FAMILIES = listOf(
            "Nefes alan kenar", "Dönen ışık", "Çift dönen ışık", "Dalga", "Gökkuşağı akışı", "Nabız", "Köşe ışıkları", "Kayan yıldızlar", "Ateş", "Buz parıltısı",
            "Şimşek", "Radar", "Mum ışığı", "Aurora şeridi", "Disko", "Ekolayzer kenarı", "Bas flaşı", "Gezen spot", "Sinema kenarı", "Lav kenarı",
        )
        val NAMES = FAMILIES.flatMap { f -> SCENE_PALS.map { "${it.first} · $f" } }
        val GROUPS = FAMILIES.flatMap { f -> SCENE_PALS.map { f } }
        val SOURCES = listOf("Sadece animasyon", "Ses ritmi (müzik veya mikrofon)", "Çalan müzik/video parçasına göre renk", "Hem ses hem parça rengi")
    }

    private val sm = FloatArray(64)
    private var lvl = 0f
    private var bass = 0f

    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000f
        val src = env.getInt("ambiyans.kaynak", 0).mod(4)
        val i = pick(env, "ambiyans.stil", NAMES.size)
        val fam = i / SCENE_PALS.size
        var pal = SCENE_PALS[i % SCENE_PALS.size].second
        if (src >= 2) {
            val m = env.media()
            if (m != null && m.playing) {
                val h = (m.title.hashCode() and 0xFFFF) / 65535f
                pal = intArrayOf(hsv(h, 0.8f, 0.25f), hsv(h, 0.85f, 0.9f), hsv((h + 0.12f) % 1f, 0.5f, 1f))
            }
        }
        p.rect(0f, 0f, vw, vh, 0xFF000000.toInt())
        val live = if (src == 1 || src == 3) env.spectrum() else null
        if (live != null) for (k in sm.indices) sm[k] = sm[k] * 0.6f + live[k.coerceAtMost(live.size - 1)] * 0.4f
        else for (k in sm.indices) sm[k] = 0.35f + 0.25f * sin(t * 1.4f + k * 0.3f)
        lvl = (0 until 16).map { sm[it] }.average().toFloat()
        bass = (0 until 4).map { sm[it] }.average().toFloat()
        val gain = 0.55f + lvl * 0.9f
        val th = 30f
        val n = 140
        for (s in 0 until n) {
            val u = s / n.toFloat()
            val (col, a) = seg(fam, pal, u, t)
            if (a <= 0.01f) continue
            edge(p, u, col, (a * gain).coerceIn(0f, 1f), th)
        }
    }

    private fun seg(fam: Int, c: IntArray, u: Float, t: Float): Pair<Int, Float> {
        val bright = c[2]
        fun circ(d: Float) = abs(((u - d + 1.5f) % 1f) - 0.5f) * 2f
        return when (fam) {
            0 -> palAt(c, 0.6f + u * 0.3f) to (0.4f + 0.6f * (0.5f + 0.5f * sin(t * 1.6f)))
            1 -> palAt(c, u + t * 0.1f) to (1f - circ(t * 0.25f) * 3.5f).coerceAtLeast(0.06f)
            2 -> palAt(c, u) to maxOf((1f - circ(t * 0.22f) * 3.5f), (1f - circ(t * 0.22f + 0.5f) * 3.5f)).coerceAtLeast(0.06f)
            3 -> palAt(c, 0.6f + 0.3f * sin(u * 6f + t)) to (0.5f + 0.5f * sin(u * 12.566f - t * 3f))
            4 -> hsv((u + t * 0.08f) % 1f, 0.85f, 1f) to 0.75f
            5 -> bright to (bass * 1.3f + 0.15f * (0.5f + 0.5f * sin(t * 6f)))
            6 -> { val d = minOf(minOf(u, 1f - u), minOf(abs(u - 0.2f), minOf(abs(u - 0.5f), abs(u - 0.7f)))); palAt(c, 0.7f + u) to ((1f - d * 9f).coerceAtLeast(0.04f) * (0.6f + 0.4f * sin(t * 2f + u * 10f))) }
            7 -> { val k1 = circ((t * 0.31f) % 1f); val k2 = circ((t * 0.47f + 0.3f) % 1f); bright to maxOf(1f - k1 * 9f, 1f - k2 * 9f, 0.04f) }
            8 -> c[1] to (0.35f + 0.65f * noise((u * 40f).toInt() + (t * 14f).toInt() * 97, 3))
            9 -> bright to (if (noise((u * 60f).toInt(), (t * 5f).toInt()) > 0.75f) 1f else 0.18f)
            10 -> Col.WHITE to (if ((t * 1.7f) % 3f < 0.15f) 1f else if (noise((u * 30f).toInt(), (t * 2f).toInt()) > 0.93f) 0.7f else 0.03f)
            11 -> palAt(c, 0.8f) to (1f - circ((t * 0.5f) % 1f) * 4f).coerceAtLeast(0.03f)
            12 -> c[1] to (0.45f + 0.35f * noise((t * 8f).toInt(), 7) + 0.1f * sin(t * 3f + u * 5f))
            13 -> palAt(c, 0.5f + 0.4f * sin(t * 0.4f + u * 4f)) to (0.4f + 0.5f * sin(t * 0.7f + u * 9f).let { it * it })
            14 -> hsv(noise((u * 24f).toInt(), (t * 3f).toInt()), 0.9f, 1f) to (if (noise((u * 24f).toInt(), (t * 3f).toInt() + 50) > 0.4f) 0.95f else 0.1f)
            15 -> palAt(c, 0.5f + sm[(u * 60f).toInt().coerceIn(0, 63)] * 0.5f) to (sm[(u * 60f).toInt().coerceIn(0, 63)] * 1.6f + 0.04f)
            16 -> palAt(c, u) to (if (bass > 0.55f) 1f else 0.08f + bass * 0.3f)
            17 -> { val a1 = circ((0.5f + 0.5f * sin(t * 0.5f)) % 1f); val a2 = circ((0.5f + 0.5f * cos(t * 0.37f)) % 1f); palAt(c, u + 0.3f) to maxOf(1f - a1 * 5f, 1f - a2 * 5f, 0.03f) }
            18 -> palAt(c, 0.4f + 0.3f * sin(t * 0.2f)) to 0.55f
            else -> palAt(c, 0.5f + 0.4f * sin(u * 5f + t * 0.5f)) to (0.4f + 0.6f * (0.5f + 0.5f * sin(u * 8f - t * 0.9f)).let { it * it })
        }
    }

    /** Çevre üzerinde [u] konumundaki parçayı parlak şerit olarak çizer. */
    private fun edge(p: Painter, u: Float, col: Int, a: Float, th: Float) {
        val per = 2 * (vw + vh)
        val d = u * per
        val len = per / 140f + 1f
        fun bar(x: Float, y: Float, w: Float, h: Float, inward: Int) {
            for (k in 0 until 8) {
                val g = th * (1f + k * 0.55f)
                val al = a * (if (k == 0) 0.95f else 0.14f / k)
                when (inward) {
                    0 -> p.rect(x, 0f, w, g, Col.alpha(col, al))
                    1 -> p.rect(vw - g, y, g, h, Col.alpha(col, al))
                    2 -> p.rect(x, vh - g, w, g, Col.alpha(col, al))
                    else -> p.rect(0f, y, g, h, Col.alpha(col, al))
                }
            }
        }
        when {
            d < vw -> bar(d, 0f, len, 0f, 0)
            d < vw + vh -> bar(0f, d - vw, 0f, len, 1)
            d < 2 * vw + vh -> bar(vw - (d - vw - vh) - len, 0f, len, 0f, 2)
            else -> bar(0f, vh - (d - 2 * vw - vh) - len, 0f, len, 3)
        }
    }
}
