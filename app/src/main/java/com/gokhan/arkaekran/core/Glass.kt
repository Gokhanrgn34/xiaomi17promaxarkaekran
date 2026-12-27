package com.gokhan.arkaekran.core

import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Cam kadran (köşeden parlayan yuvarlak kadran) ve kapsül sanat (iki yuvarlak şekil + dikey kapsül) saatleri.
 * Her biri analog ve dijital, 10 renkte. Çizim görsellerdeki oranlara göre tasarım alanında yapılıp panele ölçeklenir.
 */
class GlassClock : Page("xsaat", "Cam ve Kapsül Saat", "Saat") {
    override val alwaysFull get() = true
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true

    companion object {
        val STYLES = listOf("Kapsül sanat · analog", "Kapsül sanat · dijital", "Cam kadran · analog", "Cam kadran · dijital")
        val COLORS = listOf("Bordo", "Okyanus mavisi", "Zümrüt", "Mor", "Turuncu", "Pembe", "Altın", "Gümüş", "Buz mavisi", "Gökkuşağı")
        // kenar/ışık, ana parlama, koyu fon, ibre
        private val P = arrayOf(
            intArrayOf(0xFFFFA07A.toInt(), 0xFFFF5230.toInt(), 0xFF260A0C.toInt(), 0xFFFFDCCF.toInt()),
            intArrayOf(0xFFBFD8FF.toInt(), 0xFF3D6BFF.toInt(), 0xFF040C26.toInt(), 0xFFCFE0FF.toInt()),
            intArrayOf(0xFF9CFFD6.toInt(), 0xFF00C98A.toInt(), 0xFF021412.toInt(), 0xFFE2FFF3.toInt()),
            intArrayOf(0xFFD2B0FF.toInt(), 0xFF7A3DFF.toInt(), 0xFF0A0420.toInt(), 0xFFF1E6FF.toInt()),
            intArrayOf(0xFFFFCB80.toInt(), 0xFFFF8A00.toInt(), 0xFF220C00.toInt(), 0xFFFFEBD0.toInt()),
            intArrayOf(0xFFFFB0DC.toInt(), 0xFFFF3D9E.toInt(), 0xFF240416.toInt(), 0xFFFFE3F1.toInt()),
            intArrayOf(0xFFFFE680.toInt(), 0xFFFFB000.toInt(), 0xFF1E1400.toInt(), 0xFFFFF5CC.toInt()),
            intArrayOf(0xFFFFFFFF.toInt(), 0xFF8FA6C6.toInt(), 0xFF0B1018.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0xFFB5F6FF.toInt(), 0xFF2EC8E8.toInt(), 0xFF021822.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0, 0, 0, 0),
        )
        private const val TAU = 6.2831855f
    }

    private val cal: Calendar = Calendar.getInstance()
    private var nameUntil = 0L

    private fun mix(a: Int, b: Int, m: Float): Int {
        fun ch(sh: Int) = (((a shr sh and 255) * (1 - m) + (b shr sh and 255) * m).toInt() and 255) shl sh
        return ch(24) or ch(16) or ch(8) or ch(0)
    }

    private fun colors(env: Env): IntArray {
        val th = pick(env, "xs.renk", COLORS.size)
        if (th != 9) return P[th]
        val h = (env.uptime() / 16000f) % 1f
        val a = hsv(h)
        return intArrayOf(mix(a, Col.WHITE, 0.45f), hsv(h + 0.08f), mix(Col.BG, a, 0.08f), mix(Col.WHITE, a, 0.15f))
    }

    override fun tap(x: Float, y: Float, env: Env) {
        choose(env, "xs.renk", (pick(env, "xs.renk", COLORS.size) + 1) % COLORS.size); nameUntil = env.uptime() + 1500
    }
    override fun swipe(dir: Dir, env: Env) {
        val d = if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1
        choose(env, "xs.stil", (pick(env, "xs.stil", STYLES.size) + d).mod(STYLES.size)); nameUntil = env.uptime() + 1500
    }

    private fun glow(p: Painter, x: Float, y: Float, r: Float, c: Int, k: Float) {
        for (i in 0 until 16) p.circle(x, y, r * (1 - i / 16f), Col.alpha(c, k * 0.07f))
    }

