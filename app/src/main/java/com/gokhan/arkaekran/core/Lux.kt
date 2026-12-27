package com.gokhan.arkaekran.core

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Xiaomi arka ekran saatlerine benzeyen tasarımlar: cam kadran (yeşil/mor tarzı), bordo kapsül sanatı ve
 * neon çerçeve; hepsi çok renkli. Çizim 680×596'lık bir alanda, merkez (0,0) olacak biçimde yapılır.
 */
class LuxClock : Page("luxsaat", "Xiaomi Tarzı Saat", "Saat") {
    override val alwaysFull get() = true
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true

    companion object {
        val STYLES = listOf(
            "Cam kadran", "Cam kadran (çizgili)", "Cam kadran (rakamlı)", "Kapsül sanat", "Kapsül sanat (dijital yazılı)",
            "Neon çerçeve (dijital)", "Neon çerçeve (analog)",
        )
        val COLORS = listOf("Zümrüt yeşil", "Mor", "Bordo", "Okyanus mavisi", "Gümüş", "Turuncu", "Pembe", "Altın", "Buz mavisi", "Gökkuşağı")
        // kenar parlaklığı, iç ışık, koyu fon, ibre
        private val P = arrayOf(
            intArrayOf(0xFF3DFFC0.toInt(), 0xFF00C98A.toInt(), 0xFF031A18.toInt(), 0xFFEFFFF8.toInt()),
            intArrayOf(0xFFB37BFF.toInt(), 0xFF6A3DFF.toInt(), 0xFF0D0620.toInt(), 0xFFF3ECFF.toInt()),
            intArrayOf(0xFFFF7A5C.toInt(), 0xFFFF3D4A.toInt(), 0xFF1C0508.toInt(), 0xFFFFE3D6.toInt()),
            intArrayOf(0xFF3DB8FF.toInt(), 0xFF0A6CFF.toInt(), 0xFF020B20.toInt(), 0xFFE2F4FF.toInt()),
            intArrayOf(0xFFFFFFFF.toInt(), 0xFF9FB3CC.toInt(), 0xFF0C1117.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0xFFFFA23D.toInt(), 0xFFFF6A00.toInt(), 0xFF1C0C00.toInt(), 0xFFFFEBD2.toInt()),
            intArrayOf(0xFFFF6AD0.toInt(), 0xFFFF2E93.toInt(), 0xFF1C0414.toInt(), 0xFFFFE0F2.toInt()),
            intArrayOf(0xFFFFD84D.toInt(), 0xFFFFA500.toInt(), 0xFF1A1200.toInt(), 0xFFFFF6D0.toInt()),
            intArrayOf(0xFF9FF4FF.toInt(), 0xFF33C8E8.toInt(), 0xFF021820.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0, 0, 0, 0),
        )
        private val DAYS = listOf("Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi")
        private val MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
        private const val TAU = 6.2831855f
        private const val HALF = 1.5707964f
    }

    private val cal: Calendar = Calendar.getInstance()
    private var nameUntil = 0L

    private fun mix(a: Int, b: Int, m: Float): Int {
        fun ch(sh: Int) = (((a shr sh and 255) * (1 - m) + (b shr sh and 255) * m).toInt() and 255) shl sh
        return ch(24) or ch(16) or ch(8) or ch(0)
    }

    private fun colors(env: Env): IntArray {
        val th = pick(env, "lux.renk", COLORS.size)
        if (th != 9) return P[th]
        val h = (env.uptime() / 16000f) % 1f
        val a = hsv(h); val b = hsv(h + 0.12f)
        return intArrayOf(mix(a, Col.WHITE, 0.25f), b, mix(Col.BG, a, 0.09f), mix(Col.WHITE, hsv(h + 0.5f), 0.18f))
    }

