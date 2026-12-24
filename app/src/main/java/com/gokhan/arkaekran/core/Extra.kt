package com.gokhan.arkaekran.core

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val BLK = -16777216

/** Arka ekranı ön ekran için dokunmatik yüzey yapar: dokun = dokun, sürükle = kaydır. */
class Touchpad : Page("dokunmatik", "Dokunmatik Yüzey", "Araçlar") {
    override val alwaysFull get() = true
    override val full get() = true
    override val usesDrag get() = true
    override val fps get() = 20
    private var accX = 0f
    private var accY = 0f
    private var lastDrag = 0L
    private var dot: Triple<Float, Float, Long>? = null
    private val keys = listOf(
        "Geri" to "KEYCODE_BACK", "Ana" to "KEYCODE_HOME", "Son" to "KEYCODE_APP_SWITCH",
        "Bildirim" to "bildirim", "Ses +" to "KEYCODE_VOLUME_UP", "Ses −" to "KEYCODE_VOLUME_DOWN",
    )

    private fun x0() = inset + 12f
    private fun pw() = vw - inset - 12f - 150f
    private fun ph() = vh - 24f
    private fun btn(i: Int) = Button(vw - 140f, 12f + i * 96f, 130f, 88f)

    override fun draw(p: Painter, env: Env) {
        flush(env)
        val x = x0(); val y = 12f; val w = pw(); val h = ph()
        p.rect(x, y, w, h, 0xFF121214.toInt(), 36f)
        p.rect(x, y, w, h, Col.alpha(env.accent, 0.5f), 36f, stroke = 3f)
        var gx = x + 40
        while (gx < x + w - 20) { var gy = y + 40; while (gy < y + h - 20) { p.circle(gx, gy, 2f, Col.alpha(Col.WHITE, 0.12f)); gy += 40 }; gx += 40 }
        p.text("ÖN EKRAN İÇİN DOKUNMATİK YÜZEY", x + w / 2, y + 36, 22f, Col.GRAY, bold = true)
        p.text("dokun = dokun · sürükle = kaydır · basılı tut = uzun bas", x + w / 2, y + h - 30, 20f, Col.alpha(Col.GRAY, 0.8f))
        dot?.let { (dx, dy, t) ->
            val age = env.uptime() - t
            if (age < 500) { val k = age / 500f; p.circle(dx, dy, 20f + 60f * k, Col.alpha(env.accent, 0.7f * (1 - k)), stroke = 4f); p.circle(dx, dy, 9f, env.accent) }
        }
        for ((i, k) in keys.withIndex()) btn(i).draw(p, k.first, 0xFF2C2C2E.toInt(), Col.WHITE, 28f)
    }

    private fun inPad(x: Float, y: Float) = x in x0()..(x0() + pw()) && y in 12f..(12f + ph())
    private fun fx(x: Float) = ((x - x0()) / pw()).coerceIn(0.01f, 0.99f)
    private fun fy(y: Float) = ((y - 12f) / ph()).coerceIn(0.01f, 0.99f)

    override fun tap(x: Float, y: Float, env: Env) {
        for ((i, k) in keys.withIndex()) if (btn(i).hit(x, y)) { env.vibrate(15); env.action("dokun:tus:" + k.second); return }
        if (inPad(x, y)) {
            dot = Triple(x, y, env.uptime())
            env.action("dokun:tap:${fx(x)},${fy(y)}")
        }
    }

    override fun longPress(x: Float, y: Float, env: Env) {
        if (inPad(x, y)) { dot = Triple(x, y, env.uptime()); env.vibrate(30); env.action("dokun:long:${fx(x)},${fy(y)}") }
    }

    override fun drag(dx: Float, dy: Float, env: Env) {
        accX += dx; accY += dy; lastDrag = env.uptime()
    }

    private fun flush(env: Env) {
        if ((accX != 0f || accY != 0f) && env.uptime() - lastDrag > 90) {
            val ax = (accX / pw()).coerceIn(-0.8f, 0.8f)
            val ay = (accY / ph()).coerceIn(-0.8f, 0.8f)
            if (abs(ax) > 0.01f || abs(ay) > 0.01f)
                env.action("dokun:swipe:${0.5f - ax / 2},${0.5f - ay / 2},${0.5f + ax / 2},${0.5f + ay / 2},160")
            accX = 0f; accY = 0f
        }
    }
}

