package com.gokhan.arkaekran.core

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val W = Page.W
private const val H = Page.H

internal val COLOR_NAMES = listOf("Turuncu", "Mavi", "Yeşil", "Mor", "Pembe", "Camgöbeği", "Sarı", "Beyaz")
internal fun colorOf(i: Int) = Col.ACCENTS[i.mod(Col.ACCENTS.size)]

/** Gün içi adım sayısı (Adım Sayar ile aynı tabanı kullanır). */
internal fun todaySteps(env: Env): Int? {
    val total = env.steps() ?: return null
    val day = (env.now() + java.util.TimeZone.getDefault().getOffset(env.now())) / 86_400_000L
    if (env.get("adim.gun", "") != day.toString() || total < env.getInt("adim.taban", 0)) {
        env.put("adim.gun", day.toString()); env.putInt("adim.taban", total)
    }
    return total - env.getInt("adim.taban", total)
}

/** Kendi saatini tasarla: tür, yazı biçimi, renkler, çerçeve, arka plan. */
class CustomClock : Page("ozelsaat", "Kendi Saatim", "Saat") {
    override val fps get() = 20
    override val full get() = false

    companion object {
        val KINDS = listOf("Dijital", "Analog")
        val FRAMES = listOf("Yok", "Yuvarlak çerçeve", "Çift çizgi", "Köşe işaretleri", "Parlayan halka")
        val BACKS = listOf("Siyah", "İki renkli geçiş", "Yıldızlı gökyüzü", "Izgara")
    }

    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        val c1 = colorOf(env.getInt("oc.renk1", 0)); val c2 = colorOf(env.getInt("oc.renk2", 5))
        val glow = env.get("oc.parilti", "1") == "1"
        // Arka plan
        when (env.getInt("oc.arka", 0)) {
            1 -> for (i in 0 until 24) p.rect(0f, i * H / 24f, W, H / 24f + 2, mixC(Col.alpha(c2, 1f), 0xFF000000.toInt(), 0.82f - 0.3f * i / 24f))
            2 -> for (i in 0 until 60) p.circle(noise(i) * W, noise(i, 1) * H, 1f + noise(i, 2) * 1.8f, Col.alpha(Col.WHITE, 0.2f + 0.7f * abs(sin(env.uptime() / 1000f * (0.6f + noise(i, 3)) + i))))
            3 -> { for (g in 0..16) p.line(g * W / 16, 0f, g * W / 16, H, Col.alpha(c2, 0.12f), 1.5f); for (g in 0..12) p.line(0f, g * H / 12, W, g * H / 12, Col.alpha(c2, 0.12f), 1.5f) }
        }
        when (env.getInt("oc.cerceve", 0)) {
            1 -> p.rect(14f, 14f, W - 28f, H - 28f, c1, 40f, 4f)
            2 -> { p.rect(14f, 14f, W - 28f, H - 28f, c1, 30f, 3f); p.rect(26f, 26f, W - 52f, H - 52f, c2, 22f, 2f) }
            3 -> for (sx in listOf(0, 1)) for (sy in listOf(0, 1)) {
                val x = if (sx == 0) 20f else W - 20f; val y = if (sy == 0) 20f else H - 20f
                val dx = if (sx == 0) 1 else -1; val dy = if (sy == 0) 1 else -1
                p.line(x, y, x + 70f * dx, y, c1, 5f); p.line(x, y, x, y + 70f * dy, c1, 5f)
            }
            4 -> { for (k in 0 until 6) p.circle(W / 2, H / 2, 225f + k * 3f, Col.alpha(c1, 0.10f), 6f); p.circle(W / 2, H / 2, 225f, c1, 4f) }
        }
        val h12 = env.get("oc.24", "1") != "1"
        val hour = c.get(Calendar.HOUR_OF_DAY).let { if (h12) (it % 12).let { v -> if (v == 0) 12 else v } else it }
        val sec = c.get(Calendar.SECOND)
        val size = env.getInt("oc.boyut", 100) / 100f
        p.font(env.getInt("oc.font", 0))
        if (env.getInt("oc.tur", 0) == 0) {
            val t = (if (h12) hour.toString() else two(hour)) + ":" + two(c.get(Calendar.MINUTE))
            val fs = 210f * size
            if (glow) for (k in 1..3) p.text(t, W / 2, 200f, fs + k * 5f, Col.alpha(c1, 0.10f), bold = true)
            p.text(t, W / 2, 200f, fs, c1, bold = true)
            if (env.get("oc.tarih", "1") == "1") p.text(dateLine(c), W / 2, 200f + fs * 0.62f, 38f, c2)
            if (env.get("oc.saniye", "1") == "1") {
                p.rect(80f, H - 70f, W - 160f, 8f, Col.alpha(c2, 0.2f), 4f)
                p.rect(80f, H - 70f, (W - 160f) * (sec + 1) / 60f, 8f, c2, 4f)
            }
        } else {
            val cx = W / 2; val cy = H / 2; val r = 200f * size.coerceAtMost(1.1f)
            p.circle(cx, cy, r, Col.alpha(c2, 0.5f), 4f)
            for (i in 0 until 60) {
                val a = i * 6f * PI.toFloat() / 180f
                val l = if (i % 5 == 0) 24f else 9f
                p.line(cx + sin(a) * (r - l), cy - cos(a) * (r - l), cx + sin(a) * (r - 4f), cy - cos(a) * (r - 4f), if (i % 5 == 0) c1 else Col.GRAY, if (i % 5 == 0) 5f else 2f)
            }
            val hm = (hour % 12 + c.get(Calendar.MINUTE) / 60f) * 30f
            val mm = (c.get(Calendar.MINUTE) + sec / 60f) * 6f
            val ss = (sec + c.get(Calendar.MILLISECOND) / 1000f) * 6f
            fun hand(deg: Float, len: Float, w: Float, col: Int) { val a = deg * PI.toFloat() / 180f; p.line(cx, cy, cx + sin(a) * len, cy - cos(a) * len, col, w) }
            if (glow) { hand(hm, r * 0.5f, 16f, Col.alpha(c1, 0.15f)); hand(mm, r * 0.75f, 12f, Col.alpha(c1, 0.15f)) }
            hand(hm, r * 0.5f, 10f, c1); hand(mm, r * 0.75f, 7f, c1)
            if (env.get("oc.saniye", "1") == "1") hand(ss, r * 0.85f, 3f, c2)
            p.circle(cx, cy, 10f, c2)
            if (env.get("oc.tarih", "1") == "1") p.text(dateLine(c), cx, cy + r * 0.42f, 24f, Col.GRAY)
        }
        p.font(0)
    }

    private fun mixC(a: Int, b: Int, k: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - k) + ((b shr s) and 255) * k).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
