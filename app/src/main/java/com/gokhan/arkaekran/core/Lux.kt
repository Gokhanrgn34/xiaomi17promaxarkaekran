package com.gokhan.arkaekran.core

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Premium saatler: 12 tasarım (analog ve dijital) × 12 canlı renk. Çizim 680×596'lık bir alanda,
 * merkez (0,0) olacak şekilde yapılır ve panele sığacak biçimde ölçeklenir.
 */
class LuxClock : Page("luxsaat", "Premium Saat", "Saat") {
    override val alwaysFull get() = true
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true

    companion object {
        val STYLES = listOf(
            "Cam kadran", "Kapsül analog", "Aktivite halkaları", "Işın kadran", "Aurora analog", "Dev parlak rakam",
            "Kapsül dijital", "Halka dijital", "7 segment LED", "Gradyan rakam", "Çift saat", "24 saat halkası",
        )
        val COLORS = listOf("Zümrüt", "Ateş", "Mor galaksi", "Okyanus", "Altın", "Gün batımı", "Buz", "Neon pembe", "Lav", "Limon", "Gökkuşağı", "Gümüş")
        // ana, ikinci, koyu fon, açık vurgu
        private val P = arrayOf(
            intArrayOf(0xFF2BFFB0.toInt(), 0xFF00C46E.toInt(), 0xFF021A12.toInt(), 0xFFC4FFEA.toInt()),
            intArrayOf(0xFFFF6A3D.toInt(), 0xFFFF2D55.toInt(), 0xFF1F0508.toInt(), 0xFFFFD6BD.toInt()),
            intArrayOf(0xFFC05CFF.toInt(), 0xFF5B3BFF.toInt(), 0xFF0E0524.toInt(), 0xFFF2D6FF.toInt()),
            intArrayOf(0xFF2FB6FF.toInt(), 0xFF0A5CFF.toInt(), 0xFF020C22.toInt(), 0xFFD4F3FF.toInt()),
            intArrayOf(0xFFFFD23F.toInt(), 0xFFFF9500.toInt(), 0xFF1A1000.toInt(), 0xFFFFF4C2.toInt()),
            intArrayOf(0xFFFF8A3D.toInt(), 0xFFFF3D9A.toInt(), 0xFF1A0612.toInt(), 0xFFFFE3AE.toInt()),
            intArrayOf(0xFF9FF0FF.toInt(), 0xFF4DB8FF.toInt(), 0xFF031420.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0xFFFF3DDC.toInt(), 0xFF00E5FF.toInt(), 0xFF14041A.toInt(), 0xFFFFD6F7.toInt()),
            intArrayOf(0xFFFF4A1C.toInt(), 0xFFFFC21C.toInt(), 0xFF1C0600.toInt(), 0xFFFFE8B8.toInt()),
            intArrayOf(0xFFC6FF1A.toInt(), 0xFF1AFF6B.toInt(), 0xFF0A1500.toInt(), 0xFFF3FFBD.toInt()),
            intArrayOf(0, 0, 0, 0),
            intArrayOf(0xFFE8EEF7.toInt(), 0xFF8FA3BF.toInt(), 0xFF0A0E14.toInt(), 0xFFFFFFFF.toInt()),
        )
        private val SEG = arrayOf(
            booleanArrayOf(true, true, true, true, true, true, false), booleanArrayOf(false, true, true, false, false, false, false),
            booleanArrayOf(true, true, false, true, true, false, true), booleanArrayOf(true, true, true, true, false, false, true),
            booleanArrayOf(false, true, true, false, false, true, true), booleanArrayOf(true, false, true, true, false, true, true),
            booleanArrayOf(true, false, true, true, true, true, true), booleanArrayOf(true, true, true, false, false, false, false),
            booleanArrayOf(true, true, true, true, true, true, true), booleanArrayOf(true, true, true, true, false, true, true),
        )
        private val DAYS = listOf("Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi")
        private val MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
        private const val TAU = 6.2831855f
    }

    private val cal: Calendar = Calendar.getInstance()
    private var nameUntil = 0L

