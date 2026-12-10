package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val W = Page.W
private const val H = Page.H

class Dice : Page("zar", "Zar", "Şans") {
    private var values = intArrayOf(3, 5)
    private var rollUntil = 0L
    private var count = 2
    override val fps get() = if (rollUntil > 0) 15 else 1
    private val dots = arrayOf(
        intArrayOf(4), intArrayOf(0, 8), intArrayOf(0, 4, 8), intArrayOf(0, 2, 6, 8),
        intArrayOf(0, 2, 4, 6, 8), intArrayOf(0, 2, 3, 5, 6, 8),
    )
    override fun draw(p: Painter, env: Env) {
        if (rollUntil > 0) {
            values = IntArray(count) { 1 + Random.nextInt(6) }
            if (env.uptime() >= rollUntil) { rollUntil = 0; env.vibrate(60) }
        }
        val size = if (count == 1) 300f else 270f
        for ((i, v) in values.withIndex()) {
            val x = if (count == 1) (W - size) / 2 else 35f + i * 300f
            val y = 60f
            p.rect(x, y, size, size, Col.WHITE, 50f)
            for (d in dots[v - 1]) p.circle(x + size * (0.25f + 0.25f * (d % 3)), y + size * (0.25f + 0.25f * (d / 3)), size / 12, Col.BG)
        }
        p.text("Toplam ${values.sum()}", W / 2, 390f, 44f, env.accent, bold = true)
        p.text("Dokun: at · basılı tut: 1/2 zar", W / 2, 450f, 24f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) { rollUntil = env.uptime() + 700 }
    override fun longPress(x: Float, y: Float, env: Env) { count = 3 - count; values = IntArray(count) { 1 } }
}

class Coin : Page("yazitura", "Yazı Tura", "Şans") {
    private var heads = true
    private var until = 0L
    override val fps get() = if (until > 0) 30 else 1
    override fun draw(p: Painter, env: Env) {
        var squeeze = 1f
        if (until > 0) {
            val left = until - env.uptime()
            if (left <= 0) { until = 0; heads = Random.nextBoolean(); env.vibrate(60) }
            else { squeeze = Math.abs(cos(left / 60.0)).toFloat(); heads = (left / 188) % 2 == 0L }
        }
        val r = 180f * maxOf(0.12f, squeeze)
        p.circle(W / 2, 220f, r, Col.YELLOW)
        p.circle(W / 2, 220f, r * 0.84f, 0xFFB8860B.toInt(), 6f)
        if (squeeze > 0.5f) p.text(if (heads) "YAZI" else "TURA", W / 2, 220f, 80f, Col.BG, bold = true)
        p.text("Atmak için dokun", W / 2, 450f, 30f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (until == 0L) until = env.uptime() + 1200 }
}

/** Dokununca listeden rastgele bir yazı gösteren sayfa. */
class Picker(id: String, title: String, private val head: String, private val items: List<String>) : Page(id, title, "Şans") {
    private var index = -1
    override fun draw(p: Painter, env: Env) {
        p.text(head, W / 2, 50f, 34f, env.accent, bold = true)
        if (index < 0) {
            p.text("Dokun", W / 2, H / 2, 70f, Col.GRAY, bold = true)
            return
        }
        val size = if (items[index].length > 60) 40f else 54f
        val lines = wrap(p, items[index], size, W - 60, 5)
        var y = 260f - (lines.size - 1) * size * 0.62f
        for (l in lines) { p.text(l, W / 2, y, size, Col.WHITE, bold = true); y += size * 1.24f }
    }
    override fun tap(x: Float, y: Float, env: Env) {
        var n = Random.nextInt(items.size)
        if (n == index) n = (n + 1) % items.size
        index = n; env.vibrate(25)
    }
}

class Wheel : Page("cark", "Çarkıfelek", "Şans") {
    private var angle = 0f
    private var speed = 0f
    private var last = 0L
    override val fps get() = if (speed > 0) 60 else 1
    private fun options(env: Env) = env.get("cark.secenek", "Evet,Hayır,Belki,Sonra,Kesinlikle,Asla")
        .split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(12).ifEmpty { listOf("Evet", "Hayır") }
    override fun draw(p: Painter, env: Env) {
        if (speed > 0) {
            val dt = ((env.uptime() - last) / 1000f).coerceAtMost(0.05f)
            last = env.uptime(); angle = (angle + speed * dt) % 360; speed -= 260f * dt
            if (speed <= 0) { speed = 0f; env.vibrate(150) }
        }
        val list = options(env)
        val sweep = 360f / list.size
        val cx = 240f
        val cy = 240f
        for ((i, label) in list.withIndex()) {
            val start = angle + i * sweep
            p.arc(cx, cy, 112f, start, sweep + 0.5f, Col.ACCENTS[(i + i / 7) % 8], 224f)
            val mid = Math.toRadians((start + sweep / 2).toDouble())
            p.text(fit(p, label, 24f, 120f, true), cx + 145 * cos(mid).toFloat(), cy + 145 * sin(mid).toFloat(), 24f, Col.BG, bold = true)
        }
        p.circle(cx, cy, 36f, Col.BG)
        p.poly(floatArrayOf(500f, 240f, 462f, 220f, 462f, 260f), Col.WHITE)
        val chosen = ((360 - angle) % 360 / sweep).toInt().coerceIn(0, list.size - 1)
        p.text(if (speed > 0) "…" else fit(p, list[chosen], 34f, 130f, true), 570f, 240f, 34f, Col.WHITE, bold = true)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (speed == 0f) { speed = 500f + Random.nextFloat() * 500f; last = env.uptime() }
    }
}

class RandomNumber : Page("rastgele", "Rastgele Sayı", "Şans") {
    private val tops = listOf(10, 49, 90, 100, 1000)
    private var top = 3
    private var value = -1
    private val range = Button(170f, 390f, 300f, 74f)
    override fun draw(p: Painter, env: Env) {
        p.text(if (value < 0) "?" else value.toString(), W / 2, 200f, 220f, env.accent, bold = true)
        range.draw(p, "Aralık 1–${tops[top]}")
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (range.hit(x, y)) { top = (top + 1) % tops.size; value = -1 }
        else { value = 1 + Random.nextInt(tops[top]); env.vibrate(25) }
    }
}

class Eyes : Page("gozler", "Meraklı Gözler", "Eğlence") {
    private var lookX = 0f
    private var lookY = 0f
    private var happyUntil = 0L
    override val fps get() = 30
    override val needs get() = setOf(Need.TILT)
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime()
        val tilt = env.tilt()
        val tx = tilt?.let { (it.first * 2.5f).coerceIn(-55f, 55f) } ?: (sin(t / 900.0) * 45).toFloat()
        val ty = tilt?.let { (it.second * 2.5f).coerceIn(-60f, 60f) } ?: (cos(t / 1300.0) * 25).toFloat()
        lookX += (tx - lookX) * 0.2f; lookY += (ty - lookY) * 0.2f
        val blink = t % 3700 < 150
        for (cx in floatArrayOf(180f, 460f)) {
            if (t < happyUntil) p.arc(cx, 240f, 100f, 200f, 140f, env.accent, 36f)
            else if (blink) p.rect(cx - 110, 225f, 220f, 22f, Col.WHITE, 11f)
            else {
                p.circle(cx, 220f, 125f, Col.WHITE)
                p.circle(cx + lookX, 220f + lookY, 62f, env.accent)
                p.circle(cx + lookX, 220f + lookY, 34f, Col.BG)
                p.circle(cx + lookX + 20, 200f + lookY, 12f, -1)
            }
        }
        if (t < happyUntil) p.arc(320f, 330f, 70f, 20f, 140f, Col.WHITE, 16f)
    }
    override fun tap(x: Float, y: Float, env: Env) { happyUntil = env.uptime() + 1800; env.vibrate(40) }
}

class Pet : Page("evcil", "Sanal Evcil", "Eğlence") {
    private val feed = Button(40f, 400f, 260f, 70f)
    private val play = Button(340f, 400f, 260f, 70f)
    private var jumpUntil = 0L
    override val fps get() = 20
    /** Değer, son bakımdan beri geçen her 5 dakikada 1 düşer. */
    private fun level(env: Env, key: String): Int {
        val at = env.get("evcil.$key.an", "").toLongOrNull() ?: return 60
        return (env.getInt("evcil.$key", 60) - (env.now() - at) / 300_000L).toInt().coerceIn(0, 100)
    }
    private fun add(env: Env, key: String, d: Int) {
        env.putInt("evcil.$key", (level(env, key) + d).coerceIn(0, 100)); env.put("evcil.$key.an", env.now().toString())
    }
    override fun draw(p: Painter, env: Env) {
        val food = level(env, "tok")
        val joy = level(env, "nese")
        val t = env.uptime()
        val bob = (sin(t / (if (t < jumpUntil) 80.0 else 400.0)) * (if (t < jumpUntil) 25 else 8)).toFloat()
        val y = 245f + bob
        p.poly(floatArrayOf(220f, y - 70, 245f, y - 150, 295f, y - 100), env.accent)
        p.poly(floatArrayOf(420f, y - 70, 395f, y - 150, 345f, y - 100), env.accent)
        p.circle(320f, y, 120f, env.accent)
        p.circle(278f, y - 25, 18f, Col.BG); p.circle(362f, y - 25, 18f, Col.BG)
        if (food > 30 && joy > 30) p.arc(320f, y + 20, 38f, 20f, 140f, Col.BG, 12f)
        else p.arc(320f, y + 70, 38f, 200f, 140f, Col.BG, 12f)
        p.text("Tokluk %$food", 30f, 40f, 30f, if (food > 30) Col.GREEN else Col.RED, Align.LEFT, bold = true)
        p.text("Neşe %$joy", W - 30, 40f, 30f, if (joy > 30) Col.GREEN else Col.RED, Align.RIGHT, bold = true)
        feed.draw(p, "Besle"); play.draw(p, "Oyna")
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (feed.hit(x, y)) add(env, "tok", 15) else if (play.hit(x, y)) { add(env, "nese", 15); jumpUntil = env.uptime() + 1500 }
        else add(env, "nese", 3)
        env.vibrate(20)
    }
}

/** Dokunulabilir animasyonlu duvar kâğıtları. */
class Matrix : Page("matrix", "Matrix Yağmuru", "Ekran") {
    override val fps get() = 24
    private val chars = "ABCDEFGHJKLMNPRSTUVYZ0123456789"
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime()
        for (col in 0 until 20) {
            val speed = 70 + (col * 37) % 60
            val head = ((t / speed + col * 13) % 28).toInt()
            for (k in 0 until 10) {
                val row = head - k
                if (row !in 0..14) continue
                val ch = chars[((col * 31 + row * 17 + t / 400) % chars.length).toInt()]
                p.text(ch.toString(), 16f + col * 32f, 16f + row * 32f, 30f,
                    if (k == 0) -1 else Col.alpha(Col.GREEN, 1f - k / 10f), bold = true)
            }
        }
    }
}