    private fun capsule(p: Painter, x1: Float, y1: Float, x2: Float, y2: Float, c: Int, w: Float) {
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.08f), w * 2.8f)
        p.line(x1, y1, x2, y2, Col.alpha(c, 0.18f), w * 1.7f)
        p.line(x1, y1, x2, y2, c, w)
        p.circle(x1, y1, w / 2, c); p.circle(x2, y2, w / 2, c)
    }

    private fun gText(p: Painter, s: String, x: Float, y: Float, size: Float, c: Int) {
        for (i in 3 downTo 1) p.text(s, x, y, size + i * 8f, Col.alpha(c, 0.08f), Align.CENTER, bold = true)
        p.text(s, x, y, size, c, Align.CENTER, bold = true)
    }

    /** Kenarlardan içe doğru sönen parlama. */
    private fun innerGlow(p: Painter, x: Float, y: Float, w: Float, h: Float, r: Float, c: Int, k: Float, layers: Int, step: Float) {
        for (i in 0 until layers) {
            val f = 1f - i / layers.toFloat()
            val inset = i * step
            val rr = (r - inset).coerceAtLeast(2f)
            p.rect(x + inset, y + inset, w - 2 * inset, h - 2 * inset, Col.alpha(c, k * f * f), rr, step * 2.2f)
        }
    }

    private fun glassShape(p: Painter, x: Float, y: Float, w: Float, h: Float, r: Float, th: IntArray) {
        p.rect(x, y, w, h, Col.alpha(th[0], 0.045f), r)
        innerGlow(p, x, y, w, h, r, th[1], 0.22f, 8, 2f)
        p.rect(x, y, w, h, Col.alpha(th[0], 0.5f), r, 2.2f)
    }

    private fun dateText(c: Calendar): String {
        val days = listOf("Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi")
        val months = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
        return "${c.get(Calendar.DAY_OF_MONTH)} ${months[c.get(Calendar.MONTH)]} ${days[c.get(Calendar.DAY_OF_WEEK) - 1]}"
    }

    /** Tasarım alanı 795×500. */
    private fun sanat(p: Painter, th: IntArray, t: Float, hrA: Float, miA: Float, se: Float, hs: String, ms: String) {
        // zemin
        val left = th[2]; val right = mix(th[2], th[1], 0.30f)
        for (i in 0 until 32) {
            val f = i / 31f
            p.rect(i * 795f / 32f, 0f, 795f / 32f + 1f, 500f, mix(left, right, f * f))
        }
        glow(p, 330f, 270f, 330f, th[1], 0.55f)
        glow(p, 560f, 250f, 300f, mix(th[1], th[0], 0.3f), 0.18f)
        val k = 0.92f + 0.08f * sin(t * 1.3f)
        // dikey kapsül
        for (i in 1..7) p.rect(265f - i * 3.5f, 80f - i * 3.5f, 130f + i * 7f, 375f + i * 7f, Col.alpha(th[1], 0.06f * (1 - i / 8f)), 65f + i * 3.5f, 5f)
        p.rect(265f, 80f, 130f, 375f, mix(th[2], th[1], 0.10f), 65f)
        innerGlow(p, 265f, 80f, 130f, 375f, 65f, mix(th[1], th[0], 0.55f), 0.55f * k, 18, 2.3f)
        p.line(391f, 140f, 391f, 395f, Col.alpha(th[0], 0.20f), 14f)
        p.line(391f, 140f, 391f, 395f, Col.alpha(th[0], 0.50f), 5f)
        p.rect(265f, 80f, 130f, 375f, Col.alpha(th[0], 0.5f), 65f, 2f)
        // iki cam şekil
        glassShape(p, 365f, 80f, 300f, 185f, 92f, th)
        glassShape(p, 365f, 250f, 300f, 190f, 95f, th)
        p.rect(415f, 250f, 225f, 36f, Col.alpha(th[1], 0.30f), 18f)
        innerGlow(p, 415f, 250f, 225f, 36f, 18f, th[0], 0.5f, 6, 2f)
        p.rect(415f, 250f, 225f, 36f, Col.alpha(th[0], 0.7f), 18f, 2.4f)
        p.save(); p.translate(468f, 268f)
        if (hs.isEmpty()) {
            val hx = sin(hrA); val hy = -cos(hrA); val mx = sin(miA); val my = -cos(miA)
            p.line(mx * 18f, my * 18f, mx * 152f, my * 152f, Col.alpha(th[3], 0.22f), 12f)
            p.line(mx * 18f, my * 18f, mx * 152f, my * 152f, th[3], 5f)
            capsule(p, hx * 26f, hy * 26f, hx * 118f, hy * 118f, th[3], 19f)
            p.circle(0f, 0f, 17f, Col.alpha(th[3], 0.30f)); p.circle(0f, 0f, 10.5f, th[3])
        }
        p.restore()
        if (hs.isNotEmpty()) {
            gText(p, hs, 515f, 168f, 120f, th[3]); gText(p, ms, 515f, 345f, 120f, th[3])
            // saniye: kapsülün içi alttan yukarı dolar
            val f = se / 60f
            val ih = 331f * f
            if (ih > 30f) p.rect(287f, 102f + 331f - ih, 86f, ih, Col.alpha(th[0], 0.55f), 43f)
            else if (ih > 2f) p.rect(287f, 102f + 331f - ih, 86f, ih, Col.alpha(th[0], 0.55f), ih / 2)
        }
    }

    /** Tasarım alanı 646×404. */
    private fun cam(p: Painter, th: IntArray, hrA: Float, miA: Float, se: Float, digital: Boolean, hs: String, ms: String, date: String) {
        val cx = 418f; val cy = 190f; val r = 187f
        val bright = mix(th[1], Col.WHITE, 0.55f)
        // zemin: sol koyu, kadranın alt sağında aydınlık
        for (i in 0 until 32) {
            val f = i / 31f
            p.rect(i * 646f / 32f, 0f, 646f / 32f + 1f, 404f, mix(mix(th[2], th[1], 0.16f), mix(th[2], th[1], 0.40f), f))
        }
        glow(p, cx + r * 0.6f, cy + r * 0.7f, r * 1.2f, bright, 0.38f)
        glow(p, 80f, 300f, 220f, th[2], 0.9f)
        // kadran: sol üst koyu, sağ alt aydınlık
        p.circle(cx, cy, r, th[2])
        for (i in 0 until 28) {
            val f = i / 27f
            val rr = r * (1 - f * 0.82f); val d = r * f * 0.82f
            p.circle(cx + d * 0.62f, cy + d * 0.78f, rr, Col.alpha(mix(th[1], bright, f), 0.03f + 0.085f * f * f))
        }
        p.circle(cx, cy, r, Col.alpha(th[0], 0.30f), 2f)
        for (i in 0 until 8) p.arc(cx, cy, r - 1f - i * 1.5f, -5f, 125f, Col.alpha(mix(th[0], bright, 0.5f), 0.55f * (1 - i / 8f)), 3f)
        p.arc(cx, cy, r + 3f, 5f, 110f, Col.alpha(bright, 0.25f), 7f)
        if (!digital) {
            val hx = sin(hrA); val hy = -cos(hrA); val mx = sin(miA); val my = -cos(miA)
            capsule(p, cx + hx * 26f, cy + hy * 26f, cx + hx * 112f, cy + hy * 112f, th[3], 24f)
            p.line(cx + mx * 20f, cy + my * 20f, cx + mx * 175f, cy + my * 175f, Col.alpha(th[3], 0.20f), 10f)
            p.line(cx + mx * 20f, cy + my * 20f, cx + mx * 175f, cy + my * 175f, th[3], 4.5f)
            p.circle(cx, cy, 10.5f, mix(th[3], th[1], 0.45f))
        } else {
            p.arc(cx, cy, r - 14f, 0f, 360f, Col.alpha(th[3], 0.10f), 5f)
            p.arc(cx, cy, r - 14f, -90f, se / 60f * 360f, Col.alpha(th[3], 0.25f), 12f)
            p.arc(cx, cy, r - 14f, -90f, se / 60f * 360f, th[3], 5f)
            gText(p, "$hs:$ms", cx, cy - 8f, 84f, th[3])
            p.text(date, cx, cy + 58f, 20f, Col.alpha(th[3], 0.85f), Align.CENTER, bold = true)
        }
    }

    override fun draw(p: Painter, env: Env) {
        val th = colors(env)
        val st = pick(env, "xs.stil", STYLES.size)
        cal.timeInMillis = env.now()
        val h24 = cal.get(Calendar.HOUR_OF_DAY); val mi = cal.get(Calendar.MINUTE)
        val se = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        var hh = h24
        if (env.getInt("xs.24", 1) == 0) { hh %= 12; if (hh == 0) hh = 12 }
        val hs = "%02d".format(hh); val ms = "%02d".format(mi)
        val hrA = ((h24 % 12) + mi / 60f + se / 3600f) / 12f * TAU
        val miA = (mi + se / 60f) / 60f * TAU
        p.rect(0f, 0f, vw, vh, Col.BG)
        p.save(); p.scale(vw / 976f, vh / 596f, 0f, 0f)
        if (st < 2) {
            p.save(); p.scale(976f / 795f, 596f / 500f, 0f, 0f)
            sanat(p, th, env.uptime() / 1000f, hrA, miA, se, if (st == 1) hs else "", ms)
            p.restore()
        } else {
            p.save(); p.scale(976f / 646f, 596f / 404f, 0f, 0f)
            cam(p, th, hrA, miA, se, st == 3, hs, ms, dateText(cal))
            p.restore()
            val (lx, ly1, ly2) = Panel.lenses(env)
            val lr = Panel.lensRadius(env)
            p.circle(lx, ly1, lr + 4f, Col.alpha(th[0], 0.22f), 9f); p.circle(lx, ly2, lr + 4f, Col.alpha(th[0], 0.22f), 9f)
        }
        p.restore()
        if (env.uptime() < nameUntil) {
            p.rect(vw / 2 - 250f, vh - 66f, 500f, 48f, 0xCC000000.toInt(), 24f)
            p.text("${STYLES[st]} · ${COLORS[pick(env, "xs.renk", COLORS.size)]}", vw / 2, vh - 42f, 26f, Col.WHITE, Align.CENTER, bold = true)
        }
    }
}