    override fun tap(x: Float, y: Float, env: Env) {
        choose(env, "lux.renk", (pick(env, "lux.renk", COLORS.size) + 1) % COLORS.size); nameUntil = env.uptime() + 1500
    }
    override fun swipe(dir: Dir, env: Env) {
        val d = if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1
        choose(env, "lux.stil", (pick(env, "lux.stil", STYLES.size) + d).mod(STYLES.size)); nameUntil = env.uptime() + 1500
    }

    // ---- ışıltı çizim araçları ----

    private fun bgGlow(p: Painter, x: Float, y: Float, r: Float, c: Int, k: Float) {
        for (i in 0 until 16) p.circle(x, y, r * (1 - i / 16f), Col.alpha(c, k * 0.07f))
    }

    private fun gLine(p: Painter, x1: Float, y1: Float, x2: Float, y2: Float, c: Int, w: Float) {
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.07f), w * 3.4f)
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.14f), w * 2.3f)
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.30f), w * 1.5f)
        p.line(x1, y1, x2, y2, c, w)
        p.circle(x1, y1, w / 2, c); p.circle(x2, y2, w / 2, c)
        p.line(x1, y1, x2, y2, mix(c, Col.WHITE, 0.7f), w * 0.3f)
    }

    private fun gArc(p: Painter, cx: Float, cy: Float, r: Float, start: Float, sweep: Float, c: Int, w: Float) {
        if (sweep <= 0f) return
        p.arc(cx, cy, r, start, sweep, Col.alpha(c, 0.07f), w * 2.8f)
        p.arc(cx, cy, r, start, sweep, Col.alpha(c, 0.16f), w * 1.9f)
        p.arc(cx, cy, r, start, sweep, Col.alpha(c, 0.32f), w * 1.35f)
        p.arc(cx, cy, r, start, sweep, c, w)
    }

    private fun gText(p: Painter, s: String, x: Float, y: Float, size: Float, c: Int, align: Align = Align.CENTER) {
        for (i in 3 downTo 1) p.text(s, x, y, size + i * 8f, Col.alpha(c, 0.09f), align, bold = true)
        p.text(s, x, y, size, c, align, bold = true)
    }

    private fun gDot(p: Painter, x: Float, y: Float, r: Float, c: Int) {
        p.circle(x, y, r * 3.2f, Col.alpha(c, 0.10f)); p.circle(x, y, r * 2.2f, Col.alpha(c, 0.22f))
        p.circle(x, y, r * 1.4f, Col.alpha(c, 0.5f)); p.circle(x, y, r, c); p.circle(x, y, r * 0.45f, Col.WHITE)
    }

    private fun hand(p: Painter, ang: Float, len: Float, w: Float, c: Int, tail: Float = 0f) {
        val sx = sin(ang); val sy = -cos(ang)
        gLine(p, -sx * tail, -sy * tail, sx * len, sy * len, c, w)
    }

    private fun dateText(c: Calendar) = "${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]} ${DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]}"

    /** Cam kadran: kenarlarda parlayan, alt sağda daha aydınlık; ince dakika ve kalın saat ibresi. */
    private fun glassDial(p: Painter, r: Float, th: IntArray, ticks: Int, hrA: Float, miA: Float, seA: Float?, secDot: Boolean) {
        bgGlow(p, 0f, 0f, r * 1.22f, th[1], 0.55f)
        p.circle(0f, 0f, r, th[2])
        for (i in 0 until 20) {
            val f = i / 20f
            p.circle(0f, 0f, r - i * r * 0.026f, Col.alpha(th[1], 0.55f * (1 - f) * (1 - f)), r * 0.04f)
        }
        for (i in 0 until 12) p.arc(0f, 0f, r - r * 0.03f - i * r * 0.035f, -15f, 160f, Col.alpha(th[0], 0.30f * (1 - i / 12f)), r * 0.05f)
        p.circle(-r * 0.22f, -r * 0.28f, r * 0.58f, Col.alpha(th[2], 0.30f))
        p.circle(0f, 0f, r, Col.alpha(th[0], 0.95f), r * 0.02f)
        p.circle(0f, 0f, r + r * 0.025f, Col.alpha(th[1], 0.28f), r * 0.06f)
        p.arc(0f, 0f, r * 0.94f, 195f, 65f, Col.alpha(Col.WHITE, 0.22f), r * 0.025f)
        if (ticks == 1) for (i in 0 until 60) {
            val a = i * TAU / 60; val big = i % 5 == 0
            val r1 = r * (if (big) 0.80f else 0.86f); val r2 = r * 0.92f
            p.line(sin(a) * r1, -cos(a) * r1, sin(a) * r2, -cos(a) * r2, Col.alpha(th[3], if (big) 0.85f else 0.35f), r * (if (big) 0.022f else 0.01f))
        }
        if (ticks == 2) for (i in 1..12) {
            val a = i * TAU / 12
            p.text(i.toString(), sin(a) * r * 0.80f, -cos(a) * r * 0.80f, r * 0.17f, Col.alpha(th[3], 0.92f), Align.CENTER, bold = true)
        }
        // saat ibresi: kalın kapsül (merkezden biraz uzakta başlar), dakika: ince uzun çizgi
        val hx = sin(hrA); val hy = -cos(hrA)
        val mx = sin(miA); val my = -cos(miA)
        capsule(p, hx * r * 0.11f, hy * r * 0.11f, hx * r * 0.62f, hy * r * 0.62f, th[3], r * 0.105f)
        p.line(-mx * r * 0.08f, -my * r * 0.08f, mx * r * 0.9f, my * r * 0.9f, Col.alpha(th[3], 0.18f), r * 0.07f)
        p.line(-mx * r * 0.08f, -my * r * 0.08f, mx * r * 0.9f, my * r * 0.9f, th[3], r * 0.026f)
        if (seA != null) {
            val sx = sin(seA); val sy = -cos(seA)
            gLine(p, -sx * r * 0.14f, -sy * r * 0.14f, sx * r * 0.86f, sy * r * 0.86f, th[0], r * 0.016f)
        }
        p.circle(0f, 0f, r * 0.085f, Col.alpha(th[0], 0.35f))
        p.circle(0f, 0f, r * 0.05f, Col.WHITE)
        if (secDot) p.circle(0f, 0f, r * 0.02f, th[1])
    }

    private fun capsule(p: Painter, x1: Float, y1: Float, x2: Float, y2: Float, c: Int, w: Float) {
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.10f), w * 2.4f)
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.22f), w * 1.5f)
        p.line(x1, y1, x2, y2, c, w)
        p.circle(x1, y1, w / 2, c); p.circle(x2, y2, w / 2, c)
    }

    private fun neonRect(p: Painter, x: Float, y: Float, w: Float, h: Float, rad: Float, c: Int, wid: Float, fill: Float) {
        if (fill > 0f) p.rect(x, y, w, h, Col.alpha(c, fill), rad)
        p.rect(x, y, w, h, Col.alpha(c, 0.07f), rad, wid * 3.6f)
        p.rect(x, y, w, h, Col.alpha(c, 0.16f), rad, wid * 2.3f)
        p.rect(x, y, w, h, Col.alpha(c, 0.35f), rad, wid * 1.5f)
        p.rect(x, y, w, h, c, rad, wid)
        p.rect(x, y, w, h, Col.alpha(Col.WHITE, 0.55f), rad, wid * 0.3f)
    }

    /** Bordo kapsül sanatı: dikey kapsül, üst üste iki yuvarlak şekil ve ince + kapsül ibre. */
    private fun capsuleArt(p: Painter, th: IntArray, hrA: Float, miA: Float, t: Float, digital: String?, date: String) {
        val k = 0.5f + 0.5f * sin(t * 1.2f)
        p.rect(-330f, -230f, 660f, 460f, mix(th[2], Col.BG, 0.35f), 96f)
        neonRect(p, -318f, -218f, 636f, 436f, 90f, Col.alpha(th[1], 0.55f), 4f, 0f)
        neonRect(p, -290f, -190f, 130f, 380f, 65f, th[0], 5f, 0.10f + 0.05f * k)
        neonRect(p, -120f, -195f, 330f, 190f, 95f, mix(th[0], th[1], 0.4f), 5f, 0.10f)
        neonRect(p, -120f, 5f, 330f, 190f, 95f, mix(th[0], th[1], 0.4f), 5f, 0.10f)
        p.circle(45f, 0f, 112f, Col.alpha(th[0], 0.5f), 4f)
        p.circle(45f, 0f, 112f, Col.alpha(th[1], 0.12f), 14f)
        if (digital != null) {
            val parts = digital.split(':')
            gText(p, parts[0], -225f, -70f, 70f, th[3]); gText(p, parts[1], -225f, 20f, 70f, th[0])
        }
        p.save(); p.translate(45f, 0f)
        val hx = sin(hrA); val hy = -cos(hrA); val mx = sin(miA); val my = -cos(miA)
        capsule(p, hx * 16f, hy * 16f, hx * 95f, hy * 95f, th[3], 24f)
        p.line(0f, 0f, mx * 175f, my * 175f, Col.alpha(th[3], 0.25f), 9f)
        p.line(0f, 0f, mx * 175f, my * 175f, th[3], 3.5f)
        p.circle(0f, 0f, 16f, Col.alpha(th[0], 0.4f)); p.circle(0f, 0f, 10f, th[3])
        p.restore()
    }

    /** Dolaşan renk geçişli yuvarlatılmış çerçeve. */
    private fun rrPoint(d: Float, w: Float, h: Float, r: Float): FloatArray {
        val sx = w - 2 * r; val sy = h - 2 * r; val arc = PI.toFloat() * r / 2
        val total = 2 * sx + 2 * sy + 4 * arc
        var s = ((d % total) + total) % total
        val hw = w / 2; val hh = h / 2
        if (s < sx) return floatArrayOf(-hw + r + s, -hh)
        s -= sx
        if (s < arc) { val a = -HALF + s / r; return floatArrayOf(hw - r + cos(a) * r, -hh + r + sin(a) * r) }
        s -= arc
        if (s < sy) return floatArrayOf(hw, -hh + r + s)
        s -= sy
        if (s < arc) { val a = s / r; return floatArrayOf(hw - r + cos(a) * r, hh - r + sin(a) * r) }
        s -= arc
        if (s < sx) return floatArrayOf(hw - r - s, hh)
        s -= sx
        if (s < arc) { val a = HALF + s / r; return floatArrayOf(-hw + r + cos(a) * r, hh - r + sin(a) * r) }
        s -= arc
        if (s < sy) return floatArrayOf(-hw, hh - r - s)
        s -= sy
        val a = PI.toFloat() + s / r
        return floatArrayOf(-hw + r + cos(a) * r, -hh + r + sin(a) * r)
    }

    private fun neonFrame(p: Painter, th: IntArray, t: Float, w: Float, h: Float, r: Float) {
        val total = 2 * (w - 2 * r) + 2 * (h - 2 * r) + 2 * PI.toFloat() * r
        val stops = intArrayOf(th[1], th[0], mix(th[0], th[3], 0.7f), th[0], th[1])
        val n = 140
        for (layer in 0..3) {
            val wd = floatArrayOf(34f, 22f, 13f, 6f)[layer]
            val al = floatArrayOf(0.07f, 0.14f, 0.35f, 1f)[layer]
            for (i in 0 until n) {
                val f = ((i / n.toFloat() + t * 0.04f) % 1f)
                val pos = f * (stops.size - 1); val idx = pos.toInt().coerceAtMost(stops.size - 2)
                val c = Col.alpha(mix(stops[idx], stops[idx + 1], pos - idx), al)
                val a = rrPoint(i * total / n, w, h, r); val b = rrPoint((i + 1.4f) * total / n, w, h, r)
                p.line(a[0], a[1], b[0], b[1], c, wd)
            }
        }
    }

    override fun draw(p: Painter, env: Env) {
        val th = colors(env)
        val st = pick(env, "lux.stil", STYLES.size)
        cal.timeInMillis = env.now()
        val h24 = cal.get(Calendar.HOUR_OF_DAY); val mi = cal.get(Calendar.MINUTE)
        val se = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val t = env.uptime() / 1000f
        var hh = h24
        if (env.getInt("lux.24", 1) == 0) { hh %= 12; if (hh == 0) hh = 12 }
        val hs = "%02d".format(hh); val ms = "%02d".format(mi); val ss = "%02d".format(se.toInt())
        val hrA = ((h24 % 12) + mi / 60f + se / 3600f) / 12f * TAU
        val miA = (mi + se / 60f) / 60f * TAU
        val seA = se / 60f * TAU
        val w = vw - inset
        val s = min(w / 680f, vh / 596f)
        val cx = inset + w / 2; val cy = vh / 2
        p.rect(0f, 0f, vw, vh, Col.BG)
        bgGlow(p, cx, cy, 400f * s, th[1], 0.30f)
        p.save(); p.translate(cx, cy); p.scale(s, s, 0f, 0f)
        when (st) {
            0 -> glassDial(p, 262f, th, 0, hrA, miA, null, false)
            1 -> glassDial(p, 262f, th, 1, hrA, miA, seA, true)
            2 -> glassDial(p, 262f, th, 2, hrA, miA, null, false)
            3 -> capsuleArt(p, th, hrA, miA, t, null, "")
            4 -> capsuleArt(p, th, hrA, miA, t, "$hs:$ms", dateText(cal))
            5 -> {
                neonFrame(p, th, t, 610f, 430f, 96f)
                p.rect(-290f, -200f, 580f, 400f, Col.alpha(th[2], 0.85f), 80f)
                for (i in 0 until 10) p.rect(-290f + i * 4f, -200f + i * 4f, 580f - i * 8f, 400f - i * 8f, Col.alpha(th[1], 0.035f), 80f - i * 4f)
                gText(p, "$hs:$ms", 0f, -35f, 170f, th[3])
                p.text(dateText(cal), 0f, 85f, 34f, Col.alpha(th[3], 0.9f), Align.CENTER, bold = true)
                p.rect(-200f, 130f, 400f, 10f, Col.alpha(th[0], 0.2f), 5f)
                val fw = 400f * se / 60f
                if (fw > 2f) { p.rect(-200f, 130f, fw, 10f, th[0], 5f); gDot(p, -200f + fw, 135f, 7f, th[0]) }
            }
            else -> {
                neonFrame(p, th, t, 610f, 430f, 96f)
                p.rect(-290f, -200f, 580f, 400f, Col.alpha(th[2], 0.85f), 80f)
                p.save(); p.translate(-100f, 0f); p.scale(0.62f, 0.62f, 0f, 0f)
                glassDial(p, 250f, th, 0, hrA, miA, null, false)
                p.restore()
                gText(p, hs, 165f, -75f, 120f, th[3]); gText(p, ms, 165f, 50f, 120f, th[0])
                p.text(dateText(cal).substringBeforeLast(' '), 165f, 130f, 26f, Col.alpha(th[3], 0.85f), Align.CENTER, bold = true)
            }
        }
        p.restore()
        if (env.uptime() < nameUntil) {
            p.rect(vw / 2 - 250f, vh - 66f, 500f, 48f, 0xCC000000.toInt(), 24f)
            p.text("${STYLES[st]} · ${COLORS[pick(env, "lux.renk", COLORS.size)]}", vw / 2, vh - 42f, 26f, Col.WHITE, Align.CENTER, bold = true)
        }
    }
}