class Starfield : Page("yildiz", "Yıldız Yolculuğu", "Ekran") {
    override val fps get() = 30
    private val stars = Array(140) { floatArrayOf(Random.nextFloat() * 2 - 1, Random.nextFloat() * 2 - 1, Random.nextFloat()) }
    override fun draw(p: Painter, env: Env) {
        for (s in stars) {
            s[2] -= 0.012f
            if (s[2] <= 0.05f) { s[0] = Random.nextFloat() * 2 - 1; s[1] = Random.nextFloat() * 2 - 1; s[2] = 1f }
            val x = W / 2 + s[0] / s[2] * 200
            val y = H / 2 + s[1] / s[2] * 160
            if (x in 0f..W && y in 0f..H) p.circle(x, y, 1f + (1 - s[2]) * 4, Col.alpha(-1, 1.1f - s[2]))
        }
    }
}

class Fireworks : Page("havai", "Havai Fişek", "Ekran") {
    override val fps get() = 30
    private class Burst(val x: Float, val y: Float, val born: Long, val color: Int)
    private val bursts = ArrayList<Burst>()
    private var nextAuto = 0L
    private fun add(x: Float, y: Float, env: Env) = bursts.add(Burst(x, y, env.uptime(), Col.ACCENTS[Random.nextInt(7)]))
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime()
        if (t > nextAuto) { add(80 + Random.nextFloat() * 480, 60 + Random.nextFloat() * 260, env); nextAuto = t + 700 }
        bursts.removeAll { t - it.born > 1500 }
        for (b in bursts) {
            val a = (t - b.born) / 1500f
            for (i in 0 until 28) {
                val r = (1 - (1 - a) * (1 - a)) * (110 + (i % 3) * 30)
                val ang = i * 2 * PI / 28
                p.circle(b.x + r * cos(ang).toFloat(), b.y + r * sin(ang).toFloat() + 90 * a * a, 5 * (1 - a) + 1, Col.alpha(b.color, 1 - a))
            }
        }
    }
    override fun tap(x: Float, y: Float, env: Env) { add(x, y, env) }
}

