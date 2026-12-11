package com.gokhan.arkaekran.core

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val W = Page.W
private const val H = Page.H

internal val TR = Locale.forLanguageTag("tr-TR")
internal val SHORT_DAYS = arrayOf("Paz", "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt")
internal val DAYS = arrayOf("Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi")
internal val MONTHS = arrayOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

internal fun cal(env: Env, tz: TimeZone = TimeZone.getDefault()): Calendar =
    Calendar.getInstance(tz).apply { timeInMillis = env.now() }

internal fun two(n: Int) = n.toString().padStart(2, '0')
internal fun hm(c: Calendar) = two(c.get(Calendar.HOUR_OF_DAY)) + ":" + two(c.get(Calendar.MINUTE))
internal fun dateLine(c: Calendar) =
    "${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]} ${DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]}"

class DigitalClock : Page("dijital", "Dijital Saat", "Saat") {
    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        p.text(hm(c), W / 2, 190f, 210f, Col.WHITE, bold = true)
        p.text(dateLine(c), W / 2, 335f, 40f, env.accent)
        val b = env.battery()
        p.text("%${b.level}" + if (b.charging) "  şarj oluyor" else "", W / 2, 400f, 30f, Col.GRAY)
        val s = c.get(Calendar.SECOND)
        p.rect(80f, 445f, 480f, 8f, Col.DARK, 4f)
        p.rect(80f, 445f, 480f * (s + 1) / 60f, 8f, env.accent, 4f)
    }
}

class AnalogClock : Page("analog", "Analog Saat", "Saat") {
    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        val cx = W / 2
        val cy = H / 2
        val r = 225f
        for (i in 0 until 60) {
            val big = i % 5 == 0
            val a = i * PI / 30
            val r1 = r - if (big) 28f else 12f
            p.line(cx + r1 * sin(a).toFloat(), cy - r1 * cos(a).toFloat(), cx + r * sin(a).toFloat(), cy - r * cos(a).toFloat(),
                if (big) Col.WHITE else Col.GRAY, if (big) 6f else 2f)
        }
        fun hand(frac: Double, len: Float, width: Float, color: Int) {
            val a = frac * 2 * PI
            p.line(cx, cy, cx + len * sin(a).toFloat(), cy - len * cos(a).toFloat(), color, width)
        }
        val s = c.get(Calendar.SECOND)
        val m = c.get(Calendar.MINUTE) + s / 60.0
        val h = c.get(Calendar.HOUR) + m / 60.0
        p.text(c.get(Calendar.DAY_OF_MONTH).toString() + " " + MONTHS[c.get(Calendar.MONTH)], cx, cy + 90f, 30f, Col.GRAY)
        hand(h / 12, 120f, 16f, Col.WHITE)
        hand(m / 60, 180f, 10f, Col.WHITE)
        hand(s / 60.0, 200f, 4f, env.accent)
        p.circle(cx, cy, 14f, env.accent)
    }
}

class GiantClock : Page("dev", "Dev Rakamlar", "Saat") {
    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        p.text(two(c.get(Calendar.HOUR_OF_DAY)), W / 2, 125f, 270f, Col.WHITE, bold = true)
        p.text(two(c.get(Calendar.MINUTE)), W / 2, 355f, 270f, env.accent, bold = true)
    }
}

class WordClock : Page("kelime", "Yazıyla Saat", "Saat") {
    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        val words = words(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
        p.text("Saat", W / 2, 70f, 40f, Col.GRAY)
        val lines = wrap(p, words, 68f, W - 40, 4)
        var y = H / 2 - (lines.size - 1) * 42f + 20
        for (l in lines) { p.text(l, W / 2, y, 68f, Col.WHITE, bold = true); y += 84f }
    }

    companion object {
        private val ONES = arrayOf("", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz")
        private val TENS = arrayOf("", "on", "yirmi", "otuz", "kırk", "elli")
        fun number(n: Int): String =
            if (n == 0) "sıfır" else listOf(TENS[n / 10], ONES[n % 10]).filter { it.isNotEmpty() }.joinToString(" ")
        fun words(h: Int, m: Int): String = if (m == 0) number(h) else number(h) + " " + number(m)
    }
}

class BinaryClock : Page("ikili", "İkili Saat", "Saat") {
    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        val digits = intArrayOf(
            c.get(Calendar.HOUR_OF_DAY) / 10, c.get(Calendar.HOUR_OF_DAY) % 10,
            c.get(Calendar.MINUTE) / 10, c.get(Calendar.MINUTE) % 10,
            c.get(Calendar.SECOND) / 10, c.get(Calendar.SECOND) % 10,
        )
        for ((i, d) in digits.withIndex()) {
            val x = 75f + i * 92f + (i / 2) * 15f
            for (bit in 0..3) {
                val y = 340f - bit * 88f
                p.circle(x, y, 34f, if (d and (1 shl bit) != 0) env.accent else Col.DARK)
            }
            p.text(d.toString(), x, 420f, 36f, Col.GRAY)
        }
    }
}

