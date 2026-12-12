package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val W = Page.W
private const val H = Page.H

class WeatherPage : Page("hava", "Hava Durumu", "Canlı") {
    override val fps get() = 30
    override val full get() = true

    companion object {
        /** WMO hava kodu → 0 açık, 1 parçalı, 2 bulutlu, 3 sis, 4 yağmur, 5 kar, 6 fırtına. */
        fun kind(code: Int) = when (code) {
            0 -> 0
            1, 2 -> 1
            3 -> 2
            45, 48 -> 3
            in 51..67, in 80..82 -> 4
            in 71..77, 85, 86 -> 5
            in 95..99 -> 6
            else -> 2
        }
        val NAMES = listOf("Açık", "Parçalı bulutlu", "Bulutlu", "Sisli", "Yağmurlu", "Karlı", "Fırtınalı")
    }

    private fun cloud(p: Painter, x: Float, y: Float, s: Float, color: Int) {
        p.circle(x, y, 40 * s, color)
        p.circle(x + 46 * s, y - 20 * s, 52 * s, color)
        p.circle(x + 98 * s, y, 38 * s, color)
        p.rect(x - 4 * s, y, 106 * s, 39 * s, color, 14 * s)
    }

    private fun scene(p: Painter, env: Env, kind: Int, day: Boolean, x: Float, y: Float, w: Float, h: Float) {
        val t = env.uptime() / 1000f
        p.rect(x, y, w, h, if (!day) 0xFF0B1230.toInt() else if (kind >= 3) 0xFF3A4757.toInt() else 0xFF1E6FC4.toInt(), 0f)
        val sx = x + w - 130
        if (kind <= 1) {
            if (day) {
                for (i in 0 until 12) {
                    val a = i * PI.toFloat() / 6 + t * 0.4f
                    p.line(sx + cos(a) * 82, 120 + sin(a) * 82, sx + cos(a) * (110 + 8 * sin(t * 3 + i)), 120 + sin(a) * (110 + 8 * sin(t * 3 + i)), Col.YELLOW, 10f)
                }
                p.circle(sx, 120f, 68f, Col.YELLOW)
            } else {
                for (i in 0 until 60) p.circle(x + noise(i) * w, y + noise(i, 1) * h, 2 + 2 * abs(sin(t + i)), Col.alpha(Col.WHITE, 0.4f + 0.6f * abs(sin(t + i * 2))))
                p.circle(sx, 120f, 64f, 0xFFE8E8D0.toInt())
                p.circle(sx + 28, 102f, 54f, 0xFF0B1230.toInt())
            }
        }
        if (kind >= 1 && kind != 3) for (i in 0 until if (kind == 1) 3 else 6) {
            val cx = x + ((t * (12 + i * 6) + i * 210) % (w + 250)) - 160
            cloud(p, cx, 60f + (i % 3) * 55, 0.9f + (i % 2) * 0.4f, Col.alpha(if (kind >= 4) 0xFF9AA4B4.toInt() else Col.WHITE, 0.85f))
        }
        if (kind == 3) for (i in 0 until 8) p.rect(x + sin(t * 0.5f + i) * 80 - 60, 40f + i * 72, w + 120, 34f, Col.alpha(Col.WHITE, 0.18f), 17f)
        if (kind == 4 || kind == 6) for (i in 0 until 90) {
            val ry = (t * (500 + noise(i) * 300) + noise(i, 1) * 700) % (h + 40) - 20
            val rx = x + noise(i, 2) * (w + 80) - ry * 0.12f
            p.line(rx, ry, rx - 4, ry + 24, Col.alpha(Col.CYAN, 0.8f), 3f)
        }
        if (kind == 5) for (i in 0 until 80) {
            val ry = (t * (40 + noise(i) * 70) + noise(i, 1) * 700) % (h + 20) - 10
            p.circle(x + noise(i, 2) * w + sin(t + i) * 18, ry, 3 + noise(i, 3) * 5, Col.WHITE)
        }
        if (kind == 6 && (t % 3.3f) < 0.18f) {
            p.rect(x, y, w, h, Col.alpha(Col.WHITE, 0.35f))
            val bx = x + w * 0.55f
            p.poly(floatArrayOf(bx, 120f, bx - 50, 290f, bx - 5, 290f, bx - 45, 430f, bx + 60, 250f, bx + 10, 250f, bx + 50, 120f), Col.YELLOW)
        }
    }

