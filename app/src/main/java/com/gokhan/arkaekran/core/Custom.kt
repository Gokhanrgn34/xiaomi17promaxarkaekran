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

/** Spor sayfası: gösterilecek kutuları ayarlardan işaretlersin. */
class SportPage : Page("spor", "Spor", "Sağlık") {
    override val fps get() = 4
    override val needs get() = setOf(Need.STEPS, Need.SPEED)
    private var runStart = 0L
    private var elapsed = 0L
    private var running = false

    companion object {
        val TILES = listOf("Adım halkası", "Mesafe", "Kalori", "Günlük hedef", "Antrenman süresi (dokun: başlat/durdur)", "Hız", "Aktif dakika (tahmini)")
    }

    private fun chosen(env: Env): List<Int> {
        val raw = env.get("spor.goster", "0,1,2,4")
        return raw.split(',').mapNotNull { it.toIntOrNull() }.filter { it in TILES.indices }
    }

    override fun tap(x: Float, y: Float, env: Env) {
        val list = chosen(env)
        val n = list.size
        if (n == 0) return
        val (cols, rows) = grid(n)
        val cw = (W - 40f) / cols; val ch = (H - 40f) / rows
        val idx = ((y - 20f) / ch).toInt().coerceIn(0, rows - 1) * cols + ((x - 20f) / cw).toInt().coerceIn(0, cols - 1)
        if (list.getOrNull(idx) == 4) {
            if (running) { elapsed += env.uptime() - runStart; running = false } else { runStart = env.uptime(); running = true }
            env.vibrate(25)
        }
    }

    private fun grid(n: Int) = when { n <= 1 -> 1 to 1; n == 2 -> 2 to 1; n <= 4 -> 2 to 2; n <= 6 -> 3 to 2; else -> 4 to 2 }

    override fun draw(p: Painter, env: Env) {
        val list = chosen(env)
        if (list.isEmpty()) { p.text("Ayarlardan gösterilecek kutuları işaretle", W / 2, H / 2, 28f, Col.GRAY); return }
        val steps = todaySteps(env)
        val goal = env.getInt("spor.hedef", 10000).coerceAtLeast(1000)
        val (cols, rows) = grid(list.size)
        val cw = (W - 40f) / cols; val ch = (H - 40f) / rows
        val accent = env.accent
        for ((i, id) in list.withIndex()) {
            val x = 20f + (i % cols) * cw + 5f; val y = 20f + (i / cols) * ch + 5f
            val w = cw - 10f; val h = ch - 10f
            val cx = x + w / 2; val cy = y + h / 2
            p.rect(x, y, w, h, Col.DARK, 26f)
            val small = h < 200f
            fun big(s: String, unit: String, label: String, color: Int = Col.WHITE) {
                p.text(label, cx, y + 26f, 22f, Col.GRAY)
                p.text(s, cx, cy + 2f, if (small) 64f else 84f, color, bold = true)
                p.text(unit, cx, y + h - 26f, 24f, Col.GRAY)
            }
            when (id) {
                0 -> {
                    val r = minOf(w, h) * 0.36f
                    p.arc(cx, cy, r, 0f, 360f, Col.alpha(Col.GREEN, 0.18f), 20f)
                    p.arc(cx, cy, r, -90f, 360f * ((steps ?: 0) / goal.toFloat()).coerceIn(0f, 1f), Col.GREEN, 20f)
                    p.text((steps ?: 0).toString(), cx, cy - 6f, if (small) 44f else 58f, Col.WHITE, bold = true)
                    p.text("adım", cx, cy + (if (small) 30f else 40f), 22f, Col.GRAY)
                }
                1 -> big(String.format(TR, "%.2f", (steps ?: 0) * 0.00072), "km", "Mesafe")
                2 -> big(((steps ?: 0) * 0.04f).toInt().toString(), "kcal (tahmini)", "Kalori", Col.ORANGE)
                3 -> big("%" + (((steps ?: 0) * 100L) / goal).coerceAtMost(999).toString(), "hedef $goal adım", "Günlük hedef", Col.CYAN)
                4 -> {
                    val ms = elapsed + if (running) env.uptime() - runStart else 0L
                    val s = ms / 1000
                    big("%02d:%02d".format(s / 60, s % 60), if (running) "devam ediyor" else "başlatmak için dokun", "Antrenman", if (running) Col.GREEN else Col.WHITE)
                }
                5 -> big(String.format(TR, "%.1f", env.speedKmh() ?: 0f), "km/sa", "Hız", accent)
                else -> big((((steps ?: 0) / 100)).toString(), "dakika (tahmini)", "Aktif dakika", Col.PURPLE)
            }
        }
    }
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

/** Kendi emojim: yazdığın emoji veya kısa yazılar seçtiğin animasyonla hareket eder. */
class MyEmoji : Page("kendiemoji", "Kendi Emojim", "LED") {
    override val fps get() = 40
    override val full get() = true
    private val bursts = ArrayList<FloatArray>()