/** Kamera önünde okumak için kayan yazı: yazıyı uygulamadan düzenlersin. */
class Teleprompter : Page("teleprompter", "Teleprompter", "Araçlar") {
    override val alwaysFull get() = true
    override val full get() = true
    override val usesDrag get() = true
    override val fps get() = 40
    private var pos = 0f
    private var playing = false
    private var last = 0L

    private fun speed(env: Env) = env.getInt("tele.hiz", 5).coerceIn(1, 20)
    private fun size(env: Env) = env.getInt("tele.boyut", 64).coerceIn(30, 140).toFloat()

    override fun draw(p: Painter, env: Env) {
        val now = env.uptime()
        val dt = if (last == 0L) 0f else ((now - last).coerceAtMost(200)) / 1000f
        last = now
        val size = size(env)
        val left = inset + 40f
        val width = vw - left - 40f
        val raw = env.get("tele.metin", "Teleprompter metnini uygulamadan Ayarlar bölümüne yazabilirsin. Ekrana dokunursan kayma durur ya da devam eder.")
        val lines = raw.split('\n').flatMap { if (it.isBlank()) listOf("") else wrap(p, it, size, width, 400) }
        val lh = size * 1.35f
        val total = lines.size * lh
        if (playing) pos += dt * speed(env) * 14f
        if (pos > total + vh * 0.4f) { pos = 0f; playing = false }
        val mirror = env.getInt("tele.ayna", 0) == 1
        p.save()
        if (mirror) p.scale(-1f, 1f, inset + (vw - inset) / 2, vh / 2)
        val markY = vh * 0.4f
        for ((i, l) in lines.withIndex()) {
            val y = markY + i * lh - pos
            if (y < -lh || y > vh + lh) continue
            val near = abs(y - markY) < lh * 0.7f
            p.text(l, inset + (vw - inset) / 2, y, size, if (near) Col.WHITE else Col.alpha(Col.WHITE, 0.55f), bold = near)
        }
        p.restore()
        p.poly(floatArrayOf(inset + 8f, markY - 16f, inset + 8f, markY + 16f, inset + 30f, markY), env.accent)
        p.poly(floatArrayOf(vw - 8f, markY - 16f, vw - 8f, markY + 16f, vw - 30f, markY), env.accent)
        p.rect(inset + 10f, vh - 8f, (vw - inset - 20f) * (pos / (total + 1f)).coerceIn(0f, 1f), 4f, env.accent)
        if (!playing) p.text("▶  dokun: başlat  ·  sürükle: yazıyı kaydır", inset + (vw - inset) / 2, vh - 34f, 22f, Col.GRAY)
        p.text("hız ${speed(env)}", vw - 60f, 24f, 20f, Col.GRAY)
        p.text("− hız", inset + 60f, 24f, 20f, Col.GRAY)
    }

    override fun tap(x: Float, y: Float, env: Env) {
        if (y < 56f && x < inset + 140f) { env.putInt("tele.hiz", (speed(env) - 1).coerceAtLeast(1)); return }
        if (y < 56f && x > vw - 140f) { env.putInt("tele.hiz", (speed(env) + 1).coerceAtMost(20)); return }
        playing = !playing
    }

    override fun longPress(x: Float, y: Float, env: Env) { pos = 0f; playing = false }
    override fun drag(dx: Float, dy: Float, env: Env) { pos = (pos - dy).coerceAtLeast(-vh * 0.3f) }
}

/** Retro masa saati: 5 gösterge türü × 4 renk = 20 görünüm. */
class FlipClock : Page("retrosaat", "Retro Masa Saati", "Saat") {
    override val alwaysFull get() = true
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true