class Aquarium : Page("akvaryum", "Akvaryum", "Ekran") {
    override val fps get() = 30
    private var foodX = 0f
    private var foodY = -1f
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000.0
        p.rect(0f, 0f, W, H, 0xFF03294A.toInt(), 40f)
        for (i in 0 until 12) {
            val y = H - ((t * (25 + i * 3) + i * 57) % H).toFloat()
            p.circle(30f + i * 53f, y, 4f + i % 4, Col.alpha(-1, 0.35f), 2f)
        }
        for (i in 0 until 6) {
            val dir = if (i % 2 == 0) 1 else -1
            val raw = ((t * (35 + i * 11) + i * 173) % (W + 200)).toFloat() - 100
            val x = if (dir == 1) raw else W - raw
            var y = 60f + i * 65f + sin(t * 1.5 + i).toFloat() * 20
            if (foodY >= 0 && Math.abs(x - foodX) < 150) y += (foodY - y) * (1 - Math.abs(x - foodX) / 150)
            val c = Col.ACCENTS[i % 7]
            val s = 0.8f + (i % 3) * 0.25f
            p.circle(x, y, 24f * s, c)
            p.circle(x + dir * 18 * s, y, 18f * s, c)
            p.poly(floatArrayOf(x - dir * 18 * s, y, x - dir * 55 * s, y - 24 * s, x - dir * 55 * s, y + 24 * s), c)
            p.circle(x + dir * 24 * s, y - 5 * s, 4f * s, Col.BG)
        }
        if (foodY >= 0) { p.circle(foodX, foodY, 7f, Col.ORANGE); foodY += 1.2f; if (foodY > H) foodY = -1f }
    }
    override fun tap(x: Float, y: Float, env: Env) { foodX = x; foodY = y }
}

