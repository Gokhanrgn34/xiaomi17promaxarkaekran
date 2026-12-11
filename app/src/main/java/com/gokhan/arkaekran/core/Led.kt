package com.gokhan.arkaekran.core

import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

private const val W = Page.W
private const val H = Page.H

/** HSV'den renk; [h] 0–1 arası döner. */
fun hsv(h: Float, s: Float = 1f, v: Float = 1f): Int {
    val x = ((h % 1f) + 1f) % 1f * 6f
    val i = x.toInt()
    val f = x - i
    fun c(n: Float) = (n.coerceIn(0f, 1f) * 255).toInt()
    val p = v * (1 - s)
    val q = v * (1 - s * f)
    val t = v * (1 - s * (1 - f))
    val (r, g, b) = when (i % 6) {
        0 -> Triple(v, t, p)
        1 -> Triple(q, v, p)
        2 -> Triple(p, v, t)
        3 -> Triple(p, q, v)
        4 -> Triple(t, p, v)
        else -> Triple(v, p, q)
    }
    return (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
}

/** Sabit bir karışım: aynı girdiler hep aynı 0–1 değerini verir. */
internal fun noise(a: Int, b: Int = 0): Float {
    var n = a * 374761393 + b * 668265263
    n = (n xor (n ushr 13)) * 1274126177
    return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
}

/** Emojileri ve birleşik karakterleri bölmeden harflere ayırır. */
fun graphemes(s: String): List<String> {
    val it = BreakIterator.getCharacterInstance()
    it.setText(s)
    val out = ArrayList<String>()
    var start = it.first()
    var end = it.next()
    while (end != BreakIterator.DONE) {
        out.add(s.substring(start, end))
        start = end
        end = it.next()
    }
    return out
}

/**
 * Bir seçeneğin değeri: tek seçim, işaretlenenleri sırayla veya rastgele.
 * `<key>.mod` 0/1/2, `<key>.sec` işaretli sıralar (boşsa hepsi), `<key>.sure` saniye.
 */
fun pick(env: Env, key: String, count: Int, def: Int = 0): Int {
    val mode = env.getInt("$key.mod", 0)
    if (mode == 0) return env.getInt(key, def).mod(count)
    val marked = env.get("$key.sec", "").split(',').mapNotNull { it.toIntOrNull() }.filter { it in 0 until count }
    val list = marked.ifEmpty { (0 until count).toList() }
    val slot = (env.uptime() / (env.getInt("$key.sure", 6).coerceAtLeast(1) * 1000L)).toInt()
    if (mode == 1) return list[slot.mod(list.size)]
    return list[(noise(slot, key.hashCode()) * 9973).toInt().mod(list.size)]
}

/** Elle değiştirince otomatik seçim kapanır. */
fun choose(env: Env, key: String, value: Int) {
    env.putInt("$key.mod", 0)
    env.putInt(key, value)
}

/** Ayar ekranı ile arka ekranın ortak seçenek listeleri. */
object Led {
    val EFFECTS = listOf(
        "Sola kayan", "Sağa kayan", "Yukarı kayan", "Aşağı kayan", "Sabit", "Yanıp sönen", "Nefes alan", "Dalga",
        "Zıplayan", "Daktilo", "Yakınlaşan", "Kalp atışı", "Titreyen", "Dönen harfler", "Çevrilen", "Neon",
        "Glitch", "Düşen harfler", "Dağılıp toplanan", "Sarkaç", "Parıltı", "Kelime kelime",
    )
    val COLORS = listOf(
        "Turuncu", "Mavi", "Yeşil", "Mor", "Pembe", "Camgöbeği", "Sarı", "Beyaz", "Kırmızı",
        "Gökkuşağı", "Renkli harfler", "Ateş", "Okyanus", "Polis",
    )
    val STYLES = listOf("Normal yazı", "LED nokta")
    val MESSAGES = listOf(
        "SELAM 👋", "MEŞGULÜM ⛔", "TOPLANTIDAYIM", "SENİ SEVİYORUM ❤️", "TEŞEKKÜRLER 🙏", "İYİ Kİ DOĞDUN 🎂",
        "GÜNAYDIN ☀️", "İYİ GECELER 🌙", "ACİL! 🚨", "BENİ ARA 📞", "KOLAY GELSİN 💪", "AFİYET OLSUN 🍽️", "GOOOL ⚽",
    )

    /** Önce kullanıcının yazıları ( | ile ayrılmış), sonra hazır mesajlar. */
    fun messages(env: Env): List<String> =
        env.get("led.yazi", "MERHABA ✨").split('|').map { it.trim() }.filter { it.isNotEmpty() } + MESSAGES

    fun color(mode: Int, i: Int, n: Int, t: Float): Int = when (mode) {
        in 0..7 -> Col.ACCENTS[mode]
        8 -> Col.RED
        9 -> hsv(t * 0.25f - i.toFloat() / maxOf(8, n))
        10 -> hsv(i * 0.137f)
        11 -> hsv(0.02f + 0.12f * (0.5f + 0.5f * sin(t * 5 + i)))
        12 -> hsv(0.52f + 0.1f * sin(t * 2 + i * 0.6f), 0.85f)
        else -> if (((t * 2).toInt() + i / 3) % 2 == 0) Col.RED else Col.BLUE
    }
}

class LedStudio : Page("led", "LED Yazı Stüdyosu", "LED") {
    override val full get() = true
    override val fps get() = 40
    override val usesSwipe get() = true
    private var panelUntil = 0L
    private var start = 0L
    private val buttons = listOf("Efekt", "Renk", "Stil", "Hız", "Mesaj")

    private class Glyph(val s: String, val index: Int, val x: Float, val y: Float, val w: Float, val word: Int)

    private var textScale = 1f
    private var left = 0f
    private var areaW = W
    private fun button(i: Int) = Button(4f + i * 127f, 400f, 122f, 76f)
    private fun message(env: Env) = Led.messages(env).let { it[env.getInt("led.mesaj", 0).mod(it.size)] }

    override fun enter(env: Env) { start = env.uptime() }

    private fun change(env: Env, key: String, delta: Int, size: Int) {
        choose(env, key, (env.getInt(key, if (key == "led.hiz") 2 else 0) + delta).mod(size))
        start = env.uptime()
        panelUntil = env.uptime() + 3500
    }

    override fun swipe(dir: Dir, env: Env) = when (dir) {
        Dir.LEFT -> change(env, "led.efekt", 1, Led.EFFECTS.size)
        Dir.RIGHT -> change(env, "led.efekt", -1, Led.EFFECTS.size)
        Dir.UP -> change(env, "led.renk", 1, Led.COLORS.size)
        Dir.DOWN -> change(env, "led.renk", -1, Led.COLORS.size)
    }

    override fun tap(x: Float, y: Float, env: Env) {
        if (env.uptime() >= panelUntil) { panelUntil = env.uptime() + 3500; return }
        when (buttons.indices.firstOrNull { button(it).hit(x - left, y) }) {
            0 -> change(env, "led.efekt", 1, Led.EFFECTS.size)
            1 -> change(env, "led.renk", 1, Led.COLORS.size)
            2 -> change(env, "led.stil", 1, Led.STYLES.size)
            3 -> change(env, "led.hiz", 1, 5)
            4 -> change(env, "led.mesaj", 1, Led.messages(env).size)
            else -> panelUntil = 0
        }
    }

    /** Harfin genişliği: LED stilinde desteklenen harfler 6 nokta, emojiler 8 nokta kaplar. */
    private fun width(p: Painter, s: String, size: Float, dots: Boolean): Float {
        if (!dots) return p.textWidth(s, size, true)
        val dot = size / 9f
        return if (s.length == 1 && PixelFont.glyph(s[0]) != null) dot * 6 else dot * 8
    }

    private fun layout(p: Painter, text: String, size: Float, dots: Boolean, oneLine: Boolean): List<Glyph> {
        val words = if (oneLine) listOf(text) else text.split(' ').filter { it.isNotEmpty() }
        val space = width(p, " ", size, dots)
        val lines = ArrayList<MutableList<Pair<String, Int>>>()
        var used = 0f
        for ((n, word) in words.withIndex()) {
            val parts = graphemes(word)
            val length = parts.sumOf { width(p, it, size, dots).toDouble() }.toFloat()
            if (lines.isEmpty() || used + space + length > areaW - 30) { lines.add(ArrayList()); used = length }
            else { lines.last().add(" " to n); used += space + length }
            parts.forEach { lines.last().add(it to n) }
        }
        val out = ArrayList<Glyph>()
        val lineHeight = size * 1.18f
        var y = vh / 2 - (lines.size - 1) * lineHeight / 2
        for (line in lines) {
            var x = if (oneLine) 0f else left + (areaW - line.sumOf { width(p, it.first, size, dots).toDouble() }.toFloat()) / 2
            for ((s, word) in line) {
                val w = width(p, s, size, dots)
                out.add(Glyph(s, out.size, x + w / 2, y, w, word))
                x += w
            }
            y += lineHeight
        }
        return out
    }

    /** Satırlara bölünmüş yazının ekrana sığdığı en büyük boyut. */
    private fun fitting(p: Painter, text: String, dots: Boolean): List<Glyph> {
        var size = 190f * maxOf(1f, textScale)
        while (true) {
            val g = layout(p, text, size, dots, false)
            val fits = g.all { it.x - it.w / 2 >= left && it.x + it.w / 2 <= left + areaW } &&
                g.all { it.y - size / 2 >= 0 && it.y + size / 2 <= vh - 40 }
            // Boyut ayarı %100'ün altındaysa sığan boyut küçültülür.
            if (fits || size <= 40) return if (textScale < 1f) layout(p, text, size * textScale, dots, false) else g
            size -= 10
        }
    }

    private fun glyph(p: Painter, s: String, x: Float, y: Float, size: Float, color: Int, dots: Boolean) {
        val pattern = if (dots && s.length == 1) PixelFont.glyph(s[0]) else null
        if (pattern == null) { p.text(s, x, y, size, color, bold = true); return }
        val dot = size / 9f
        for (i in pattern.indices) {
            if (pattern[i] == '#') p.circle(x + (i % 5 - 2) * dot, y + (i / 5 - 4) * dot, dot * 0.44f, color)
        }
    }

    override fun draw(p: Painter, env: Env) {
        render(p, env, vw, vh, inset)
        if (env.uptime() < panelUntil) {
            val effect = env.getInt("led.efekt", 0).mod(Led.EFFECTS.size)
            p.rect(left, 0f, areaW, 60f, Col.alpha(Col.BG, 0.8f))
            p.text("${Led.EFFECTS[effect]} · hız ${env.getInt("led.hiz", 2).mod(5) + 1}", left + areaW / 2, 30f, 28f, Col.WHITE)
            for ((i, label) in buttons.withIndex()) {
                val b = button(i)
                Button(left + b.x, b.y, b.w, b.h).draw(p, label, Col.alpha(0xFF3A3A3C.toInt(), 0.92f), size = 26f)
            }
        }
    }

    /** Yazıyı verilen alana efektleriyle çizer; ışık efektleri sayfası da kullanır. */
    fun render(p: Painter, env: Env, width: Float, height: Float, margin: Float) {
        vw = width; vh = height; left = margin; areaW = width - margin
        textScale = env.getInt("led.boyut", 100).coerceIn(30, 200) / 100f
        p.font(env.getInt("led.font", 0))
        val effect = pick(env, "led.efekt", Led.EFFECTS.size)
        val colorMode = pick(env, "led.renk", Led.COLORS.size, 9)
        val dots = env.getInt("led.stil", 1) == 1
        val speed = 0.4f + env.getInt("led.hiz", 2).mod(5) * 0.35f
        val raw = (env.uptime() - start) / 1000f
        val t = raw * speed
        val text = message(env)
        val horizontal = effect == 0 || effect == 1
        var size = if (horizontal) 250f * textScale else 0f
        val glyphs = if (horizontal) layout(p, text, size, dots, true) else fitting(p, text, dots)
        if (!horizontal) size = glyphSize(p, glyphs, dots)
        val total = glyphs.sumOf { it.w.toDouble() }.toFloat()
        val n = glyphs.size
        val words = glyphs.maxOfOrNull { it.word + 1 } ?: 1
        val bottom = (glyphs.maxOfOrNull { it.y } ?: 0f) + size

        for (g in glyphs) {
            val i = g.index
            var x = g.x
            var y = g.y
            var alpha = 1f
            var scale = 1f
            var scaleX = 1f
            var angle = 0f
            var color = Led.color(colorMode, i, n, raw)
            when (effect) {
                0 -> x += vw - (t * 260) % (vw + total)
                1 -> x += -total + (t * 260) % (vw + total)
                2 -> y += vh - (t * 180) % (vh + bottom)
                3 -> y += -bottom + (t * 180) % (vh + bottom)
                // Saniyede en fazla 3 kez yanıp söner (ışığa duyarlılık için güvenli sınır).
                5 -> alpha = if ((raw * minOf(3f, speed * 1.6f)) % 1f < 0.55f) 1f else 0f
                6 -> alpha = 0.12f + 0.88f * (0.5f - 0.5f * kotlin.math.cos(t * 2.2f))
                7 -> y += sin(t * 5 + i * 0.6f) * minOf(40f, size * 0.15f)
                8 -> y -= abs(sin(t * 4 + i * 0.35f)) * 60
                9 -> {
                    val shown = (t * 8).toInt() % (n + 8)
                    alpha = if (i < shown) 1f else 0f
                    if (i == shown - 1 && (raw * 4).toInt() % 2 == 0) p.rect(g.x + g.w / 2 + 4, g.y - size / 2, 10f, size, color)
                }
                10 -> { val k = (t * 0.7f) % 1f; scale = 0.2f + 1.0f * minOf(1f, k * 1.6f); alpha = if (k > 0.85f) (1 - k) / 0.15f else 1f }
                11 -> { val k = (t * 1.2f) % 1f; scale = 1f + 0.22f * (if (k < 0.15f) sin(k / 0.15f * PI.toFloat()) else if (k in 0.25f..0.4f) sin((k - 0.25f) / 0.15f * PI.toFloat()) else 0f) }
                12 -> { val f = (raw * 25).toInt(); x += (noise(f, i) - 0.5f) * 18; y += (noise(i, f) - 0.5f) * 18 }
                13 -> angle = (t * 180 + i * 30) % 360
                14 -> scaleX = kotlin.math.cos(t * 3 + i * 0.4f)
                15 -> alpha = if (noise((raw * 12).toInt() / 2, i / 3) < 0.06f) 0.35f else 1f
                16 -> if (noise((raw * 10).toInt(), i) < 0.18f) {
                    x += (noise(i, (raw * 20).toInt()) - 0.5f) * 50
                    color = if (noise((raw * 20).toInt(), i) < 0.5f) Col.CYAN else Col.PINK
                }
                17 -> { val k = (((t * 1.4f) % (n * 0.12f + 2.5f)) - i * 0.12f).coerceIn(0f, 1f); y = -size + (g.y + size) * (1 - (1 - k) * (1 - k)); alpha = if (k > 0) 1f else 0f }
                18 -> {
                    val k = 0.5f + 0.5f * kotlin.math.cos(t * 1.8f)
                    val apart = k * k * k
                    x += (noise(i, 1) - 0.5f) * vw * apart; y += (noise(i, 2) - 0.5f) * vh * apart; angle = (noise(i, 3) - 0.5f) * 540 * apart
                }
                19 -> angle = sin(t * 3 + i * 0.25f) * 28
                21 -> alpha = if (g.word == (t * 1.6f).toInt() % words) 1f else 0f
            }
            // Neon: aynı harfin soluk, büyük gölgesi.
            if (effect == 15 && alpha > 0) {
                p.save(); p.scale(1.12f, 1.12f, x, y); glyph(p, g.s, x, y, size, Col.alpha(color, 0.22f), dots); p.restore()
            }
            if (alpha <= 0f || x < -g.w - size || x > vw + g.w + size) continue
            p.save()
            if (scale != 1f) p.scale(scale, scale, vw / 2, vh / 2)
            if (scaleX != 1f) p.scale(scaleX, 1f, x, y)
            if (angle != 0f) p.rotate(angle, x, y)
            glyph(p, g.s, x, y, size, Col.alpha(color, alpha), dots)
            p.restore()
        }
        if (effect == 20) {
            val frame = (raw * 8).toInt()
            for (k in 0 until 30) {
                val x = noise(frame + k / 3, k) * vw
                val y = noise(k, frame + k / 3) * vh
                val r = 3 + noise(k, 9) * 9
                p.line(x - r, y, x + r, y, Col.WHITE, 3f)
                p.line(x, y - r, x, y + r, Col.WHITE, 3f)
            }
        }
        p.font(0)
    }

    private fun glyphSize(p: Painter, glyphs: List<Glyph>, dots: Boolean): Float {
        // Düzendeki ilk harfin genişliğinden kullanılan boyutu geri bulur.
        val g = glyphs.firstOrNull() ?: return 100f
        val unit = width(p, g.s, 100f, dots)
        return if (unit > 0) g.w / unit * 100f else 100f
    }
}

/** 24×18 sanal LED panel üzerinde ışık efektleri. */
class LedLights : Page("isiklar", "LED Işık Efektleri", "LED") {
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true
    private var nameUntil = 0L
    private var changedAt = 0L

    private fun pattern(env: Env) = pick(env, "isik.desen", NAMES.size)
    private val studio = LedStudio()
    private fun change(env: Env, d: Int) {
        choose(env, "isik.desen", (pattern(env) + d).mod(NAMES.size))
        nameUntil = env.uptime() + 1800; changedAt = env.uptime()
    }
    override fun enter(env: Env) { nameUntil = env.uptime() + 1800; changedAt = env.uptime() }
    override fun tap(x: Float, y: Float, env: Env) = change(env, 1)
    override fun swipe(dir: Dir, env: Env) = change(env, if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1)
    override fun longPress(x: Float, y: Float, env: Env) {
        env.putInt("isik.desen.mod", if (env.getInt("isik.desen.mod", 0) == 0) 1 else 0)
        nameUntil = env.uptime() + 1800
    }

    override fun draw(p: Painter, env: Env) {
        val kind = pattern(env)
        val t = env.uptime() / 1000f
        val cols = (vw / 26.6f).toInt()
        val rows = (vh / 26.6f).toInt()
        for (row in 0 until rows) for (col in 0 until cols) {
            // Desenler 24×18 için tasarlandı; büyük panelde orantılanır.
            val c = cell(kind, col * COLS / cols, row * ROWS / rows, t)
            p.circle(13.5f + col * 26.6f, 13.5f + row * 26.6f, 11f, if (c == 0) 0xFF111114.toInt() else c)
        }
        if (env.get("isik.yazi", "0") == "1") {
            p.rect(0f, 0f, vw, vh, Col.alpha(Col.BG, 0.6f))
            studio.render(p, env, vw, vh, inset)
        }
        if (env.uptime() < nameUntil) {
            val cx = inset + (vw - inset) / 2
            p.rect(cx - 220, vh / 2 - 40, 440f, 80f, Col.alpha(Col.BG, 0.85f), 30f)
            val auto = if (env.getInt("isik.desen.mod", 0) != 0) " · oto" else ""
            p.text(NAMES[kind] + auto, cx, vh / 2, 34f, Col.WHITE, bold = true)
        }
    }

    companion object {
        const val COLS = 24
        const val ROWS = 18
        val NAMES = listOf(
            "Gökkuşağı", "Kara Şimşek", "Tiyatro ışıkları", "Renk yağmuru", "Ateş", "Plazma", "Kıvılcım", "Halkalar",
            "Spiral", "Dalga", "Polis", "Atan kalp", "Ekolayzer", "Konfeti", "Nefes", "Kar", "Meteor", "Dama", "Radar", "Şimşek",
        )

        /** (col,row) LED'inin t anındaki rengi; 0 = sönük. */
        fun cell(kind: Int, col: Int, row: Int, t: Float): Int {
            val dx = col - (COLS - 1) / 2f
            val dy = row - (ROWS - 1) / 2f
            val d = hypot(dx, dy)
            val a = atan2(dy, dx)
            fun lit(color: Int, v: Float) = if (v <= 0.05f) 0 else Col.alpha(color, v)
            return when (kind) {
                0 -> hsv((col + row) / 30f - t * 0.4f)
                1 -> { val head = (0.5f + 0.5f * sin(t * 2.6f)) * (COLS - 1); lit(Col.RED, if (row in 7..10) 1 - abs(col - head) / 5f else 0f) }
                2 -> if ((col + row + (t * 6).toInt()) % 4 == 0) Col.YELLOW else 0
                3 -> { val head = (t * (6 + noise(col) * 10) + noise(col, 1) * 30) % (ROWS + 10); val k = head - row; lit(hsv(noise(col, 2)), if (k >= 0) 1 - k / 7f else 0f) }
                4 -> {
                    val heat = row / (ROWS - 1f) * 1.5f - noise(col + (t * 3).toInt(), row + (t * 14).toInt()) * 0.8f + 0.15f * sin(col * 0.7f + t * 7)
                    lit(hsv((heat * 0.13f).coerceIn(0f, 0.15f)), heat)
                }
                5 -> hsv(0.5f * (sin(col / 4f + t) + sin(row / 3f - t * 1.3f) + sin(d / 3f + t * 0.7f)) / 3f + t * 0.05f)
                6 -> { val phase = t * 1.5f + noise(col, row) * 7; lit(hsv(noise(col + phase.toInt(), row)), if (noise(row, col + phase.toInt()) < 0.18f) sin((phase % 1f) * PI.toFloat()) else 0f) }
                7 -> lit(hsv(d / 16f - t * 0.3f), 0.5f + 0.5f * sin(d * 1.1f - t * 6))
                8 -> lit(hsv(t * 0.15f), sin(a * 3 + d * 0.7f - t * 5))
                9 -> { val y = ROWS / 2f + sin(col / 3.2f + t * 3) * 6; lit(hsv(col / 30f + t * 0.1f), 1 - abs(row - y) / 2.5f) }
                10 -> { val left = col < COLS / 2; val on = if (left) (t * 2).toInt() % 2 == 0 else (t * 2).toInt() % 2 == 1; if (on) { if (left) Col.RED else Col.BLUE } else 0 }
                11 -> {
                    val beat = 1f + 0.18f * abs(sin(t * 3.2f))
                    val x = dx / (7.5f * beat)
                    val y = -dy / (7f * beat) + 0.1f
                    val q = x * x + y * y - 1
                    if (q * q * q - x * x * y * y * y <= 0) Col.PINK else 0
                }
                12 -> {
                    val h = (3 + (ROWS - 3) * abs(sin(t * (2 + noise(col) * 3) + noise(col, 4) * 6))).toInt()
                    val level = ROWS - row
                    if (level > h) 0 else if (level > 13) Col.RED else if (level > 9) Col.YELLOW else Col.GREEN
                }
                13 -> { val y = (row - (t * 5).toInt()).mod(97); if (noise(col, y) < 0.12f) hsv(noise(y, col)) else 0 }
                14 -> Col.alpha(hsv((t / 7f).toInt() * 0.17f), 0.08f + 0.92f * (0.5f - 0.5f * kotlin.math.cos(t * 1.8f)))
                15 -> { val y = (row - (t * (2 + noise(col) * 2)).toInt()).mod(31); if (noise(col, y) < 0.09f) Col.WHITE else 0 }
                16 -> { val k = (t * 18 - col - row * 1.0f + noise((col - row)) * 40).mod(55f); lit(if (k < 1.5f) Col.WHITE else Col.CYAN, if (noise(col - row, 5) < 0.45f) 1 - k / 10f else 0f) }
                17 -> if ((col / 3 + row / 3 + (t * 2).toInt()) % 2 == 0) hsv(t * 0.1f) else 0
                18 -> { val k = (t * 2.5f - a).mod(2 * PI.toFloat()); lit(Col.GREEN, if (d < 9.5f) maxOf(1 - k / 2.2f, 0.07f) else 0f) }
                else -> {
                    val strike = (t * 1.4f).toInt()
                    val k = (t * 1.4f) % 1f
                    var x = noise(strike) * COLS
                    for (r in 1..row) x += (noise(strike, r) - 0.5f) * 3
                    lit(Col.CYAN, if (abs(col - x) < 0.8f && k < 0.5f) 1 - k * 2 else 0f)
                }
            }
        }
    }
}

class EmojiShow : Page("emoji", "Emoji Gösterisi", "LED") {
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true
    private var infoUntil = 0L
    private var changedAt = 0L

    private fun group(env: Env) = env.getInt("emoji.grup", 0).mod(GROUPS.size)
    private fun anim(env: Env) = pick(env, "emoji.anim", ANIMS.size)
    private fun current(env: Env) = GROUPS[group(env)].second.let { it[env.getInt("emoji.no", 0).mod(it.size)] }
    private fun info(env: Env) { infoUntil = env.uptime() + 1500; changedAt = env.uptime() }
    override fun enter(env: Env) = info(env)

    override fun tap(x: Float, y: Float, env: Env) {
        env.putInt("emoji.no", env.getInt("emoji.no", 0) + 1); changedAt = env.uptime()
    }
    override fun swipe(dir: Dir, env: Env) {
        when (dir) {
            Dir.LEFT -> choose(env, "emoji.anim", (anim(env) + 1) % ANIMS.size)
            Dir.RIGHT -> choose(env, "emoji.anim", (anim(env) - 1).mod(ANIMS.size))
            Dir.UP -> { env.putInt("emoji.grup", (group(env) + 1) % GROUPS.size); env.putInt("emoji.no", 0) }
            Dir.DOWN -> { env.putInt("emoji.grup", (group(env) - 1).mod(GROUPS.size)); env.putInt("emoji.no", 0) }
        }
        info(env)
    }
    override fun longPress(x: Float, y: Float, env: Env) {
        env.put("emoji.oto", if (env.get("emoji.oto", "0") == "1") "0" else "1")
        info(env)
    }

    override fun draw(p: Painter, env: Env) {
        if (env.get("emoji.oto", "0") == "1" && env.uptime() - changedAt > 3000) {
            env.putInt("emoji.no", env.getInt("emoji.no", 0) + 1); changedAt = env.uptime()
        }
        val e = current(env)
        val t = env.uptime() / 1000f
        val cx = inset + (vw - inset) / 2
        val cy = vh / 2
        fun big(x: Float = cx, y: Float = cy, size: Float = 300f) = p.text(e, x, y, size, Col.WHITE)
        when (anim(env)) {
            0 -> big(size = 270f + 60 * sin(t * 2))
            1 -> big(y = cy + 60 - abs(sin(t * 4)) * 150, size = 250f)
            2 -> { p.save(); p.rotate(t * 140 % 360, cx, cy); big(); p.restore() }
            3 -> { p.save(); p.rotate(sin(t * 8) * 22, cx, cy + 120); big(); p.restore() }
            4 -> { val k = (t * 1.2f) % 1f; big(size = 270f + if (k < 0.3f) 90 * sin(k / 0.3f * PI.toFloat()) else 0f) }
            5 -> for (i in 0 until 22) p.text(e, noise(i) * vw, (t * (90 + noise(i, 1) * 160) + noise(i, 2) * 600) % 600 - 60, 40 + noise(i, 3) * 60, Col.WHITE)
            6 -> for (i in 0 until 26) {
                val k = (t * 0.6f + noise(i)) % 1f
                val a = noise(i, 1) * 2 * PI.toFloat()
                p.text(e, cx + kotlin.math.cos(a) * k * 400, cy + sin(a) * k * 320, 20 + k * 90, Col.alpha(Col.WHITE, 1 - k * k))
            }
            7 -> {
                big(size = 170f)
                for (i in 0 until 8) {
                    val a = t * 1.5f + i * PI.toFloat() / 4
                    p.text(e, cx + kotlin.math.cos(a) * 250, cy + sin(a) * 180, 70f, Col.WHITE)
                }
            }
            8 -> { p.save(); p.scale(kotlin.math.cos(t * 2.5f), 1f, cx, cy); big(); p.restore() }
            else -> big()
        }
        if (env.uptime() < infoUntil) {
            val auto = if (env.get("emoji.oto", "0") == "1") " · oto" else ""
            p.rect(70f, 4f, 500f, 54f, Col.alpha(Col.DARK, 0.9f), 27f)
            p.text("${GROUPS[group(env)].first} · ${ANIMS[anim(env)]}$auto", cx, 31f, 28f, Col.WHITE)
        }
    }

    companion object {
        val ANIMS = listOf("Nefes", "Zıpla", "Dön", "Salla", "Kalp atışı", "Yağmur", "Fışkır", "Yörünge", "Çevir", "Sabit")
        private fun list(s: String) = s.split(' ').filter { it.isNotEmpty() }
        val GROUPS: List<Pair<String, List<String>>> = listOf(
            "Yüzler" to list("😀 😂 🤣 😊 😍 🥰 😘 😎 🤩 🥳 😜 🤪 😇 🙂 😉 😋 🤔 🤫 🤭 😴 🥱 😱 😭 😢 😡 🤬 🥶 🥵 🤯 😳 🙄 😬 🤗 🤠 🤡 👻 👽 🤖 💀 😈"),
            "Kalpler" to list("❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 💌 💋 🌹"),
            "Eller" to list("👋 👍 👎 👌 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🖐️ 🖖 👏 🙌 🤲 🙏 💪 ✊ 👊 🤝"),
            "Hayvanlar" to list("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🦆 🦅 🦉 🐺 🐴 🦄 🐝 🦋 🐢 🐍 🐙 🐬 🐳 🦈"),
            "Yiyecek" to list("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🍍 🥝 🍅 🥑 🌽 🍞 🧀 🍳 🍔 🍟 🍕 🌭 🥙 🍝 🍣 🍦 🍩 🍪 🎂 🍫 🍿 ☕ 🍵 🥤"),
            "Doğa" to list("☀️ 🌤️ ⛅ 🌧️ ⛈️ ❄️ ⛄ 🌈 🌙 ⭐ 🌟 ✨ ⚡ 🔥 💧 🌊 🌸 🌺 🌻 🌷 🌲 🌴 🌵 🍀 🍁 🍂 🌍 🪐"),
            "Eğlence" to list("🎉 🎊 🎈 🎁 🏆 🥇 ⚽ 🏀 🏐 🎾 🎱 🎮 🎲 🎯 🎳 🎸 🎹 🥁 🎤 🎧 🎵 🎶 🎬 🎨 🚀 🛸 🚗 🏍️ ✈️ 🚁 ⛵ 💎 👑 💰"),
            "İşaretler" to list("✅ ❌ ❓ ❗ ⚠️ ⛔ 🚫 🔞 ♻️ 💯 🔔 🔕 📢 📞 💬 💭 💤 💢 💥 💫 🚨 🆘 🆗 🔒 🔑 💡 ⏰ ⌛ 🇹🇷"),
        )
    }
}

/** Nokta nokta çizilmiş, iki kareli hareketli resimler. */
class PixelArt : Page("piksel", "Piksel Animasyonlar", "LED") {
    override val fps get() = 8
    override val usesSwipe get() = true
    private fun index(env: Env) = env.getInt("piksel.no", 0).mod(ART.size)
    private fun change(env: Env, d: Int) = env.putInt("piksel.no", (index(env) + d).mod(ART.size))
    override fun tap(x: Float, y: Float, env: Env) = change(env, 1)
    override fun swipe(dir: Dir, env: Env) = change(env, if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1)
    override fun draw(p: Painter, env: Env) {
        val art = ART[index(env)]
        val rows = art.frames[((env.uptime() / 450) % art.frames.size).toInt()].split('/')
        val cell = minOf(W / 11, H / rows.size)
        val left = (W - cell * 11) / 2
        val top = (H - cell * rows.size) / 2
        for ((r, row) in rows.withIndex()) for (c in 0 until 11) {
            val on = row.getOrElse(c) { '.' }
            val color = when (on) { '#' -> art.color; 'o' -> Col.WHITE; else -> 0xFF111114.toInt() }
            p.circle(left + (c + 0.5f) * cell, top + (r + 0.5f) * cell, cell * 0.42f, color)
        }
    }

    class Art(val color: Int, val frames: List<String>)

    companion object {
        val ART = listOf(
            Art(Col.PINK, listOf(
                "..##...##../.####.####./###########/###########/.#########./..#######../...#####.../....###..../.....#.....",
                ".........../..##...##../.####.####./.#########./..#######../...#####.../....###..../.....#...../...........")),
            Art(Col.YELLOW, listOf(
                "...#####.../..#######../.##.###.##./###########/###########/##.#####.##/.##.....##./..#######../...#####...",
                "...#####.../..#######../.##.###..#./######...##/###########/##.......##/.##.....##./..##...##../...#####...")),
            Art(Col.GREEN, listOf(
                "..#.....#../...#...#.../..#######../.##.###.##./###########/#.#######.#/#.#.....#.#/...##.##...",
                "..#.....#../#..#...#..#/#.#######.#/###.###.###/###########/.#########./..#.....#../.#.......#.")),
            Art(Col.CYAN, listOf(
                "...#####.../.#########./.#oo###oo#./##o.###o.##/###########/###########/###########/##.###.####/#...#...#.#",
                "...#####.../.#########./.#oo###oo#./##.o###.o##/###########/###########/###########/####.###.##/.#...#...#.")),
            Art(Col.ORANGE, listOf(
                ".....#...../.....#...../....###..../###########/.#########./..#######../..#######../.###...###./.#.......#.",
                ".....#...../....###..../###########/.#########./..#######../..#######../.###...###./.#.......#./...........")),
            Art(Col.RED, listOf(
                ".....#...../....##...../....###..../...####.#../..######.../.###oo###../.##oooo##../.##oooo##../..######...",
                ".........../.....#...../.....##..../..#.####.../...######../..###oo###./..##oooo##./..##oooo##./...######..")),
            Art(Col.PURPLE, listOf(
                "......#####/......#...#/......#####/......#...#/......#...#/..###.#.###/.####.#####/.####..###./..##.......",
                ".........../......#####/......#...#/......#####/......#...#/..###.#...#/.####.#.###/.####.#####/..##....###")),
        )
    }
}