    companion object {
        val STYLES = listOf("Çevirmeli kart", "Solari tabela", "Nixie lambası", "LED gösterge", "VFD floresan")
        private val PAL = listOf(
            listOf("Klasik siyah", "Krem 70'ler", "Mavi gece", "Kırmızı retro"),
            listOf("Havalimanı sarısı", "Beyaz tabela", "Turuncu", "Terminal yeşili"),
            listOf("Turuncu parlama", "Mavi nixie", "Kehribar", "Mor sis"),
            listOf("Kırmızı LED", "Yeşil LED", "Mavi LED", "Sarı LED"),
            listOf("Cam yeşili", "Buz mavisi", "Turuncu VFD", "Pembe VFD"),
        )
        val NAMES: List<String> = STYLES.indices.flatMap { s -> PAL[s].map { "${STYLES[s]} · $it" } }

        // [fon, kart/ışık, rakam/parlak, vurgu]
        private val COL = arrayOf(
            intArrayOf(0xFF0B0B0C.toInt(), 0xFF1D1D1F.toInt(), 0xFFF2F2F2.toInt(), 0xFFFF9F0A.toInt()),
            intArrayOf(0xFF2A1D14.toInt(), 0xFF4A3426.toInt(), 0xFFF6E7C8.toInt(), 0xFFE0A458.toInt()),
            intArrayOf(0xFF050A18.toInt(), 0xFF112347.toInt(), 0xFFDCE9FF.toInt(), 0xFF5AA0FF.toInt()),
            intArrayOf(0xFF140606.toInt(), 0xFF8E1B1B.toInt(), 0xFFFFE9E0.toInt(), 0xFFFF453A.toInt()),
            intArrayOf(0xFF0A0A0A.toInt(), 0xFF202020.toInt(), 0xFFFFD60A.toInt(), 0xFFFFD60A.toInt()),
            intArrayOf(0xFF111111.toInt(), 0xFFEDEDED.toInt(), 0xFF101010.toInt(), 0xFFFFFFFF.toInt()),
            intArrayOf(0xFF140A02.toInt(), 0xFF2A1A0B.toInt(), 0xFFFF9500.toInt(), 0xFFFF9500.toInt()),
            intArrayOf(0xFF020A04.toInt(), 0xFF0D2412.toInt(), 0xFF32D74B.toInt(), 0xFF32D74B.toInt()),
            intArrayOf(0xFF060302.toInt(), 0xFF140C08.toInt(), 0xFFFF8A2A.toInt(), 0xFFFF6A00.toInt()),
            intArrayOf(0xFF020611.toInt(), 0xFF0B1630.toInt(), 0xFF6FB6FF.toInt(), 0xFF3A8DFF.toInt()),
            intArrayOf(0xFF0A0602.toInt(), 0xFF1A1006.toInt(), 0xFFFFC04D.toInt(), 0xFFFFB020.toInt()),
            intArrayOf(0xFF07030D.toInt(), 0xFF140A22.toInt(), 0xFFD28BFF.toInt(), 0xFFB45CFF.toInt()),
            intArrayOf(0xFF080000.toInt(), 0xFF1A0505.toInt(), 0xFFFF2D2D.toInt(), 0xFFFF2D2D.toInt()),
            intArrayOf(0xFF000800.toInt(), 0xFF051405.toInt(), 0xFF3DFF5A.toInt(), 0xFF3DFF5A.toInt()),
            intArrayOf(0xFF000308.toInt(), 0xFF05101F.toInt(), 0xFF3D9BFF.toInt(), 0xFF3D9BFF.toInt()),
            intArrayOf(0xFF080600.toInt(), 0xFF1A1500.toInt(), 0xFFFFD60A.toInt(), 0xFFFFD60A.toInt()),
            intArrayOf(0xFF010806.toInt(), 0xFF062018.toInt(), 0xFF5BFFD0.toInt(), 0xFF38F2B8.toInt()),
            intArrayOf(0xFF02060A.toInt(), 0xFF0A1822.toInt(), 0xFFCFF4FF.toInt(), 0xFF8EE4FF.toInt()),
            intArrayOf(0xFF080400.toInt(), 0xFF1C0E00.toInt(), 0xFFFFA040.toInt(), 0xFFFF8C1A.toInt()),
            intArrayOf(0xFF0A0307.toInt(), 0xFF1F0713.toInt(), 0xFFFF7AC8.toInt(), 0xFFFF4FB0.toInt()),
        )
        private val SEG = arrayOf(
            booleanArrayOf(true, true, true, true, true, true, false), booleanArrayOf(false, true, true, false, false, false, false),
            booleanArrayOf(true, true, false, true, true, false, true), booleanArrayOf(true, true, true, true, false, false, true),
            booleanArrayOf(false, true, true, false, false, true, true), booleanArrayOf(true, false, true, true, false, true, true),
            booleanArrayOf(true, false, true, true, true, true, true), booleanArrayOf(true, true, true, false, false, false, false),
            booleanArrayOf(true, true, true, true, true, true, true), booleanArrayOf(true, true, true, true, false, true, true),
        )
    }

