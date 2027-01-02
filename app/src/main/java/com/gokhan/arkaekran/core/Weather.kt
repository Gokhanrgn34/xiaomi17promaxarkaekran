package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Gerçek hava durumuna göre animasyonlu sahne; tema seçilebilir, dokunuş havayı değiştirmez. */
class WeatherPage : Page("hava", "Hava Durumu", "Canlı") {
    override val fps get() = 30
    override val full get() = true
    override val alwaysFull get() = true
    override val needs get() = setOf(Need.TILT)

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
        val THEMES = listOf("Gerçekçi", "Neon", "Çizgi film", "Sade", "Sinematik (yeni, daha gerçekçi)")
    }

    private fun mix(a: Int, b: Int, k: Float): Int {
        fun ch(shift: Int) = (((a shr shift) and 255) * (1 - k) + ((b shr shift) and 255) * k).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun sky(p: Painter, top: Int, bottom: Int) {
        val n = 24
        for (i in 0 until n) p.rect(0f, i * vh / n, vw, vh / n + 2, mix(top, bottom, i / (n - 1f)))
    }

    private fun puffy(p: Painter, x: Float, y: Float, s: Float, light: Int, shade: Int, outline: Int = 0) {
        val parts = floatArrayOf(0f, 0f, 40f, 46f, -22f, 54f, 100f, -4f, 42f, 150f, 6f, 32f, 60f, 10f, 44f)
        if (outline != 0) for (i in parts.indices step 3) p.circle(x + parts[i] * s, y + parts[i + 1] * s, (parts[i + 2] + 5) * s, outline)
        for (i in parts.indices step 3) p.circle(x + parts[i] * s, y + parts[i + 1] * s + 9 * s, parts[i + 2] * s, shade)
        for (i in parts.indices step 3) p.circle(x + parts[i] * s, y + parts[i + 1] * s, parts[i + 2] * s, light)
        p.rect(x - 8 * s, y + 8 * s, 190 * s, 38 * s, light, 18 * s)
    }

    private fun ridge(p: Painter, base: Float, amp: Float, seed: Float, color: Int) {
        val pts = ArrayList<Float>()
        var x = 0f
        while (x <= vw + 40) {
            pts.add(x); pts.add(base - amp * (0.5f + 0.5f * sin(x / 150f + seed)) - amp * 0.4f * sin(x / 61f + seed * 2))
            x += 40f
        }
        pts.add(vw + 40); pts.add(vh); pts.add(0f); pts.add(vh)
        p.poly(pts.toFloatArray(), color)
    }

    private fun counts(kind: Int) = intArrayOf(2, 4, 8, 0, 8, 8, 9)[kind]

    override fun draw(p: Painter, env: Env) {
        val w = env.weather()
        val preview = env.getInt("hava.onizle", -1)
        val kind = if (preview >= 0) preview else w?.let { kind(it.code) } ?: 1
        val day = w?.day ?: true
        val theme = env.getInt("hava.tema", 4).mod(THEMES.size)
        val tilt = env.tilt()?.first?.coerceIn(-40f, 40f) ?: 0f
        val wind = ((w?.wind ?: 8f) / 40f).coerceIn(0f, 1.2f)
        when (theme) {
            0 -> realistic(p, env, kind, day, wind, tilt)
            1 -> neon(p, env, kind, day, wind, tilt)
            2 -> cartoon(p, env, kind, day, wind, tilt)
            4 -> CinemaWeather.draw(p, env, vw, vh, kind, day, wind, tilt)
            else -> minimal(p, env, kind, day, wind, tilt)
        }
        overlay(p, env, w, kind, preview >= 0)
    }

    // ---- 1. Gerçekçi ----
    private fun realistic(p: Painter, env: Env, kind: Int, day: Boolean, wind: Float, tilt: Float) {
        val t = env.uptime() / 1000f
        val colors = when (kind) {
            0 -> if (day) 0xFF1565C0 to 0xFF90CAF9 else 0xFF040814 to 0xFF1A2A55
            1 -> if (day) 0xFF2C7BD0 to 0xFFA9D2F2 else 0xFF0A1128 to 0xFF273656
            2 -> if (day) 0xFF5F6F80 to 0xFFA3AFBC else 0xFF10151F to 0xFF2A3342
            3 -> if (day) 0xFF8E98A3 to 0xFFCBD0D6 else 0xFF20262E to 0xFF454E59
            4 -> if (day) 0xFF2E3A47 to 0xFF5B6978 else 0xFF0B0F16 to 0xFF222B36
            5 -> if (day) 0xFF76889C to 0xFFD4DEE8 else 0xFF1A2230 to 0xFF4A586B
            else -> if (day) 0xFF1A1F29 to 0xFF3E4857 else 0xFF07090D to 0xFF1C222C
        }
        sky(p, colors.first.toInt(), colors.second.toInt())
        val sx = vw * 0.74f + tilt * 0.8f
        val sy = 130f
        if (kind <= 1) {
            if (day) {
                glow(p, sx, sy, 260f, 0xFFFFE9A0.toInt(), 1.3f)
                for (i in 0 until 14) {
                    val a = i * PI.toFloat() / 7 + t * 0.15f
                    p.line(sx + cos(a) * 90, sy + sin(a) * 90, sx + cos(a) * (150 + 30 * sin(t + i)), sy + sin(a) * (150 + 30 * sin(t + i)), Col.alpha(0xFFFFF2B0.toInt(), 0.18f), 12f)
                }
                p.circle(sx, sy, 72f, 0xFFFFD54F.toInt())
                p.circle(sx, sy, 60f, 0xFFFFE680.toInt())
                for (i in 1..4) p.circle(sx - (sx - vw * 0.4f) * i * 0.25f, sy + (vh * 0.5f - sy) * i * 0.25f, 10f + i * 7, Col.alpha(0xFFFFF2B0.toInt(), 0.10f))
            } else {
                for (i in 0 until 110) p.circle(noise(i) * vw, noise(i, 1) * vh * 0.7f, 1.2f + 1.8f * noise(i, 3), Col.alpha(Col.WHITE, 0.25f + 0.75f * abs(sin(t * (0.6f + noise(i, 2)) + i))))
                glow(p, sx, sy, 190f, 0xFFDDE6FF.toInt(), 0.9f)
                p.circle(sx, sy, 62f, 0xFFF3F0DC.toInt())
                for ((dx, dy, r) in listOf(Triple(-18f, -10f, 12f), Triple(14f, 16f, 9f), Triple(18f, -22f, 6f), Triple(-10f, 26f, 7f))) p.circle(sx + dx, sy + dy, r, Col.alpha(0xFFB8B4A0.toInt(), 0.55f))
                val k = (t % 9f) / 9f
                if (k < 0.12f) p.line(vw * 0.1f + k * 3000, 40f + k * 900, vw * 0.1f + k * 3000 - 90, 40f + k * 900 - 30, Col.WHITE, 3f)
            }
        }
        val light = if (kind >= 6) 0xFF59616D.toInt() else if (kind >= 4) 0xFF9AA5B3.toInt() else if (kind == 2) 0xFFE2E8EF.toInt() else Col.WHITE
        val shade = if (kind >= 6) 0xFF3A404A.toInt() else if (kind >= 4) 0xFF737E8C.toInt() else 0xFFC4CDD8.toInt()
        val tint = if (day) 0f else 0.7f
        for (i in 0 until counts(kind)) {
            val d = i % 3
            val cx = ((t * (5 + d * 6 + wind * 14) + i * 233f) % (vw + 560f)) - 300f
            puffy(p, cx, 50f + (i % 4) * 46f + d * 12f, 0.8f + d * 0.35f, mix(light, 0xFF1A2236.toInt(), tint), mix(shade, 0xFF121828.toInt(), tint))
        }
        if (kind == 3) for (i in 0 until 12) p.rect(sin(t * 0.25f + i) * 120 - 120, 30f + i * 48, vw + 240, 56f, Col.alpha(if (day) Col.WHITE else 0xFFAAB4C0.toInt(), 0.11f), 28f)
        val far = mix(colors.second.toInt(), 0xFF0B2A3A.toInt(), 0.55f)
        val near = mix(colors.second.toInt(), 0xFF06141C.toInt(), 0.8f)
        if (kind != 5) { ridge(p, vh - 40, 70f, 1f, far); ridge(p, vh - 10, 50f, 4f, near) }
        else {
            var x = 0f
            while (x < vw) { p.rect(x, vh - 52 - 14 * sin(x / 90) - 6 * sin(x / 37), 18f, 90f, if (day) 0xFFF1F6FB.toInt() else 0xFF8C9AAE.toInt()); x += 16f }
        }
        val slant = (wind * 0.5f + tilt * 0.012f).coerceIn(-0.7f, 0.7f)
        if (kind == 4 || kind == 6) {
            val heavy = kind == 6
            for (layer in 0..2) {
                val n = (if (heavy) 60 else 42) + layer * 8
                for (i in 0 until n) {
                    val seed = i + layer * 100
                    val sp = 650f + layer * 330f + noise(seed) * 200
                    val y = (t * sp + noise(seed, 1) * 900) % (vh + 80) - 40
                    val x = (noise(seed, 2) * (vw + 300) + y * slant) % (vw + 300) - 100
                    val len = 16f + layer * 12
                    p.line(x, y, x - slant * len, y - len, Col.alpha(0xFFCFE6FF.toInt(), 0.28f + layer * 0.16f), 1.6f + layer)
                }
            }
            for (i in 0 until 16) {
                val k = (t * 2.2f + noise(i)) % 1f
                val gx = noise(i, 5) * vw
                p.arc(gx, vh - 26 + noise(i, 6) * 20, 4 + k * 20, 200f, 140f, Col.alpha(Col.WHITE, 0.55f * (1 - k)), 2f)
            }
            p.rect(0f, vh - 22, vw, 22f, Col.alpha(0xFFBFD8F0.toInt(), 0.12f))
        }
        if (kind == 5) for (layer in 0..2) for (i in 0 until 34 - layer * 4) {
            val seed = i + layer * 70
            val sp = 38f + layer * 38 + noise(seed) * 26
            val y = (t * sp + noise(seed, 1) * 700) % (vh + 30) - 15
            val x = ((noise(seed, 2) * (vw + 100) + y * slant * 0.5f + sin(t * 0.8f + seed) * (14f + layer * 8)) % (vw + 100) + vw + 100) % (vw + 100) - 50
            val r = 2f + layer * 2.2f + noise(seed, 3) * 2f
            p.circle(x, y, r * 2f, Col.alpha(Col.WHITE, 0.10f + 0.05f * layer))
            p.circle(x, y, r, Col.alpha(Col.WHITE, 0.55f + 0.15f * layer))
        }
        if (kind == 6) {
            val period = 4.2f
            val k = t % period
            if (k < 0.3f) {
                val n = (t / period).toInt()
                val bx = vw * (0.3f + 0.5f * noise(n))
                p.rect(0f, 0f, vw, vh, Col.alpha(Col.WHITE, 0.45f * (1 - k / 0.3f)))
                bolt(p, bx, 0f, bx + (noise(n, 1) - 0.5f) * 120, vh - 70, n * 7, 0xFFFFF3B0.toInt(), 4f)
                bolt(p, bx, vh * 0.35f, bx + (noise(n, 2) - 0.5f) * 260, vh - 120, n * 11, Col.alpha(0xFFFFF3B0.toInt(), 0.8f), 2.5f)
            }
        }
    }

    // ---- 2. Neon ----
    private fun neon(p: Painter, env: Env, kind: Int, day: Boolean, wind: Float, tilt: Float) {
        val t = env.uptime() / 1000f
        p.rect(0f, 0f, vw, vh, 0xFF05060C.toInt())
        for (i in 0 until 10) p.line(0f, vh - 20 - i * 18f * (1 + i * 0.25f), vw, vh - 20 - i * 18f * (1 + i * 0.25f), Col.alpha(0xFF7C3AED.toInt(), 0.18f - i * 0.012f), 2f)
        fun ring(x: Float, y: Float, r: Float, c: Int, wd: Float) {
            p.circle(x, y, r, Col.alpha(c, 0.14f), wd * 3.2f)
            p.circle(x, y, r, c, wd)
        }
        val sx = vw * 0.74f + tilt
        if (kind <= 1) {
            val c = if (day) 0xFFFFE600.toInt() else 0xFFB6C8FF.toInt()
            for (i in 0..2) ring(sx, 130f, 40f + i * 22 + 4 * sin(t * 2 + i), c, 4f)
            if (day) for (i in 0 until 12) { val a = i * PI.toFloat() / 6 + t * 0.3f; p.line(sx + cos(a) * 110, 130 + sin(a) * 110, sx + cos(a) * 140, 130 + sin(a) * 140, c, 5f) }
        }
        val cyan = 0xFF00E5FF.toInt()
        for (i in 0 until counts(kind)) {
            val cx = ((t * (8 + (i % 3) * 7) + i * 240f) % (vw + 500f)) - 260f
            val cy = 60f + (i % 4) * 50f
            for ((dx, dy, r) in listOf(Triple(0f, 0f, 38f), Triple(46f, -22f, 50f), Triple(100f, -4f, 40f))) { p.circle(cx + dx, cy + dy, r, Col.alpha(cyan, 0.12f), 12f); p.circle(cx + dx, cy + dy, r, cyan, 4f) }
        }
        val slant = (wind * 0.4f + tilt * 0.01f)
        if (kind == 4 || kind == 6) for (i in 0 until 90) {
            val y = (t * (500 + noise(i) * 500) + noise(i, 1) * 900) % (vh + 60) - 30
            val x = (noise(i, 2) * (vw + 200) + y * slant) % (vw + 200) - 60
            p.line(x, y, x - slant * 26, y - 26, Col.alpha(0xFFFF2BD6.toInt(), 0.9f), 3f)
        }
        if (kind == 5) for (i in 0 until 60) {
            val y = (t * (40 + noise(i) * 60) + noise(i, 1) * 700) % (vh + 30) - 15
            val x = noise(i, 2) * vw + sin(t + i) * 18
            val r = 5 + noise(i, 3) * 7
            p.line(x - r, y, x + r, y, Col.WHITE, 2f); p.line(x, y - r, x, y + r, Col.WHITE, 2f)
            p.line(x - r * .7f, y - r * .7f, x + r * .7f, y + r * .7f, Col.alpha(Col.WHITE, 0.8f), 2f)
        }
        if (kind == 3) for (i in 0 until 9) p.line(sin(t * 0.4f + i) * 80, 40f + i * 60, vw, 40f + i * 60, Col.alpha(0xFF9BE7FF.toInt(), 0.35f), 6f)
        if (kind == 6 && (t % 3.6f) < 0.25f) {
            val bx = vw * (0.3f + 0.4f * noise((t / 3.6f).toInt()))
            bolt(p, bx, 0f, bx + 40, vh - 40, (t / 3.6f).toInt(), 0xFFFFE600.toInt(), 5f)
        }
    }

    // ---- 3. Çizgi film ----
    private fun cartoon(p: Painter, env: Env, kind: Int, day: Boolean, wind: Float, tilt: Float) {
        val t = env.uptime() / 1000f
        val bg = when {
            !day -> 0xFF2B2D6E.toInt()
            kind == 0 -> 0xFF5BC0F8.toInt()
            kind == 1 -> 0xFF7CCBFA.toInt()
            kind == 2 -> 0xFF9DB4C8.toInt()
            kind == 3 -> 0xFFC3CDD6.toInt()
            kind == 4 -> 0xFF7F93AB.toInt()
            kind == 5 -> 0xFFBFD4E8.toInt()
            else -> 0xFF4C5568.toInt()
        }
        p.rect(0f, 0f, vw, vh, bg)
        p.rect(0f, vh - 60, vw, 60f, if (kind == 5) Col.WHITE else if (day) 0xFF58C46A.toInt() else 0xFF1F6B4C.toInt())
        val sx = vw * 0.74f
        if (kind <= 1) {
            if (day) {
                for (i in 0 until 10) { val a = i * PI.toFloat() / 5 + t * 0.5f; p.poly(floatArrayOf(sx + cos(a - .1f) * 82, 130 + sin(a - .1f) * 82, sx + cos(a) * 118, 130 + sin(a) * 118, sx + cos(a + .1f) * 82, 130 + sin(a + .1f) * 82), 0xFFFFC107.toInt()) }
                p.circle(sx, 130f, 70f, 0xFFFFD83A.toInt()); p.circle(sx, 130f, 70f, 0xFFE0A800.toInt(), 5f)
                p.circle(sx - 22, 118f, 7f, 0xFF3B2A00.toInt()); p.circle(sx + 22, 118f, 7f, 0xFF3B2A00.toInt())
                p.arc(sx, 134f, 34f, 20f, 140f, 0xFF3B2A00.toInt(), 6f)
            } else {
                p.circle(sx, 130f, 62f, 0xFFFFF4C2.toInt()); p.circle(sx + 26, 112f, 54f, bg)
                for (i in 0 until 30) p.circle(noise(i) * vw, noise(i, 1) * vh * 0.6f, 3f, Col.alpha(Col.WHITE, 0.4f + 0.6f * abs(sin(t + i))))
            }
        }
        val light = if (kind >= 4) 0xFFE3E8EE.toInt() else Col.WHITE
        for (i in 0 until counts(kind)) {
            val cx = ((t * (7 + (i % 3) * 6) + i * 230f) % (vw + 500f)) - 260f
            puffy(p, cx, 60f + (i % 4) * 46f, 0.9f + (i % 3) * 0.25f, light, light, 0xFF6C7A8C.toInt())
        }
        val slant = wind * 0.3f + tilt * 0.008f
        if (kind == 4 || kind == 6) for (i in 0 until 50) {
            val y = (t * (380 + noise(i) * 220) + noise(i, 1) * 900) % (vh + 40) - 20
            val x = (noise(i, 2) * (vw + 100) + y * slant) % (vw + 100) - 30
            p.circle(x, y + 6, 6f, 0xFF3A8DDE.toInt())
            p.poly(floatArrayOf(x, y - 12, x - 6, y + 4, x + 6, y + 4), 0xFF3A8DDE.toInt())
        }
        if (kind == 5) for (i in 0 until 40) {
            val y = (t * (50 + noise(i) * 50) + noise(i, 1) * 700) % (vh + 30) - 15
            val x = noise(i, 2) * vw + sin(t + i) * 16
            p.circle(x, y, 9f, 0xFF8FB0D0.toInt()); p.circle(x, y, 7f, Col.WHITE)
        }
        if (kind == 3) for (i in 0 until 6) p.rect(sin(t * 0.4f + i) * 80 - 80, 40f + i * 80, vw + 160, 36f, Col.alpha(Col.WHITE, 0.4f), 18f)
        if (kind == 6 && (t % 3.4f) < 0.35f) { val bx = vw * 0.55f; p.poly(floatArrayOf(bx, 130f, bx - 56, 300f, bx - 6, 300f, bx - 50, 460f, bx + 70, 260f, bx + 12, 260f, bx + 56, 130f), 0xFFFFE23B.toInt()) }
    }

    // ---- 4. Sade ----
    private fun minimal(p: Painter, env: Env, kind: Int, day: Boolean, wind: Float, tilt: Float) {
        val t = env.uptime() / 1000f
        p.rect(0f, 0f, vw, vh, 0xFF101216.toInt())
        val cx = vw * 0.76f
        val cy = 200f
        val white = Col.alpha(Col.WHITE, 0.92f)
        fun cloud(x: Float, y: Float, s: Float) {
            p.arc(x, y, 38 * s, 90f, 180f, white, 6f); p.arc(x + 44 * s, y - 20 * s, 50 * s, 160f, 200f, white, 6f)
            p.arc(x + 96 * s, y, 36 * s, 270f, 180f, white, 6f); p.line(x, y + 38 * s, x + 96 * s, y + 38 * s, white, 6f)
        }
        if (kind <= 1) {
            if (day) { p.circle(cx, cy, 52f, 0xFFFFC83D.toInt(), 6f); for (i in 0 until 8) { val a = i * PI.toFloat() / 4 + t * 0.3f; p.line(cx + cos(a) * 74, cy + sin(a) * 74, cx + cos(a) * 98, cy + sin(a) * 98, 0xFFFFC83D.toInt(), 6f) } }
            else { p.arc(cx, cy, 52f, 40f, 280f, 0xFFB6C8FF.toInt(), 6f) }
        }
        if (kind >= 1) cloud(cx - 50 + sin(t * 0.5f) * 16, cy + (if (kind == 1) 60 else 20), 1.5f)
        if (kind == 4 || kind == 6) for (i in 0 until 7) { val k = (t * 1.2f + i / 7f) % 1f; val x = cx - 60 + i * 24 - tilt; p.line(x, cy + 70 + k * 110, x - 7, cy + 94 + k * 110, Col.alpha(0xFF6CB8FF.toInt(), 1 - k), 5f) }
        if (kind == 5) for (i in 0 until 9) { val k = (t * 0.5f + i / 9f) % 1f; p.circle(cx - 70 + i * 18 + sin(t * 2 + i) * 6, cy + 70 + k * 120, 6f, Col.alpha(Col.WHITE, 1 - k)) }
        if (kind == 3) for (i in 0 until 4) p.line(cx - 90 + sin(t + i) * 10, cy - 30 + i * 28, cx + 90 + sin(t + i) * 10, cy - 30 + i * 28, Col.alpha(Col.WHITE, 0.6f), 6f)
        if (kind == 6) p.poly(floatArrayOf(cx + 6, cy + 40, cx - 30, cy + 110, cx - 4, cy + 110, cx - 20, cy + 170, cx + 34, cy + 90, cx + 8, cy + 90, cx + 26, cy + 40), if ((t % 3f) < 1.5f) 0xFFFFE23B.toInt() else Col.alpha(0xFFFFE23B.toInt(), 0.3f))
    }

    private fun overlay(p: Painter, env: Env, w: Weather?, kind: Int, forced: Boolean) {
        val left = inset + 28
        fun shadow(s: String, x: Float, y: Float, size: Float, bold: Boolean = false, align: Align = Align.LEFT, color: Int = Col.WHITE) {
            p.text(s, x + 2, y + 3, size, Col.alpha(Col.BG, 0.55f), align, bold)
            p.text(s, x, y, size, color, align, bold)
        }
        if (w == null) {
            shadow(env.weatherError() ?: "Hava durumu alınıyor…", left, 300f, 30f, true)
            shadow("Telefondan şehir yazabilirsin", left, 350f, 26f)
            return
        }
        shadow(w.city, left, 60f, 40f, true)
        shadow("${Math.round(w.temp)}°", left, 175f, 160f, true)
        shadow(if (forced) "Deneme: ${NAMES[kind]}" else NAMES[kind], left, 285f, 36f)
        shadow("Hissedilen ${Math.round(w.feels)}° · nem %${w.humidity} · rüzgâr ${Math.round(w.wind)} km/s", left, 332f, 26f)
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