    companion object {
        val ANIMS = listOf("Zıplayan", "Yağmur gibi düşen", "Yükselen balonlar", "Dönen halka", "Dalga", "Dolaşan", "Kalp atışı", "Ortadan saçılan")
    }

    private fun items(env: Env): List<String> {
        val raw = env.get("ke.metin", "😀 ❤️ ✨ 🚀")
        val parts = raw.split(' ', '|', ',').map { it.trim() }.filter { it.isNotEmpty() }
        return parts.ifEmpty { listOf("😀") }
    }

    override fun tap(x: Float, y: Float, env: Env) {
        env.vibrate(15)
        for (i in 0 until 14) bursts.add(floatArrayOf(x, y, (noise(i, env.uptime().toInt()) - 0.5f) * 520f, -140f - noise(i, 3) * 300f, env.uptime().toFloat(), (i % 5).toFloat()))
        if (bursts.size > 80) bursts.subList(0, bursts.size - 80).clear()
    }

    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000f
        val list = items(env)
        val size = env.getInt("ke.boyut", 90).toFloat()
        val count = env.getInt("ke.adet", 12).coerceIn(1, 40)
        val speed = env.getInt("ke.hiz", 3).coerceIn(1, 8) / 3f
        val anim = env.getInt("ke.anim", 0).mod(ANIMS.size)
        val back = env.getInt("ke.arka", 0)
        val bc = if (back == 0) 0 else colorOf(back - 1)
        val bgc = (0xFF shl 24) or (((bc shr 16) and 255) / 5 shl 16) or (((bc shr 8) and 255) / 5 shl 8) or ((bc and 255) / 5)
        p.rect(0f, 0f, vw, vh, bgc)
        val cx = inset + (vw - inset) / 2; val cy = vh / 2
        val areaW = vw - inset
        for (i in 0 until count) {
            val e = list[i % list.size]
            val s = size * (0.6f + 0.6f * noise(i, 1))
            val ph = noise(i) * 6.28f
            var x = cx; var y = cy; var sc = 1f
            when (anim) {
                0 -> { x = inset + areaW * (0.08f + 0.84f * noise(i, 2)); val b = abs(sin(t * 2.2f * speed + ph)); y = vh - s * 0.6f - b * (vh * 0.7f) }
                1 -> { x = inset + areaW * noise(i, 2); y = ((t * 120f * speed * (0.6f + noise(i, 3)) + noise(i) * vh * 2) % (vh + 2 * s)) - s }
                2 -> { x = inset + areaW * noise(i, 2) + sin(t * speed + ph) * 30f; y = vh + s - ((t * 90f * speed * (0.6f + noise(i, 3)) + noise(i) * vh * 2) % (vh + 2 * s)) }
                3 -> { val a = t * 0.9f * speed + i * 2 * PI.toFloat() / count; x = cx + cos(a) * areaW * 0.36f; y = cy + sin(a) * vh * 0.36f }
                4 -> { x = inset + areaW * (i + 0.5f) / count; y = cy + sin(t * 2.4f * speed + i * 0.6f) * vh * 0.3f }
                5 -> { x = cx + sin(t * 0.5f * speed + ph) * areaW * 0.4f * noise(i, 2) * 1.3f; y = cy + cos(t * 0.43f * speed + ph * 1.3f) * vh * 0.38f }
                6 -> { val a = i * 2.4f; val rr = 40f + (i / 3) * 0 + 150f * noise(i, 2); x = cx + cos(a) * rr * 1.8f; y = cy + sin(a) * rr; sc = 0.8f + 0.4f * abs(sin(t * 3f * speed + ph)) }
                else -> { val k = (t * 0.45f * speed + noise(i)) % 1f; val a = noise(i, 2) * 6.28f; x = cx + cos(a) * k * areaW * 0.55f; y = cy + sin(a) * k * vh * 0.6f; sc = 0.3f + k }
            }
            p.text(e, x, y, s * sc, Col.WHITE)
        }
        val now = env.uptime().toFloat()
        bursts.removeAll { now - it[4] > 1400f }
        for (b in bursts) {
            val k = (now - b[4]) / 1000f
            p.text(list[b[5].toInt() % list.size], b[0] + b[2] * k, b[1] + b[3] * k + 520f * k * k, size * 0.7f, Col.alpha(Col.WHITE, 1f - k / 1.4f))
        }
    }
}