    private fun theme(env: Env) = pick(env, "retro.tema", NAMES.size)
    private var prev = IntArray(4) { -1 }
    private var cur = IntArray(4) { -1 }
    private var changedAt = LongArray(4)
    private var nameUntil = 0L

    private fun change(env: Env, d: Int) { choose(env, "retro.tema", (theme(env) + d).mod(NAMES.size)); nameUntil = env.uptime() + 1500 }
    override fun tap(x: Float, y: Float, env: Env) = change(env, 1)
    override fun swipe(dir: Dir, env: Env) = change(env, if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1)

    override fun draw(p: Painter, env: Env) {
        val th = theme(env)
        val style = th / 4
        val c = COL[th]
        val calendar = cal(env)
        var hour = calendar.get(Calendar.HOUR_OF_DAY)
        if (env.getInt("retro.24", 1) == 0) { hour %= 12; if (hour == 0) hour = 12 }
        val digits = intArrayOf(hour / 10, hour % 10, calendar.get(Calendar.MINUTE) / 10, calendar.get(Calendar.MINUTE) % 10)
        val now = env.uptime()
        for (i in 0 until 4) {
            if (cur[i] == -1) { cur[i] = digits[i]; prev[i] = digits[i] }
            else if (cur[i] != digits[i]) { prev[i] = cur[i]; cur[i] = digits[i]; changedAt[i] = now }
        }
        p.rect(0f, 0f, vw, vh, c[0])
        val left = inset + 14f
        val aw = vw - left - 14f
        val gap = aw * 0.025f
        val colonW = aw * 0.07f
        val cw = (aw - gap * 4 - colonW) / 4f
        val ch = minOf(vh * 0.62f, cw * 1.45f)
        val top = vh / 2 - ch / 2 - 28f
        fun cellX(i: Int) = left + (if (i < 2) i * (cw + gap) else 2 * (cw + gap) + colonW + gap + (i - 2) * (cw + gap))
        for (i in 0 until 4) cell(p, style, c, cellX(i), top, cw, ch, i, now)
        // iki nokta
        val colonX = left + 2 * (cw + gap) + colonW / 2 - gap / 2
        val blink = (calendar.get(Calendar.SECOND) % 2 == 0) || style == 0 || style == 1
        for (k in intArrayOf(-1, 1)) {
            val dy = top + ch / 2 + k * ch * 0.17f
            val r = cw * 0.075f
            if (style >= 2) for (g in 3 downTo 1) p.circle(colonX, dy, r + g * 3f, Col.alpha(c[3], 0.06f))
            p.circle(colonX, dy, r, if (blink) (if (style == 0 || style == 1) c[2] else c[2]) else Col.alpha(c[2], 0.15f))
        }
        val sec = calendar.get(Calendar.SECOND)
        val info = dateLine(calendar) + if (env.getInt("retro.sn", 1) == 1) "   ·   ${two(sec)}" else ""
        p.text(info.uppercase(TR), left + aw / 2, top + ch + 44f, 28f, Col.alpha(c[3], 0.95f), bold = true)
        if (env.getInt("retro.sn", 1) == 1) {
            p.rect(left + aw * 0.2f, top + ch + 70f, aw * 0.6f, 5f, Col.alpha(c[3], 0.18f), 3f)
            p.rect(left + aw * 0.2f, top + ch + 70f, aw * 0.6f * (sec + 1) / 60f, 5f, c[3], 3f)
        }
        if (now < nameUntil) {
            val s = NAMES[th]
            val w = p.textWidth(s, 26f, true) + 40f
            p.rect(left + aw / 2 - w / 2, 14f, w, 44f, 0xCC000000.toInt(), 22f)
            p.text(s, left + aw / 2, 37f, 26f, Col.WHITE, bold = true)
        }
    }

    private fun cell(p: Painter, style: Int, c: IntArray, x: Float, y: Float, w: Float, h: Float, i: Int, now: Long) {
        val t = ((now - changedAt[i]) / 480f).coerceIn(0f, 1f)
        val animating = t < 1f && prev[i] != cur[i]
        when (style) {
            0, 1 -> flipCell(p, style, c, x, y, w, h, i, t, animating)
            2 -> nixie(p, c, x, y, w, h, i, t, animating)
            else -> segCell(p, style == 4, c, x, y, w, h, i, t, animating)
        }
    }