    private fun mix(a: Int, b: Int, m: Float): Int {
        fun ch(sh: Int) = (((a shr sh and 255) * (1 - m) + (b shr sh and 255) * m).toInt() and 255) shl sh
        return ch(24) or ch(16) or ch(8) or ch(0)
    }

    private fun colors(env: Env): IntArray {
        val th = pick(env, "lux.renk", COLORS.size)
        if (th != 10) return P[th]
        val h = (env.uptime() / 16000f) % 1f
        val a = hsv(h); val b = hsv(h + 0.17f)
        return intArrayOf(a, b, mix(Col.BG, a, 0.10f), mix(Col.WHITE, hsv(h + 0.5f), 0.22f))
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

    private fun seg7(p: Painter, cx: Float, cy: Float, w: Float, h: Float, digit: Int, lit: Int, th: Float) {
        val w2 = w / 2; val h2 = h / 2; val t = th
        val s = SEG[digit]
        val xs = floatArrayOf(-w2 + t, w2 - t)
        val lines = arrayOf(
            floatArrayOf(-w2 + t, -h2, w2 - t, -h2), floatArrayOf(w2, -h2 + t, w2, -6f), floatArrayOf(w2, 6f, w2, h2 - t),
            floatArrayOf(-w2 + t, h2, w2 - t, h2), floatArrayOf(-w2, 6f, -w2, h2 - t), floatArrayOf(-w2, -h2 + t, -w2, -6f),
            floatArrayOf(xs[0], 0f, xs[1], 0f),
        )
        for (i in 0 until 7) {
            val l = lines[i]
            if (s[i]) gLine(p, cx + l[0], cy + l[1], cx + l[2], cy + l[3], lit, th * 0.82f)
            else p.line(cx + l[0], cy + l[1], cx + l[2], cy + l[3], Col.alpha(lit, 0.08f), th * 0.82f)
        }
    }

    private fun glassDial(p: Painter, cx: Float, cy: Float, r: Float, th: IntArray, ticks: Boolean) {
        bgGlow(p, cx, cy, r * 1.3f, th[0], 0.7f)
        p.circle(cx, cy, r, mix(th[2], th[0], 0.20f))
        for (i in 0 until 10) p.circle(cx - r * 0.25f, cy - r * 0.3f, r * 0.8f * (1 - i / 10f), Col.alpha(th[1], 0.05f))
        gArc(p, cx, cy, r, 0f, 360f, th[0], r * 0.03f)
        p.circle(cx, cy, r * 0.9f, Col.alpha(th[3], 0.22f), 2f)
        p.arc(cx, cy, r * 0.95f, 200f, 80f, Col.alpha(Col.WHITE, 0.45f), r * 0.03f)
        if (ticks) for (i in 0 until 12) {
            val a = i * TAU / 12
            val big = i % 3 == 0
            val r1 = r * (if (big) 0.70f else 0.76f); val r2 = r * 0.84f
            gLine(p, cx + sin(a) * r1, cy - cos(a) * r1, cx + sin(a) * r2, cy - cos(a) * r2, th[3], r * (if (big) 0.045f else 0.026f))
        }
    }

    private fun dateText(c: Calendar) = "${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]} ${DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]}"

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
        val colon = (se % 1f) < 0.6f

        val w = vw - inset
        val s = min(w / 680f, vh / 596f)
        val cx = inset + w / 2; val cy = vh / 2
        p.rect(0f, 0f, vw, vh, th[2])
        bgGlow(p, cx, cy, 420f * s, th[0], 0.55f)
        bgGlow(p, cx + 120f * s, cy - 80f * s, 260f * s, th[1], 0.35f)
        p.save(); p.translate(cx, cy); p.scale(s, s, 0f, 0f)
        when (st) {
            0 -> {
                val r = 250f
                glassDial(p, 0f, 0f, r, th, true)
                hand(p, hrA, r * 0.50f, 30f, th[3], 8f)
                hand(p, miA, r * 0.80f, 18f, th[3], 8f)
                hand(p, seA, r * 0.88f, 5f, th[0], 40f)
                gDot(p, 0f, 0f, 13f, th[0])
            }
            1 -> {
                fun frame(x: Float, y: Float, wd: Float, ht: Float, rad: Float, c: Int, wid: Float) {
                    p.rect(x, y, wd, ht, Col.alpha(c, 0.07f), rad, wid * 3.4f)
                    p.rect(x, y, wd, ht, Col.alpha(c, 0.16f), rad, wid * 2.2f)
                    p.rect(x, y, wd, ht, Col.alpha(c, 0.35f), rad, wid * 1.5f)
                    p.rect(x, y, wd, ht, c, rad, wid)
                }
                p.rect(-315f, -225f, 630f, 450f, mix(th[2], Col.BG, 0.4f), 100f)
                frame(-315f, -225f, 630f, 450f, 100f, th[1], 7f)
                p.rect(-270f, -175f, 120f, 350f, Col.alpha(th[0], 0.16f), 60f)
                frame(-270f, -175f, 120f, 350f, 60f, th[0], 5f)
                p.rect(-110f, -180f, 340f, 170f, Col.alpha(th[1], 0.12f), 85f)
                frame(-110f, -180f, 340f, 170f, 85f, th[1], 5f)
                p.rect(-110f, 10f, 340f, 170f, Col.alpha(th[0], 0.12f), 85f)
                frame(-110f, 10f, 340f, 170f, 85f, th[0], 5f)
                gText(p, hs, -210f, -75f, 70f, th[3]); gText(p, ms, -210f, 15f, 70f, th[0])
                p.save(); p.translate(60f, 0f)
                hand(p, hrA, 80f, 24f, th[3], 0f)
                hand(p, miA, 150f, 9f, Col.WHITE, 20f)
                gDot(p, 0f, 0f, 11f, th[0])
                p.restore()
            }
            2 -> {
                val rs = floatArrayOf(250f, 206f, 162f)
                val fr = floatArrayOf(se / 60f, (mi + se / 60f) / 60f, ((h24 % 12) + mi / 60f) / 12f)
                val cs = intArrayOf(th[0], th[1], th[3])
                for (i in 0..2) {
                    p.circle(0f, 0f, rs[i], Col.alpha(cs[i], 0.16f), 26f)
                    gArc(p, 0f, 0f, rs[i], -90f, fr[i] * 360f, cs[i], 26f)
                    val a = fr[i] * TAU
                    if (fr[i] > 0.01f) gDot(p, sin(a) * rs[i], -cos(a) * rs[i], 17f, cs[i])
                }
                gText(p, "$hs:$ms", 0f, -22f, 110f, th[3])
                p.text(dateText(cal), 0f, 62f, 30f, Col.alpha(th[3], 0.9f), Align.CENTER)
                p.text(ss, 0f, 110f, 40f, th[0], Align.CENTER, bold = true)
            }
            3 -> {
                val r = 265f
                val sec = se.toInt()
                for (i in 0 until 60) {
                    val a = i * TAU / 60
                    val big = i % 5 == 0
                    val len = if (big) 52f else 30f
                    val c = mix(th[0], th[1], i / 60f)
                    val x1 = sin(a) * (r - len); val y1 = -cos(a) * (r - len)
                    val x2 = sin(a) * r; val y2 = -cos(a) * r
                    if (i <= sec) gLine(p, x1, y1, x2, y2, c, if (big) 9f else 5f)
                    else p.line(x1, y1, x2, y2, Col.alpha(c, 0.2f), if (big) 9f else 5f)
                }
                for (i in 1..12) {
                    val a = i * TAU / 12
                    p.text(i.toString(), sin(a) * (r - 92f), -cos(a) * (r - 92f), 38f, th[3], Align.CENTER, bold = true)
                }
                hand(p, hrA, 125f, 18f, th[3], 14f)
                hand(p, miA, 190f, 10f, th[0], 14f)
                hand(p, seA, 205f, 4f, th[1], 30f)
                gDot(p, 0f, 0f, 12f, th[0])
            }
            4 -> {
                val r = 250f
                val bl = intArrayOf(th[0], th[1], th[3], th[0], th[1])
                for (k in 0..4) {
                    val a = t * (0.25f + k * 0.11f) + k * 1.3f
                    bgGlow(p, cos(a) * 110f, sin(a * 1.2f) * 100f, 190f, bl[k], 0.5f)
                }
                gArc(p, 0f, 0f, r, 0f, 360f, th[0], 7f)
                p.circle(0f, 0f, r - 24f, Col.alpha(th[3], 0.3f), 2f)
                for (i in 0 until 4) {
                    val a = i * TAU / 4
                    val txt = if (i == 0) "12" else (i * 3).toString()
                    gText(p, txt, sin(a) * (r - 62f), -cos(a) * (r - 62f), 62f, th[3])
                }
                for (i in 0 until 12) if (i % 3 != 0) { val a = i * TAU / 12; gDot(p, sin(a) * (r - 40f), -cos(a) * (r - 40f), 4f, th[3]) }
                hand(p, hrA, r * 0.5f, 30f, mix(th[3], th[0], 0.2f), 0f)
                hand(p, miA, r * 0.8f, 17f, th[3], 0f)
                gDot(p, sin(seA) * (r - 10f), -cos(seA) * (r - 10f), 9f, th[1])
                gDot(p, 0f, 0f, 14f, th[0])
            }
            5 -> {
                gText(p, hs, -168f, -30f, 235f, th[3]); gText(p, ms, 168f, -30f, 235f, th[0])
                if (colon) { gDot(p, 0f, -75f, 13f, th[1]); gDot(p, 0f, 15f, 13f, th[1]) }
                p.rect(-270f, 128f, 540f, 14f, Col.alpha(th[0], 0.16f), 7f)
                val fw = 540f * se / 60f
                if (fw > 2f) { p.rect(-270f, 128f, fw, 14f, th[0], 7f); gDot(p, -270f + fw, 135f, 9f, th[1]) }
                p.text(dateText(cal), 0f, 205f, 44f, th[3], Align.CENTER, bold = true)
            }
            6 -> {
                p.rect(-310f, -175f, 285f, 350f, mix(th[2], th[0], 0.16f), 95f)
                p.rect(25f, -175f, 285f, 350f, mix(th[2], th[1], 0.16f), 95f)
                p.rect(-310f, -175f, 285f, 350f, Col.alpha(th[0], 0.2f), 95f, 22f)
                p.rect(25f, -175f, 285f, 350f, Col.alpha(th[1], 0.2f), 95f, 22f)
                p.rect(-310f, -175f, 285f, 350f, th[0], 95f, 6f)
                p.rect(25f, -175f, 285f, 350f, th[1], 95f, 6f)
                gText(p, hs, -167f, -4f, 235f, th[3]); gText(p, ms, 167f, -4f, 235f, th[3])
                if (colon) { gDot(p, 0f, -50f, 11f, th[0]); gDot(p, 0f, 50f, 11f, th[1]) }
                p.rect(-170f, 205f, 340f, 58f, Col.alpha(th[0], 0.15f), 29f)
                p.rect(-170f, 205f, 340f, 58f, th[0], 29f, 3f)
                p.text(dateText(cal), 0f, 234f, 28f, th[3], Align.CENTER, bold = true)
            }
            7 -> {
                val r = 255f
                p.circle(0f, 0f, r, Col.alpha(th[0], 0.14f), 20f)
                gArc(p, 0f, 0f, r, -90f, se / 60f * 360f, th[0], 20f)
                gDot(p, sin(seA) * r, -cos(seA) * r, 15f, th[1])
                p.circle(0f, 0f, r - 40f, Col.alpha(th[3], 0.25f), 3f)
                gText(p, "$hs:$ms", 0f, -35f, 160f, th[3])
                gText(p, ss, 0f, 78f, 66f, th[0])
                p.text(dateText(cal), 0f, 145f, 34f, Col.alpha(th[3], 0.9f), Align.CENTER, bold = true)
            }
            8 -> {
                val dg = intArrayOf(hh / 10, hh % 10, mi / 10, mi % 10)
                val xs = floatArrayOf(-255f, -125f, 125f, 255f)
                for (i in 0..3) seg7(p, xs[i], -30f, 112f, 210f, dg[i], mix(th[0], th[1], (xs[i] + 310f) / 620f), 19f)
                if (colon) { gDot(p, 0f, -75f, 11f, th[1]); gDot(p, 0f, 15f, 11f, th[1]) }
                val sec = se.toInt()
                for (i in 0 until 60) {
                    val x = -295f + i * 10f
                    if (i <= sec) gDot(p, x, 130f, 3.2f, mix(th[0], th[1], i / 60f)) else p.circle(x, 130f, 3.2f, Col.alpha(th[0], 0.16f))
                }
                p.text(dateText(cal), 0f, 205f, 42f, th[3], Align.CENTER, bold = true)
            }
            9 -> {
                for (k in 0 until 10) {
                    val c = mix(th[3], mix(th[0], th[1], 0.6f), k / 9f)
                    p.save(); p.clip(-340f, -175f + k * 28f, 680f, 28.5f)
                    p.text(hs, -168f, -30f, 235f, c, Align.CENTER, bold = true)
                    p.text(ms, 168f, -30f, 235f, c, Align.CENTER, bold = true)
                    p.restore()
                }
                if (colon) { gDot(p, 0f, -75f, 12f, th[0]); gDot(p, 0f, 15f, 12f, th[1]) }
                gLine(p, -300f, -185f, 300f, -185f, th[0], 5f)
                gLine(p, -300f, 125f, 300f, 125f, th[1], 5f)
                p.text(dateText(cal), 0f, 188f, 44f, th[3], Align.CENTER, bold = true)
                p.text(":$ss", 290f, 188f, 40f, th[0], Align.RIGHT, bold = true)
            }
            10 -> {
                val r = 168f
                glassDial(p, -175f, -20f, r, th, true)
                p.save(); p.translate(-175f, -20f)
                hand(p, hrA, r * 0.5f, 20f, th[3], 6f); hand(p, miA, r * 0.8f, 12f, th[3], 6f); hand(p, seA, r * 0.88f, 4f, th[0], 24f)
                gDot(p, 0f, 0f, 9f, th[0])
                p.restore()
                for (k in 0 until 10) {
                    val c = mix(th[3], th[0], k / 9f)
                    p.save(); p.clip(60f, -190f + k * 38f, 300f, 38.5f)
                    p.text(hs, 205f, -85f, 195f, c, Align.CENTER, bold = true)
                    p.text(ms, 205f, 95f, 195f, mix(c, th[1], 0.4f), Align.CENTER, bold = true)
                    p.restore()
                }
                gLine(p, 25f, -190f, 25f, 190f, th[1], 4f)
                p.text(dateText(cal), 0f, 255f, 36f, th[3], Align.CENTER, bold = true)
            }
            else -> {
                val r = 245f
                for (i in 0 until 96) {
                    val f = i / 96f
                    val v = max(0f, sin((f - 0.25f) * TAU))
                    val c = mix(mix(th[2], th[1], 0.5f), th[0], v)
                    p.arc(0f, 0f, r, i * 3.75f - 90f, 4.1f, c, 42f)
                }
                val a = ((h24 + mi / 60f) / 24f) * TAU
                gDot(p, sin(a) * r, -cos(a) * r, 20f, th[3])
                for (i in 0 until 4) {
                    val aa = i * TAU / 4
                    p.text((i * 6).toString().padStart(2, '0'), sin(aa) * (r - 50f), -cos(aa) * (r - 50f), 28f, Col.alpha(th[3], 0.85f), Align.CENTER, bold = true)
                }
                gText(p, "$hs:$ms", 0f, -20f, 118f, th[3])
                gText(p, ss, 0f, 70f, 52f, th[0])
                p.text(dateText(cal), 0f, 125f, 28f, Col.alpha(th[3], 0.9f), Align.CENTER, bold = true)
            }
        }
        p.restore()
        if (env.uptime() < nameUntil) {
            p.rect(vw / 2 - 250f, vh - 66f, 500f, 48f, 0xCC000000.toInt(), 24f)
            p.text("${STYLES[st]} · ${COLORS[pick(env, "lux.renk", COLORS.size)]}", vw / 2, vh - 42f, 26f, Col.WHITE, Align.CENTER, bold = true)
        }
    }
}