    override fun tap(x: Float, y: Float, env: Env) {
        env.putInt("hava.onizle", (env.getInt("hava.onizle", -1) + 2).mod(8) - 1)
    }

    override fun draw(p: Painter, env: Env) {
        val w = env.weather()
        val preview = env.getInt("hava.onizle", -1)
        val kind = if (preview >= 0) preview else w?.let { kind(it.code) } ?: 1
        scene(p, env, kind, w?.day ?: true, 0f, 0f, vw, vh)
        val left = inset + 28
        if (w == null) {
            p.text(env.weatherError() ?: "Hava durumu alınıyor…", left, 300f, 30f, Col.WHITE, Align.LEFT, bold = true)
            p.text("Telefondan şehir yazabilirsin", left, 350f, 26f, Col.WHITE, Align.LEFT)
            return
        }
        p.text(w.city, left, 60f, 40f, Col.WHITE, Align.LEFT, bold = true)
        p.text("${Math.round(w.temp)}°", left, 175f, 160f, Col.WHITE, Align.LEFT, bold = true)
        p.text(if (preview >= 0) "Animasyon: ${NAMES[kind]}" else NAMES[kind], left, 285f, 36f, Col.WHITE, Align.LEFT)
        p.text("Hissedilen ${Math.round(w.feels)}° · nem %${w.humidity} · rüzgâr ${Math.round(w.wind)}", left, 332f, 26f, Col.WHITE, Align.LEFT)
        val step = (vw - inset - 40) / 5
        p.rect(inset + 16, 372f, vw - inset - 32, 118f, Col.alpha(Col.BG, 0.45f), 26f)
        val c = java.util.Calendar.getInstance().apply { timeInMillis = env.now() }
        for ((i, d) in w.daily.take(5).withIndex()) {
            val x = inset + 20 + step * i + step / 2
            val name = if (i == 0) "Bugün" else SHORT_DAYS[(c.get(java.util.Calendar.DAY_OF_WEEK) - 1 + i) % 7]
            p.text(name, x, 398f, 24f, Col.WHITE)
            p.text(listOf("☀", "⛅", "☁", "≡", "☂", "❄", "⚡")[kind(d.first)], x, 432f, 34f, Col.WHITE)
            p.text("${Math.round(d.second)}°/${Math.round(d.third)}°", x, 468f, 24f, Col.WHITE)
        }
        p.text("Open-Meteo", vw - 16, 24f, 18f, Col.alpha(Col.WHITE, 0.7f), Align.RIGHT)
    }
}

/** Çalan müziğe göre ekolayzer ve ışık gösterileri. */
class MusicShow : Page("ekolayzer", "Müzik Işık Gösterisi", "Canlı") {
    override val fps get() = 40
    override val full get() = true
    override val needs get() = setOf(Need.AUDIO)
    override val usesSwipe get() = true
    private var nameUntil = 0L
    private val smooth = FloatArray(32)
    private val peaks = FloatArray(32)