    private fun flipCell(p: Painter, style: Int, c: IntArray, x: Float, y: Float, w: Float, h: Float, i: Int, t: Float, animating: Boolean) {
        val r = if (style == 0) w * 0.09f else w * 0.04f
        val half = h / 2
        val mid = y + half
        val fs = h * (if (style == 0) 0.9f else 0.8f)
        fun digitAt(d: Int) = p.text(d.toString(), x + w / 2, mid + fs * 0.03f, fs, c[2], bold = true)
        fun top(d: Int, sy: Float) {
            p.save(); p.scale(1f, sy, x, mid); p.clip(x, y, w, half)
            p.rect(x, y, w, h, c[1], r); digitAt(d)
            p.rect(x, y, w, half, Col.alpha(Col.WHITE, 0.04f))
            p.restore()
        }
        fun bottom(d: Int, sy: Float) {
            p.save(); p.scale(1f, sy, x, mid); p.clip(x, mid, w, half)
            p.rect(x, y, w, h, Col.alpha(c[1], 1f), r); digitAt(d)
            p.rect(x, mid, w, half, Col.alpha(BLK, 0.18f))
            p.restore()
        }
        // gölge
        p.rect(x + 3, y + 6, w, h, Col.alpha(BLK, 0.5f), r)
        if (!animating) { top(cur[i], 1f); bottom(cur[i], 1f) }
        else {
            top(cur[i], 1f)
            bottom(prev[i], 1f)
            if (t < 0.5f) top(prev[i], 1f - t * 2f) else bottom(cur[i], (t - 0.5f) * 2f)
        }
        // menteşe çizgisi ve vidalar
        p.rect(x, mid - 2f, w, 4f, c[0])
        if (style == 1) { p.circle(x + 14, mid, 4f, Col.alpha(c[2], 0.5f)); p.circle(x + w - 14, mid, 4f, Col.alpha(c[2], 0.5f)) }
        else { p.rect(x + 2, mid - 12f, 7f, 24f, Col.alpha(c[0], 1f), 3f); p.rect(x + w - 9, mid - 12f, 7f, 24f, c[0], 3f) }
        p.rect(x, y, w, h, Col.alpha(Col.WHITE, 0.06f), r, stroke = 2f)
    }

    private fun nixie(p: Painter, c: IntArray, x: Float, y: Float, w: Float, h: Float, i: Int, t: Float, animating: Boolean) {
        p.rect(x, y, w, h, c[1], w * 0.42f)
        p.rect(x, y, w, h, Col.alpha(c[3], 0.35f), w * 0.42f, stroke = 3f)
        p.rect(x + w * 0.08f, y + h * 0.04f, w * 0.14f, h * 0.9f, Col.alpha(Col.WHITE, 0.05f), w * 0.07f)
        // ince tel kafes
        var gy = y + h * 0.12f
        while (gy < y + h * 0.9f) { p.line(x + w * 0.1f, gy, x + w * 0.9f, gy, Col.alpha(c[3], 0.07f), 1.5f); gy += h * 0.06f }
        // eski rakamlar da yüzeyde silik durur (soğuk katot katmanları)
        for (g in 0..9) if (g != cur[i]) p.text(g.toString(), x + w / 2, y + h * 0.54f, h * 0.62f, Col.alpha(c[3], 0.035f), bold = true)
        val fs = h * 0.62f
        val glowA = 0.85f + 0.15f * sin(t * 20f)
        if (animating && prev[i] != cur[i] && t < 0.5f) {
            p.text(prev[i].toString(), x + w / 2, y + h * 0.54f, fs, Col.alpha(c[2], 1f - t * 2f), bold = true)
        }
        val a = if (animating && t < 0.5f) t * 2f else 1f
        for (g in 3 downTo 1) p.text(cur[i].toString(), x + w / 2, y + h * 0.54f, fs + g * 5f, Col.alpha(c[3], 0.07f * a * glowA), bold = true)
        p.text(cur[i].toString(), x + w / 2, y + h * 0.54f, fs, Col.alpha(c[2], a), bold = true)
        p.rect(x + w * 0.3f, y + h * 0.93f, w * 0.4f, h * 0.05f, Col.alpha(c[3], 0.5f), 4f)
    }