/** Kendi kutularını seç: düzen ve her kutunun türü ayarlardan, dokununca da değişir. */
class WidgetBuilder : Page("widget", "Kendi Kutularım", "Araçlar") {
    override val fps get() = 5
    override val needs get() = setOf(Need.STEPS)
    private var swStart = 0L
    private var swElapsed = 0L
    private var swRun = false

    companion object {
        val LAYOUTS = listOf("4 kutu (2×2)", "6 kutu (3×2)", "Büyük + 2 küçük", "3 kutu yan yana", "Tek büyük kutu")
        val TYPES = listOf("Saat", "Tarih", "Pil", "Adım", "Sıcaklık", "Çalan müzik", "Notum", "Bildirim sayısı", "Kronometre (dokun)", "Boş")
        fun boxCount(layout: Int) = intArrayOf(4, 6, 3, 3, 1)[layout.mod(5)]
    }

    private fun rects(layout: Int): List<FloatArray> {
        val g = 14f; val x0 = 20f; val y0 = 20f; val aw = W - 40f; val ah = H - 40f
        return when (layout.mod(5)) {
            0 -> (0 until 4).map { floatArrayOf(x0 + (it % 2) * (aw + g) / 2, y0 + (it / 2) * (ah + g) / 2, (aw - g) / 2, (ah - g) / 2) }
            1 -> (0 until 6).map { floatArrayOf(x0 + (it % 3) * (aw + g) / 3, y0 + (it / 3) * (ah + g) / 2, (aw - 2 * g) / 3, (ah - g) / 2) }
            2 -> listOf(floatArrayOf(x0, y0, aw, (ah - g) * 0.58f), floatArrayOf(x0, y0 + (ah - g) * 0.58f + g, (aw - g) / 2, (ah - g) * 0.42f), floatArrayOf(x0 + (aw + g) / 2, y0 + (ah - g) * 0.58f + g, (aw - g) / 2, (ah - g) * 0.42f))
            3 -> (0 until 3).map { floatArrayOf(x0 + it * (aw + g) / 3, y0, (aw - 2 * g) / 3, ah) }
            else -> listOf(floatArrayOf(x0, y0, aw, ah))
        }
    }