class Waves : Page("dalga", "Renk Dalgaları", "Ekran") {
    override val fps get() = 30
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 700.0
        for (layer in 0 until 5) {
            val pts = FloatArray(2 * 33 + 4)
            for (i in 0..32) {
                pts[i * 2] = i * 20f
                pts[i * 2 + 1] = (130 + layer * 65 + sin(i / 5.0 + t + layer) * 38 + sin(i / 2.7 - t * 0.6) * 12).toFloat()
            }
            pts[66] = W; pts[67] = H; pts[68] = 0f; pts[69] = H
            p.poly(pts, Col.alpha(Col.ACCENTS[(layer + 1) % 7], 0.55f))
        }
    }
}

class Breathing : Page("nefes", "Nefes Egzersizi", "Ekran") {
    override val fps get() = 30
    private var start = 0L
    override fun enter(env: Env) { start = env.uptime() }
    override fun draw(p: Painter, env: Env) {
        val t = (env.uptime() - start) % 12_000
        val (text, size) = when {
            t < 4000 -> "Nefes al" to t / 4000f
            t < 8000 -> "Tut" to 1f
            else -> "Nefes ver" to 1 - (t - 8000) / 4000f
        }
        p.circle(W / 2, 220f, 80 + 140 * size, Col.alpha(Col.CYAN, 0.25f))
        p.circle(W / 2, 220f, 60 + 100 * size, Col.alpha(Col.CYAN, 0.6f))
        p.text(text, W / 2, 220f, 46f, Col.WHITE, bold = true)
        p.text("${4 - (t % 4000) / 1000}", W / 2, 455f, 36f, Col.GRAY)
    }
}

class Marquee : Page("tabela", "Kayan Yazı", "Ekran") {
    override val fps get() = 60
    private var color = 0
    override fun draw(p: Painter, env: Env) {
        val s = env.get("tabela.yazi", "Merhaba! 👋").ifBlank { "Merhaba!" }
        val w = p.textWidth(s, 220f, true)
        val x = W - ((env.uptime() * 0.28) % (W + w)).toFloat()
        p.text(s, x, H / 2, 220f, Col.ACCENTS[color], Align.LEFT, bold = true)
    }
    override fun tap(x: Float, y: Float, env: Env) { color = (color + 1) % Col.ACCENTS.size }
}

class NameCard : Page("kart", "İsim Kartı", "Ekran") {
    override fun draw(p: Painter, env: Env) {
        p.rect(10f, 40f, W - 20, 400f, Col.DARK, 44f)
        p.rect(10f, 40f, W - 20, 100f, env.accent, 44f)
        p.text("MERHABA, BEN", W / 2, 90f, 38f, Col.BG, bold = true)
        val name = env.get("kart.ad", "Gökhan")
        p.text(fit(p, name, 96f, W - 60, true), W / 2, 245f, 96f, Col.WHITE, bold = true)
        p.text(fit(p, env.get("kart.alt", "Telefondan düzenle"), 36f, W - 60), W / 2, 355f, 36f, Col.GRAY)
    }
}

class PhotoPage : Page("foto", "Fotoğraf Çerçevesi", "Ekran") {
    private var showClock = true
    override fun draw(p: Painter, env: Env) {
        if (!p.photo(0f, 0f, W, H)) {
            p.text("Fotoğraf seçilmedi", W / 2, 210f, 40f, Col.WHITE)
            p.text("Telefondaki uygulamadan seç", W / 2, 275f, 28f, Col.GRAY)
        } else if (showClock) {
            p.rect(W - 230, H - 110, 215f, 95f, Col.alpha(Col.BG, 0.55f), 28f)
            p.text(hm(cal(env)), W - 122, H - 62, 68f, Col.WHITE, bold = true)
        }
    }
    override fun tap(x: Float, y: Float, env: Env) { showClock = !showClock }
}