    private fun segCell(p: Painter, vfd: Boolean, c: IntArray, x: Float, y: Float, w: Float, h: Float, i: Int, t: Float, animating: Boolean) {
        p.rect(x, y, w, h, c[1], w * 0.08f)
        p.rect(x, y, w, h, Col.alpha(c[3], 0.2f), w * 0.08f, stroke = 2f)
        val pad = w * 0.16f
        val sx = x + pad; val sy = y + h * 0.1f
        val sw = w - pad * 2; val sh = h * 0.8f
        val th = if (vfd) sw * 0.1f else sw * 0.15f
        fun seg(k: Int, on: Boolean, alpha: Float) {
            val col = if (on) Col.alpha(c[2], alpha) else Col.alpha(c[3], if (vfd) 0.05f else 0.09f)
            val half = sh / 2
            val pts = when (k) {
                0 -> hex(sx + th * 0.6f, sy, sw - th * 1.2f, th, true)
                3 -> hex(sx + th * 0.6f, sy + sh - th, sw - th * 1.2f, th, true)
                6 -> hex(sx + th * 0.6f, sy + half - th / 2, sw - th * 1.2f, th, true)
                1 -> hex(sx + sw - th, sy + th * 0.6f, th, half - th * 1.2f, false)
                2 -> hex(sx + sw - th, sy + half + th * 0.6f, th, half - th * 1.2f, false)
                4 -> hex(sx, sy + half + th * 0.6f, th, half - th * 1.2f, false)
                else -> hex(sx, sy + th * 0.6f, th, half - th * 1.2f, false)
            }
            if (on) for (g in 2 downTo 1) p.poly(grow(pts, g * (if (vfd) 3f else 2.5f)), Col.alpha(c[3], 0.07f * alpha))
            p.poly(pts, col)
        }
        val f = if (animating) (if (t < 0.5f) 1f - t * 2f else (t - 0.5f) * 2f) else 1f
        val d = if (animating && t < 0.5f) prev[i] else cur[i]
        for (k in 0 until 7) seg(k, SEG[d.coerceIn(0, 9)][k], f.coerceIn(0.1f, 1f))
        if (vfd) { // floresan ızgarası
            var gx = x + 4f
            while (gx < x + w - 4f) { p.line(gx, y + 4f, gx, y + h - 4f, Col.alpha(BLK, 0.28f), 1f); gx += 5f }
        }
    }

    private fun hex(x: Float, y: Float, w: Float, h: Float, horizontal: Boolean): FloatArray =
        if (horizontal) floatArrayOf(x, y + h / 2, x + h / 2, y, x + w - h / 2, y, x + w, y + h / 2, x + w - h / 2, y + h, x + h / 2, y + h)
        else floatArrayOf(x + w / 2, y, x + w, y + w / 2, x + w, y + h - w / 2, x + w / 2, y + h, x, y + h - w / 2, x, y + w / 2)

    private fun grow(pts: FloatArray, d: Float): FloatArray {
        var cx = 0f; var cy = 0f
        for (i in pts.indices step 2) { cx += pts[i]; cy += pts[i + 1] }
        cx /= pts.size / 2; cy /= pts.size / 2
        val out = FloatArray(pts.size)
        for (i in pts.indices step 2) {
            val dx = pts[i] - cx; val dy = pts[i + 1] - cy
            val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            out[i] = pts[i] + dx / l * d; out[i + 1] = pts[i + 1] + dy / l * d
        }
        return out
    }
}

/** Arabanın yerini tek dokunuşla kaydeder; dönüşte yön oku ve metre cinsinden mesafe gösterir. */
class ParkPage : Page("park", "Araç Konumu", "Araçlar") {
    override val needs get() = setOf(Need.COMPASS, Need.LOCATION)
    override val fps get() = 10
    private val save = Button(60f, 330f, 520f, 110f)
    private val again = Button(20f, 392f, 290f, 76f)
    private val clear = Button(330f, 392f, 290f, 76f)
    private var msg = ""
    private var msgUntil = 0L

    private fun lat(env: Env) = env.get("park.lat", "").toDoubleOrNull()
    private fun lon(env: Env) = env.get("park.lon", "").toDoubleOrNull()