class WorldClock : Page("dunya", "Dünya Saatleri", "Saat") {
    private val cities = listOf(
        "İstanbul" to "Europe/Istanbul", "Londra" to "Europe/London", "Berlin" to "Europe/Berlin",
        "New York" to "America/New_York", "Dubai" to "Asia/Dubai", "Bakü" to "Asia/Baku",
        "Tokyo" to "Asia/Tokyo", "Pekin" to "Asia/Shanghai", "Sidney" to "Australia/Sydney", "Los Angeles" to "America/Los_Angeles",
    )
    private var first = 0
    override fun draw(p: Painter, env: Env) {
        for (i in 0 until 5) {
            val (name, zone) = cities[(first + i) % cities.size]
            val c = cal(env, TimeZone.getTimeZone(zone))
            val y = 52f + i * 88f
            p.rect(20f, y - 38f, W - 40, 76f, Col.DARK, 20f)
            p.text(name, 48f, y, 36f, Col.WHITE, Align.LEFT)
            p.text(hm(c), W - 48, y, 46f, env.accent, Align.RIGHT, bold = true)
        }
    }
    override fun tap(x: Float, y: Float, env: Env) { first = (first + 5) % cities.size }
}

class CalendarPage : Page("takvim", "Takvim", "Saat") {
    private var offset = 0
    override fun enter(env: Env) { offset = 0 }
    override fun draw(p: Painter, env: Env) {
        val today = cal(env)
        val c = cal(env)
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.add(Calendar.MONTH, offset)
        p.text("‹", 50f, 36f, 56f, env.accent)
        p.text("›", W - 50, 36f, 56f, env.accent)
        p.text("${MONTHS[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}", W / 2, 36f, 40f, Col.WHITE, bold = true)
        val names = arrayOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")
        for (i in 0..6) p.text(names[i], 50f + i * 90f, 96f, 28f, Col.GRAY)
        var col = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
        var row = 0
        for (d in 1..c.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            val x = 50f + col * 90f
            val y = 150f + row * 62f
            val isToday = offset == 0 && d == today.get(Calendar.DAY_OF_MONTH)
            if (isToday) p.circle(x, y, 29f, env.accent)
            p.text(d.toString(), x, y, 30f, if (isToday) Col.BG else Col.WHITE, bold = isToday)
            if (++col == 7) { col = 0; row++ }
        }
    }
    override fun tap(x: Float, y: Float, env: Env) { if (y < 80) offset += if (x < W / 2) -1 else 1 }
}

class YearProgress : Page("yil", "Zaman İlerlemesi", "Saat") {
    override fun draw(p: Painter, env: Env) {
        val c = cal(env)
        val minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        val day = minutes / 1440f
        val week = ((c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + day) / 7f
        val month = (c.get(Calendar.DAY_OF_MONTH) - 1 + day) / c.getActualMaximum(Calendar.DAY_OF_MONTH)
        val year = (c.get(Calendar.DAY_OF_YEAR) - 1 + day) / c.getActualMaximum(Calendar.DAY_OF_YEAR)
        val rows = listOf("Gün" to day, "Hafta" to week, "Ay" to month, "Yıl ${c.get(Calendar.YEAR)}" to year)
        for ((i, r) in rows.withIndex()) {
            val y = 50f + i * 115f
            p.text(r.first, 30f, y, 36f, Col.WHITE, Align.LEFT, bold = true)
            p.text(String.format(TR, "%%%.1f", r.second * 100), W - 30, y, 36f, env.accent, Align.RIGHT)
            p.rect(30f, y + 36f, W - 60, 22f, Col.DARK, 11f)
            p.rect(30f, y + 36f, maxOf(22f, (W - 60) * r.second), 22f, env.accent, 11f)
        }
    }
}

/** Seçilen güne kalan gün sayısı. */
class DayCounter : Page("gunsay", "Gün Sayacı", "Saat") {
    private val minus = Button(40f, 370f, 130f, 80f)
    private val plus = Button(470f, 370f, 130f, 80f)
    private val reset = Button(220f, 370f, 200f, 80f)
    private fun today(env: Env): Long {
        val c = cal(env)
        return Math.floorDiv(c.timeInMillis + c.timeZone.getOffset(c.timeInMillis), 86_400_000L)
    }
    private fun target(env: Env) = env.get("gunsay.hedef", "").toLongOrNull() ?: (today(env) + 30)
    override fun draw(p: Painter, env: Env) {
        val t = target(env)
        val left = t - today(env)
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = t * 86_400_000L }
        p.text(if (left >= 0) "Kalan gün" else "Geçen gün", W / 2, 50f, 36f, Col.GRAY)
        p.text(Math.abs(left).toString(), W / 2, 180f, 200f, env.accent, bold = true)
        p.text("${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}", W / 2, 315f, 36f, Col.WHITE)
        minus.draw(p, "−1")
        reset.draw(p, "+30 gün")
        plus.draw(p, "+1")
    }
    override fun tap(x: Float, y: Float, env: Env) {
        val d = if (minus.hit(x, y)) -1 else if (plus.hit(x, y)) 1 else if (reset.hit(x, y)) 30 else return
        env.put("gunsay.hedef", (target(env) + d).toString())
    }
    override fun longPress(x: Float, y: Float, env: Env) { env.put("gunsay.hedef", today(env).toString()) }
}