    private fun change(env: Env, d: Int) {
        choose(env, "muzik.stil", (pick(env, "muzik.stil", STYLES.size) + d).mod(STYLES.size))
        nameUntil = env.uptime() + 1500
    }
    override fun tap(x: Float, y: Float, env: Env) = change(env, 1)
    override fun swipe(dir: Dir, env: Env) = change(env, if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1)

    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000f
        val live = env.spectrum()
        val playing = env.media()?.playing == true
        for (i in 0 until 32) {
            // Ses verisi yoksa, müzik çalarken ritim taklit edilir.
            val target = live?.getOrNull(i * live.size / 32)
                ?: if (playing) abs(sin(t * (3 + noise(i) * 5) + i)) * (0.35f + 0.6f * abs(sin(t * 4.2f))) else 0.04f
            smooth[i] += (target - smooth[i]) * if (target > smooth[i]) 0.55f else 0.18f
        }
        val bass = (smooth[0] + smooth[1] + smooth[2] + smooth[3]) / 4
        val style = pick(env, "muzik.stil", STYLES.size)
        val cx = inset + (vw - inset) / 2
        val cy = vh / 2
        when (style) {
            0 -> for (i in 0 until 32) {
                val h = 12 + smooth[i] * (vh - 60)
                p.rect(i * vw / 32 + 3, vh - h, vw / 32 - 6, h, hsv(i / 32f + t * 0.05f), 10f)
            }
            1 -> for (i in 0 until 32) {
                val h = 6 + smooth[i] * (vh / 2 - 10)
                p.rect(i * vw / 32 + 3, cy - h, vw / 32 - 6, h * 2, hsv(0.5f + smooth[i] * 0.4f), 12f)
            }
            2 -> {
                for (i in 0 until 64) {
                    val v = smooth[if (i < 32) i else 63 - i]
                    val a = i * PI.toFloat() / 32 + t * 0.3f
                    val r = 110 + bass * 40
                    p.line(cx + cos(a) * r, cy + sin(a) * r, cx + cos(a) * (r + 10 + v * 170), cy + sin(a) * (r + 10 + v * 170), hsv(i / 64f), 9f)
                }
                p.circle(cx, cy, 80 + bass * 60, Col.alpha(env.accent, 0.8f))
            }
            3 -> {
                val cols = (vw / 32).toInt()
                val rows = (vh / 32).toInt()
                for (c in 0 until cols) {
                    val h = (smooth[c * 32 / cols] * rows).toInt()
                    for (r in 0 until rows) p.circle(c * 32f + 16, vh - 16 - r * 32, 13f, if (r <= h) hsv(0.33f - r.toFloat() / rows * 0.33f) else 0xFF121214.toInt())
                }
            }
            4 -> {
                val (lx, y1, y2) = Panel.lenses(env)
                p.rect(0f, 0f, vw, vh, Col.alpha(hsv(t * 0.1f), bass * 0.5f))
                for (y in floatArrayOf(y1, y2)) for (i in 0..4) p.circle(lx, y, Panel.lensRadius(env) + i * 26 * (0.3f + bass), Col.alpha(hsv(t * 0.2f + i * 0.12f), 1 - i / 6f), 10f)
                for (i in 0 until 32) p.circle(cx + (noise(i) - 0.5f) * (vw - inset), noise(i, 1) * vh, 6 + smooth[i] * 60, Col.alpha(hsv(i / 32f), 0.6f))
            }
            5 -> for (layer in 0..2) {
                var px = 0f
                var py = cy
                for (i in 0..64) {
                    val x = i * vw / 64
                    val y = cy + sin(i * 0.4f + t * (5 + layer * 2)) * smooth[i * 31 / 64] * (260 - layer * 60)
                    if (i > 0) p.line(px, py, x, y, hsv(layer * 0.3f + t * 0.1f), 9f - layer * 2)
                    px = x; py = y
                }
            }
            6 -> for (i in 0 until 120) {
                val v = smooth[i % 32]
                val k = (t * 0.25f + noise(i)) % 1f
                val a = noise(i, 1) * 2 * PI.toFloat()
                val r = k * (200 + v * 400)
                p.circle(cx + cos(a) * r, cy + sin(a) * r, 2 + v * 18, hsv(noise(i, 2) + t * 0.05f))
            }
            7 -> {
                p.rect(0f, 0f, vw, vh, hsv((t * 2.0f).toInt() * 0.21f, 1f, 0.15f + bass * 0.85f))
                p.text("♫", cx, cy, 200 + bass * 200, Col.WHITE)
            }
            8 -> { // Çubuklar ve dalgalar
                for (i in 0 until 32) {
                    peaks[i] = maxOf(peaks[i] - 0.012f, smooth[i])
                    val h = 10 + smooth[i] * (vh - 90)
                    val x = i * vw / 32
                    p.rect(x + 3, vh - h, vw / 32 - 6, h, hsv(0.6f - smooth[i] * 0.5f), 6f)
                    p.rect(x + 3, vh - 10 - peaks[i] * (vh - 90) - 8, vw / 32 - 6, 6f, Col.WHITE)
                }
                var px = 0f; var py = cy
                for (i in 0..96) {
                    val x = i * vw / 96
                    val y = cy + sin(i * 0.3f + t * 6) * (10 + smooth[i * 31 / 96] * 150)
                    if (i > 0) p.line(px, py, x, y, Col.alpha(Col.WHITE, 0.85f), 4f)
                    px = x; py = y
                }
            }
            9 -> { // Ambiyans: süzülen renkli lekeler
                p.rect(0f, 0f, vw, vh, hsv(t * 0.03f, 0.8f, 0.12f + bass * 0.2f))
                for (i in 0 until 9) {
                    val r = 70 + smooth[i * 3] * 130 + bass * 40
                    val x = cx + sin(t * (0.3f + i * 0.07f) + i) * (vw - inset) * 0.4f
                    val y = cy + cos(t * (0.25f + i * 0.05f) + i * 2) * vh * 0.35f
                    for (k in 3 downTo 0) p.circle(x, y, r * (1 + k * 0.35f), Col.alpha(hsv(i / 9f + t * 0.04f), 0.10f + 0.07f * (3 - k)))
                }
            }
            10 -> { // Pil: dönen kareler
                for (i in 0 until 12) {
                    val s = 40 + i * 38 + smooth[i * 2] * 60
                    p.save(); p.rotate(t * (20 + i * 6) * (if (i % 2 == 0) 1 else -1) + bass * 40, cx, cy)
                    p.rect(cx - s / 2, cy - s / 2, s, s, Col.alpha(hsv(i / 12f + t * 0.1f), 0.5f + smooth[i * 2] * 0.5f), 4f, 5f)
                    p.restore()
                }
            }
            11 -> { // Simya: Lissajous eğrileri
                for (layer in 0..2) {
                    var px = 0f; var py = 0f
                    for (i in 0..160) {
                        val a = i / 160f * 2 * PI.toFloat()
                        val k = 2 + layer + (smooth[layer * 4] * 3).toInt()
                        val x = cx + sin(a * k + t) * ((vw - inset) * 0.36f) * (0.5f + smooth[layer * 8 + 2])
                        val y = cy + sin(a * (k + 1) + t * 1.3f) * vh * 0.4f * (0.5f + smooth[layer * 8 + 4])
                        if (i > 0) p.line(px, py, x, y, hsv(layer * 0.3f + a / 12 + t * 0.1f), 5f)
                        px = x; py = y
                    }
                }
            }
            12 -> { // Tünel: büyüyen halkalar
                for (i in 0 until 14) {
                    val k = ((t * 0.5f + i / 14f) % 1f)
                    p.circle(cx, cy, k * k * 520 + bass * 60, Col.alpha(hsv(i / 14f + t * 0.1f), 1 - k), 4 + k * 16 + bass * 12)
                }
                p.circle(cx, cy, 30 + bass * 90, Col.alpha(Col.WHITE, 0.9f))
            }
            13 -> { // Dikenler
                for (i in 0 until 96) {
                    val v = smooth[i % 32]
                    val a = i * 2 * PI.toFloat() / 96 + t * 0.2f
                    val r0 = 60 + bass * 30
                    val len = 20 + v * 300
                    p.line(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * (r0 + len), cy + sin(a) * (r0 + len), hsv(i / 96f + t * 0.1f), 6f)
                    p.circle(cx + cos(a) * (r0 + len + 10), cy + sin(a) * (r0 + len + 10), 5f, Col.WHITE)
                }
            }
            14 -> { // Kaleydoskop
                for (seg in 0 until 6) {
                    p.save(); p.rotate(seg * 60f + t * 8, cx, cy)
                    for (i in 0 until 16) {
                        val v = smooth[i * 2]
                        p.circle(cx + 40 + i * 22, cy + sin(t * 2 + i) * 40 * v, 6 + v * 22, hsv(i / 16f + seg / 6f + t * 0.05f))
                    }
                    p.restore()
                }
            }
            15 -> { // Osiloskop
                for (g in 1 until 8) p.line(inset, vh * g / 8, vw, vh * g / 8, Col.alpha(Col.GREEN, 0.12f), 2f)
                for (g in 0..10) p.line(inset + (vw - inset) * g / 10, 0f, inset + (vw - inset) * g / 10, vh, Col.alpha(Col.GREEN, 0.12f), 2f)
                var px = inset; var py = cy
                for (i in 0..120) {
                    val x = inset + i * (vw - inset) / 120
                    val v = smooth[(i * 31 / 120)]
                    val y = cy + sin(i * 0.35f + t * 9) * v * 230 + sin(i * 0.9f - t * 4) * v * 60
                    if (i > 0) { p.line(px, py, x, y, Col.alpha(Col.GREEN, 0.35f), 12f); p.line(px, py, x, y, Col.GREEN, 4f) }
                    px = x; py = y
                }
            }
            16 -> { // Yağan parlak çubuklar
                for (i in 0 until 32) {
                    peaks[i] = maxOf(peaks[i] - 0.02f, smooth[i])
                    val x = i * vw / 32
                    for (k in 0 until 8) {
                        val y = (peaks[i] * vh - k * 44f)
                        if (y > 0) p.rect(x + 4, vh - y, vw / 32 - 8, 36f, Col.alpha(hsv(0.55f + i / 70f), 1 - k / 8f), 8f)
                    }
                }
            }
            else -> drawMoreMusic(p, env, style, vw, vh, inset, smooth, peaks, bass, t)
        }
        val m = env.media()
        if (m != null && env.getInt("muzik.bilgi", 1) == 1) {
            p.rect(inset + 16, 10f, vw - inset - 32, 48f, Col.alpha(Col.BG, 0.5f), 24f)
            p.text(fit(p, "${m.title} — ${m.artist}", 26f, vw - inset - 60), cx, 34f, 26f, Col.WHITE)
        }
        if (env.uptime() < nameUntil) p.text(STYLES[style], cx, 90f, 32f, Col.WHITE, bold = true)
    }

    companion object {
        val STYLES = listOf("Çubuklar", "Ayna", "Çember", "LED ekolayzer", "Kamera ışıkları", "Dalga", "Parçacık patlaması", "Disko",
            "Çubuklar ve dalgalar", "Ambiyans", "Pil", "Simya", "Tünel", "Dikenler", "Kaleydoskop", "Osiloskop", "Yağan çubuklar",
            "Spiral galaksi", "Kalp atışı", "Piyano", "Ateş", "Su halkaları", "Dişliler", "Yıldız patlaması", "Izgara yüzey", "Çift halka", "Kar taneleri",
            "Elmaslar", "Dijital yağmur", "Sinüs telleri", "Nabız ızgarası", "Işık hızı", "Yatay çubuklar", "Dalgalanan blob", "Zikzak şimşek",
            "Örümcek ağı", "Neon üçgenler", "Ayna çubuklar", "Konfeti", "Güneş doğuşu", "Gökkuşağı şeritleri", "Lazerler", "Kamera gözleri",
            "Hücreler", "Sonsuzluk", "Yelpaze", "Aurora", "Piksel patlaması", "Nota yağmuru", "Dairesel spektrum")
    }
}