    private fun distance(a1: Double, o1: Double, a2: Double, o2: Double): Double {
        val r = 6371000.0
        val p1 = Math.toRadians(a1); val p2 = Math.toRadians(a2)
        val dp = p2 - p1; val dl = Math.toRadians(o2 - o1)
        val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * r * atan2(sqrt(h), sqrt(1 - h))
    }

    private fun bearing(a1: Double, o1: Double, a2: Double, o2: Double): Double {
        val p1 = Math.toRadians(a1); val p2 = Math.toRadians(a2); val dl = Math.toRadians(o2 - o1)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    private fun fmt(m: Double) = if (m < 1000) "${m.toInt()} m" else "%.1f km".format(TR, m / 1000)

    override fun draw(p: Painter, env: Env) {
        val la = lat(env); val lo = lon(env)
        val here = env.location()
        if (env.uptime() < msgUntil) p.text(msg, W / 2, 24f, 26f, Col.YELLOW, bold = true)
        if (la == null || lo == null) {
            p.circle(W / 2, 130f, 90f, Col.alpha(env.accent, 0.18f)); p.circle(W / 2, 130f, 90f, env.accent, stroke = 6f)
            p.text("P", W / 2, 134f, 120f, env.accent, bold = true)
            p.text("Arabanın yeri kayıtlı değil", W / 2, 258f, 34f, Col.WHITE, bold = true)
            p.text(if (here == null) "Konum aranıyor…" else "Konum hazır (±${here.acc.toInt()} m)", W / 2, 300f, 26f, Col.GRAY)
            save.draw(p, "ARABAYI BURAYA KAYDET", env.accent, Col.BG, 36f)
            return
        }
        val saved = env.get("park.zaman", "0").toLongOrNull() ?: 0L
        val ago = ((env.now() - saved) / 60000).toInt()
        val agoText = if (ago < 1) "az önce" else if (ago < 60) "$ago dk önce" else "${ago / 60} sa ${ago % 60} dk önce"
        p.text("Kaydedildi: $agoText", W / 2, 24f, 24f, Col.GRAY)
        val cx = 190f; val cy = 190f
        p.circle(cx, cy, 130f, Col.DARK); p.circle(cx, cy, 130f, Col.alpha(env.accent, 0.4f), stroke = 4f)
        val h = env.heading()
        if (here != null && h != null) {
            val d = distance(here.lat, here.lon, la, lo)
            val ang = Math.toRadians(bearing(here.lat, here.lon, la, lo) - h)
            p.save(); p.rotate(Math.toDegrees(ang).toFloat(), cx, cy)
            val col = if (d < 15) Col.GREEN else env.accent
            p.poly(floatArrayOf(cx, cy - 105f, cx + 52f, cy + 62f, cx, cy + 30f, cx - 52f, cy + 62f), col)
            p.restore()
            p.text(if (d < 15) "BURADA!" else fmt(d), 430f, 150f, if (d < 15) 56f else 76f, Col.WHITE, bold = true)
            p.text("araca mesafe", 430f, 215f, 26f, Col.GRAY)
            p.text("konum ±${here.acc.toInt()} m", 430f, 255f, 22f, Col.alpha(Col.GRAY, 0.8f))
        } else {
            p.text(if (h == null) "Pusula bekleniyor…" else "Konum aranıyor…", 430f, 170f, 30f, Col.GRAY)
        }
        again.draw(p, "Yeni konum kaydet", Col.alpha(Col.WHITE, 0.14f), Col.WHITE, 26f)
        clear.draw(p, "Kaydı sil", Col.alpha(Col.RED, 0.8f), Col.WHITE, 26f)
    }

    private fun place(env: Env) {
        val here = env.location()
        if (here == null) { msg = "Konum henüz alınamadı"; msgUntil = env.uptime() + 2500; return }
        env.put("park.lat", here.lat.toString()); env.put("park.lon", here.lon.toString()); env.put("park.zaman", env.now().toString())
        env.vibrate(60)
        msg = "Kaydedildi ✓"; msgUntil = env.uptime() + 2000
    }

    override fun tap(x: Float, y: Float, env: Env) {
        if (lat(env) == null) { if (save.hit(x, y)) place(env); return }
        if (again.hit(x, y)) place(env)
        else if (clear.hit(x, y)) { env.put("park.lat", ""); env.put("park.lon", ""); env.vibrate(20) }
    }
}