    override fun tap(x: Float, y: Float, env: Env) {
        val rs = rects(env.getInt("wg.duzen", 0))
        for ((i, r) in rs.withIndex()) if (x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]) {
            val type = env.getInt("wg.k$i", i).mod(TYPES.size)
            if (type == 8) { if (swRun) { swElapsed += env.uptime() - swStart; swRun = false } else { swStart = env.uptime(); swRun = true } }
            else env.putInt("wg.k$i", (type + 1) % TYPES.size)
            env.vibrate(15)
            return
        }
    }

    override fun draw(p: Painter, env: Env) {
        val layout = env.getInt("wg.duzen", 0)
        val c = cal(env)
        val colorful = env.get("wg.renkli", "1") == "1"
        for ((i, r) in rectsWith(layout).withIndex()) {
            val type = env.getInt("wg.k$i", i).mod(TYPES.size)
            val col = if (colorful) colorOf(env.getInt("wg.r$i", i)) else env.accent
            val x = r[0]; val y = r[1]; val w = r[2]; val h = r[3]
            p.rect(x, y, w, h, Col.DARK, 26f)
            p.rect(x, y, 8f, h, col, 4f)
            val cx = x + w / 2 + 4f; val cy = y + h / 2
            val big = if (h > 300f) 1.5f else if (h > 190f) 1.1f else 0.85f
            when (type) {
                0 -> { p.text(hm(c), cx, cy, 72f * big, Col.WHITE, bold = true); p.text(two(c.get(Calendar.SECOND)), cx, cy + 44f * big, 24f, col) }
                1 -> { p.text(c.get(Calendar.DAY_OF_MONTH).toString(), cx, cy - 10f * big, 86f * big, col, bold = true); p.text(MONTHS[c.get(Calendar.MONTH)] + " " + DAYS[c.get(Calendar.DAY_OF_WEEK) - 1], cx, cy + 50f * big, 22f, Col.GRAY) }
                2 -> { val b = env.battery(); p.text("%${b.level}", cx, cy - 8f, 72f * big, if (b.level <= 15 && !b.charging) Col.RED else Col.WHITE, bold = true); p.text(if (b.charging) "şarj oluyor" else "pil", cx, cy + 46f * big, 22f, Col.GRAY) }
                3 -> { p.text((todaySteps(env) ?: 0).toString(), cx, cy - 8f, 66f * big, Col.GREEN, bold = true); p.text("adım", cx, cy + 44f * big, 22f, Col.GRAY) }
                4 -> { val wx = env.weather(); p.text(wx?.let { "${it.temp.toInt()}°" } ?: "—", cx, cy - 8f, 76f * big, Col.CYAN, bold = true); p.text(wx?.city ?: "hava bekleniyor", cx, cy + 46f * big, 22f, Col.GRAY) }
                5 -> { val m = env.media(); p.text(fit(p, m?.title ?: "Müzik çalmıyor", 26f, w - 40f), cx, cy - 10f, 26f, Col.WHITE, bold = true); p.text(fit(p, m?.artist ?: "", 22f, w - 40f), cx, cy + 26f, 22f, Col.GRAY) }
                6 -> { val lines = wrap(p, env.get("wg.not", "Notunu ayarlardan yaz"), 26f, w - 40f, 4); for ((k, s) in lines.withIndex()) p.text(s, cx, cy + (k - (lines.size - 1) / 2f) * 32f, 26f, Col.WHITE) }
                7 -> { val n = env.notifications()?.size ?: 0; p.text(n.toString(), cx, cy - 8f, 76f * big, if (n > 0) col else Col.GRAY, bold = true); p.text("bildirim", cx, cy + 46f * big, 22f, Col.GRAY) }
                8 -> { val s = (swElapsed + if (swRun) env.uptime() - swStart else 0L) / 1000; p.text("%02d:%02d".format(s / 60, s % 60), cx, cy - 6f, 64f * big, if (swRun) Col.GREEN else Col.WHITE, bold = true); p.text(if (swRun) "durdurmak için dokun" else "başlatmak için dokun", cx, cy + 42f * big, 20f, Col.GRAY) }
                else -> p.text("＋", cx, cy, 50f, Col.GRAY)
            }
        }
    }

    private fun rectsWith(layout: Int) = rects(layout)
}