/** Fotoğrafı çekilenin kameralara bakması için hareketli, sesli çizimler. */
class AttentionPage : Page("bakburaya", "Bak Buraya!", "Canlı") {
    override val fps get() = 30
    override val full get() = true
    override val usesSwipe get() = true
    private var soundAt = 0L
    private val scenes = listOf("Gözler", "Maymun", "Kedi ve balık", "Zıplayan top", "Konfeti", "Kuş")

    private fun scene(env: Env) = env.getInt("bak.sahne", 0).mod(scenes.size)
    override fun tap(x: Float, y: Float, env: Env) { env.beep(scene(env)); soundAt = env.uptime() }
    override fun swipe(dir: Dir, env: Env) {
        env.putInt("bak.sahne", (scene(env) + if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1).mod(scenes.size))
    }

    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000f
        val (x, y1, y2) = Panel.lenses(env)
        val r = Panel.lensRadius(env)
        if (env.getInt("bak.ses", 0) == 1 && env.uptime() - soundAt > 2500) { env.beep(scene(env)); soundAt = env.uptime() }
        val mid = (y1 + y2) / 2
        // Hareketli ögeler kameraların hemen yanında durur ki bakış objektife gitsin.
        val near = x + r + 80
        when (scene(env)) {
            0 -> {
                drawLenses(p, env, 4)
                for (y in floatArrayOf(y1, y2)) {
                    p.circle(near + 40, y, 78f, Col.WHITE)
                    p.circle(near + 40 - 30 + sin(t * 5) * 14, y + cos(t * 3) * 25, 34f, Col.BG)
                }
            }
            1 -> {
                val peek = sin(t * 2.5f) * 60
                val mx = near + 90 + peek
                p.circle(mx - 110, mid, 55f, 0xFF8D5524.toInt()); p.circle(mx + 110, mid, 55f, 0xFF8D5524.toInt())
                p.circle(mx, mid, 130f, 0xFF8D5524.toInt())
                p.circle(mx, mid + 30, 90f, 0xFFF1C27D.toInt())
                p.circle(mx - 45, mid - 40, 24f, Col.WHITE); p.circle(mx + 45, mid - 40, 24f, Col.WHITE)
                p.circle(mx - 45, mid - 40, 11f, Col.BG); p.circle(mx + 45, mid - 40, 11f, Col.BG)
                if ((t % 2) < 1) p.circle(mx, mid + 65, 28f, 0xFF7A1F1F.toInt()) else p.arc(mx, mid + 45, 38f, 20f, 140f, Col.BG, 10f)
                for (y in floatArrayOf(y1, y2)) p.circle(x, y, r + 12 + abs(sin(t * 6)) * 14, Col.YELLOW, 14f)
            }
            2 -> {
                val a = t * 2.2f
                val fx = x + cos(a) * (r + 40)
                val fy = mid + sin(a) * (mid - 60)
                p.circle(fx, fy, 30f, Col.ORANGE)
                p.poly(floatArrayOf(fx - 20, fy, fx - 62, fy - 26, fx - 62, fy + 26), Col.ORANGE)
                p.circle(fx + 12, fy - 8, 5f, Col.BG)
                val cx = near + 200
                p.poly(floatArrayOf(cx - 120, mid - 60, cx - 100, mid - 190, cx - 30, mid - 100), Col.GRAY)
                p.poly(floatArrayOf(cx + 120, mid - 60, cx + 100, mid - 190, cx + 30, mid - 100), Col.GRAY)
                p.circle(cx, mid, 125f, Col.GRAY)
                for (s in intArrayOf(-1, 1)) {
                    p.circle(cx + s * 48, mid - 25, 30f, Col.GREEN)
                    p.circle(cx + s * 48 - 12 + cos(a) * 6, mid - 25 + sin(a) * 12, 13f, Col.BG)
                    for (k in -1..1) p.line(cx + s * 30, mid + 40 + k * 14, cx + s * 150, mid + 30 + k * 34, Col.WHITE, 3f)
                }
                p.poly(floatArrayOf(cx - 16, mid + 20, cx + 16, mid + 20, cx, mid + 40), Col.PINK)
            }
            3 -> {
                val k = abs(sin(t * 3.2f))
                val by = 540 - k * 460
                p.circle(near + 20, by, 70f, Col.RED)
                p.circle(near - 5, by - 25, 18f, Col.alpha(Col.WHITE, 0.8f))
                p.rect(near - 60 - k * 20, 560f, 160 + k * 40, 14f, Col.alpha(Col.WHITE, 0.2f), 7f)
                drawLenses(p, env, 3)
            }
            4 -> {
                for (i in 0 until 150) {
                    val k = (t * (0.25f + noise(i) * 0.5f) + noise(i, 1)) % 1f
                    val px = noise(i, 2) * vw
                    p.save(); p.rotate(t * 300 + i * 40, px, k * vh); p.rect(px - 9, k * vh - 4, 18f, 9f, Col.ACCENTS[i % 7]); p.restore()
                }
                drawLenses(p, env, 6)
            }
            else -> {
                val bx = near + 70
                val hop = abs(sin(t * 7)) * 22
                p.circle(bx, mid - hop, 100f, Col.YELLOW)
                p.circle(bx - 40, mid - 80 - hop, 58f, Col.YELLOW)
                p.circle(bx - 58, mid - 94 - hop, 12f, Col.BG)
                val open = if ((t * 4).toInt() % 2 == 0) 22f else 4f
                p.poly(floatArrayOf(bx - 92, mid - 84 - hop, bx - 150, mid - 70 - open - hop, bx - 90, mid - 66 - hop), Col.ORANGE)
                p.poly(floatArrayOf(bx - 92, mid - 70 - hop, bx - 150, mid - 60 + open - hop, bx - 88, mid - 52 - hop), Col.ORANGE)
                p.poly(floatArrayOf(bx - 10, mid - hop, bx + 100, mid - 30 - sin(t * 12) * 70 - hop, bx + 60, mid + 30 - hop), Col.ORANGE)
                p.text("cik cik!", bx + 200, mid - 130, 44f, Col.alpha(Col.WHITE, abs(sin(t * 3))), bold = true)
                drawLenses(p, env, 2)
            }
        }
        p.text("${scenes[scene(env)]} · dokun: ses · kaydır: sahne", inset + (vw - inset) / 2, 26f, 22f, Col.GRAY)
    }
}
