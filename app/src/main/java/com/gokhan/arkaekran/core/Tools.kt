package com.gokhan.arkaekran.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val W = Page.W
private const val H = Page.H

internal fun clockText(ms: Long, tenths: Boolean): String {
    val s = ms / 1000
    val base = if (s >= 3600) "${s / 3600}:${two((s / 60 % 60).toInt())}:${two((s % 60).toInt())}"
    else "${two((s / 60).toInt())}:${two((s % 60).toInt())}"
    return if (tenths) "$base.${ms % 1000 / 100}" else base
}

class Stopwatch : Page("kronometre", "Kronometre", "Araçlar") {
    private var startedAt = -1L
    private var kept = 0L
    private val laps = ArrayList<Long>()
    private val go = Button(340f, 370f, 260f, 90f)
    private val other = Button(40f, 370f, 260f, 90f)
    override val fps get() = if (startedAt >= 0) 20 else 1
    private fun elapsed(env: Env) = kept + if (startedAt >= 0) env.uptime() - startedAt else 0
    override fun draw(p: Painter, env: Env) {
        p.text(clockText(elapsed(env), true), W / 2, 110f, 130f, Col.WHITE, bold = true)
        for ((i, lap) in laps.takeLast(3).reversed().withIndex()) {
            p.text("Tur ${laps.size - i}   ${clockText(lap, true)}", W / 2, 220f + i * 48f, 34f, Col.GRAY)
        }
        val running = startedAt >= 0
        go.draw(p, if (running) "Durdur" else "Başlat", if (running) Col.RED else Col.GREEN, Col.BG)
        other.draw(p, if (running) "Tur" else "Sıfırla")
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (go.hit(x, y)) {
            if (startedAt >= 0) { kept = elapsed(env); startedAt = -1 } else startedAt = env.uptime()
            env.vibrate(20)
        } else if (other.hit(x, y)) {
            if (startedAt >= 0) laps.add(elapsed(env)) else { kept = 0; laps.clear() }
            env.vibrate(10)
        }
    }
}

class Countdown : Page("sayac", "Geri Sayım", "Araçlar") {
    private var total = 5 * 60_000L
    private var endsAt = -1L
    private var left = total
    private var ringing = false
    private var lastBuzz = 0L
    private val presets = listOf(1, 3, 5, 10, 15, 30)
    private val go = Button(200f, 380f, 240f, 84f)
    override val fps get() = if (endsAt >= 0 || ringing) 5 else 1
    private fun remaining(env: Env) = if (endsAt >= 0) maxOf(0, endsAt - env.uptime()) else left
    override fun background(env: Env) {
        if (endsAt >= 0 && env.uptime() >= endsAt) { endsAt = -1; left = 0; ringing = true }
        if (ringing && env.uptime() - lastBuzz > 1200) { lastBuzz = env.uptime(); env.vibrate(600) }
    }
    override fun draw(p: Painter, env: Env) {
        background(env)
        val r = remaining(env)
        p.arc(W / 2, 170f, 155f, 0f, 360f, Col.DARK, 20f)
        p.arc(W / 2, 170f, 155f, -90f, 360f * r / total, if (ringing) Col.RED else env.accent, 20f)
        p.text(clockText(r + 999, false), W / 2, 170f, 90f, if (ringing) Col.RED else Col.WHITE, bold = true)
        for ((i, m) in presets.withIndex()) Button(14f + i * 103f, 340f - 5f, 96f, 36f).draw(p, "$m dk", size = 22f)
        go.draw(p, if (ringing) "Sustur" else if (endsAt >= 0) "Duraklat" else "Başlat", env.accent, Col.BG)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (go.hit(x, y)) {
            when {
                ringing -> { ringing = false; left = total }
                endsAt >= 0 -> { left = remaining(env); endsAt = -1 }
                else -> { if (left <= 0) left = total; endsAt = env.uptime() + left }
            }
        } else if (y in 325f..375f) {
            val i = (x / 107f).toInt().coerceIn(0, presets.size - 1)
            total = presets[i] * 60_000L; left = total; endsAt = -1; ringing = false
        }
    }
}

class Pomodoro : Page("pomodoro", "Pomodoro", "Araçlar") {
    private var work = true
    private var endsAt = -1L
    private var left = 25 * 60_000L
    private var done = 0
    private val go = Button(340f, 380f, 240f, 84f)
    private val reset = Button(60f, 380f, 240f, 84f)
    override val fps get() = if (endsAt >= 0) 2 else 1
    private fun length() = if (work) 25 * 60_000L else 5 * 60_000L
    override fun background(env: Env) {
        if (endsAt >= 0 && env.uptime() >= endsAt) {
            if (work) done++
            work = !work; left = length(); endsAt = env.uptime() + left; env.vibrate(800)
        }
    }
    override fun draw(p: Painter, env: Env) {
        background(env)
        val r = if (endsAt >= 0) endsAt - env.uptime() else left
        val color = if (work) Col.RED else Col.GREEN
        p.text(if (work) "Çalışma" else "Mola", W / 2, 50f, 44f, color, bold = true)
        p.text(clockText(maxOf(0, r) + 999, false), W / 2, 180f, 160f, Col.WHITE, bold = true)
        p.text("Tamamlanan: $done", W / 2, 300f, 34f, Col.GRAY)
        go.draw(p, if (endsAt >= 0) "Duraklat" else "Başlat", color, Col.BG)
        reset.draw(p, "Sıfırla")
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (go.hit(x, y)) {
            if (endsAt >= 0) { left = maxOf(0, endsAt - env.uptime()); endsAt = -1 } else endsAt = env.uptime() + left
        } else if (reset.hit(x, y)) { work = true; endsAt = -1; left = length(); done = 0 }
    }
}

/** Dokundukça sayan sayaç; zikirmatik ve genel sayaç için ortak. */
class Tally(id: String, title: String, private val goal: Int) : Page(id, title, "Araçlar") {
    private val reset = Button(230f, 410f, 180f, 60f)
    override fun draw(p: Painter, env: Env) {
        val n = env.getInt("$id.n", 0)
        if (goal > 0) {
            p.arc(W / 2, 200f, 180f, 0f, 360f, Col.DARK, 24f)
            p.arc(W / 2, 200f, 180f, -90f, 360f * (n % goal) / goal, env.accent, 24f)
            p.text("Tur: ${n / goal}", W / 2, 295f, 30f, Col.GRAY)
        }
        p.text(n.toString(), W / 2, 195f, if (goal > 0) 120f else 220f, Col.WHITE, bold = true)
        reset.draw(p, "Sıfırla", size = 26f)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (reset.hit(x, y)) { env.vibrate(60); env.putInt("$id.n", 0); return }
        val n = env.getInt("$id.n", 0) + 1
        env.putInt("$id.n", n)
        env.vibrate(if (goal > 0 && n % goal == 0) 400 else 18)
    }
}

class Scoreboard : Page("skor", "Skor Tabelası", "Araçlar") {
    private var a = 0
    private var b = 0
    private val reset = Button(220f, 410f, 200f, 60f)
    override fun draw(p: Painter, env: Env) {
        p.rect(10f, 10f, 300f, 385f, Col.alpha(Col.BLUE, 0.35f), 30f)
        p.rect(330f, 10f, 300f, 385f, Col.alpha(Col.RED, 0.35f), 30f)
        p.text("MAVİ", 160f, 60f, 36f, Col.WHITE, bold = true)
        p.text("KIRMIZI", 480f, 60f, 36f, Col.WHITE, bold = true)
        p.text(a.toString(), 160f, 220f, 180f, Col.WHITE, bold = true)
        p.text(b.toString(), 480f, 220f, 180f, Col.WHITE, bold = true)
        p.text("dokun +1 · basılı tut −1", W / 2, 370f, 22f, Col.GRAY)
        reset.draw(p, "Sıfırla", size = 26f)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (reset.hit(x, y)) { a = 0; b = 0 } else if (y < 395) { if (x < W / 2) a++ else b++; env.vibrate(15) }
    }
    override fun longPress(x: Float, y: Float, env: Env) { if (x < W / 2) a = maxOf(0, a - 1) else b = maxOf(0, b - 1) }
}

class Metronome : Page("metronom", "Metronom", "Araçlar") {
    private var bpm = 100
    private var running = false
    private var beat = 0
    private var next = 0L
    private val down = Button(40f, 370f, 130f, 90f)
    private val go = Button(195f, 370f, 250f, 90f)
    private val up = Button(470f, 370f, 130f, 90f)
    override val fps get() = if (running) 60 else 1
    override fun leave(env: Env) { running = false }
    override fun draw(p: Painter, env: Env) {
        if (running && env.uptime() >= next) {
            beat = (beat + 1) % 4; env.vibrate(if (beat == 0) 60 else 25)
            next = maxOf(next + 60_000L / bpm, env.uptime())
        }
        p.text(bpm.toString(), W / 2, 130f, 160f, Col.WHITE, bold = true)
        p.text("vuruş / dakika", W / 2, 240f, 30f, Col.GRAY)
        for (i in 0..3) p.circle(215f + i * 70f, 305f, 24f, if (running && i == beat) env.accent else Col.DARK)
        down.draw(p, "−5"); up.draw(p, "+5")
        go.draw(p, if (running) "Durdur" else "Başlat", env.accent, Col.BG)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (go.hit(x, y)) { running = !running; beat = 3; next = env.uptime() }
        else if (down.hit(x, y)) bpm = maxOf(30, bpm - 5)
        else if (up.hit(x, y)) bpm = minOf(240, bpm + 5)
    }
}

class TapTempo : Page("tempo", "Tempo Ölçer", "Araçlar") {
    private val taps = ArrayList<Long>()
    override fun draw(p: Painter, env: Env) {
        val bpm = if (taps.size > 1) (60_000L * (taps.size - 1) / maxOf(1L, taps.last() - taps.first())).toString() else "—"
        p.circle(W / 2, 230f, 180f, Col.DARK)
        p.text(bpm, W / 2, 220f, 130f, env.accent, bold = true)
        p.text("BPM", W / 2, 320f, 36f, Col.GRAY)
        p.text("Müziğin ritmine göre dokun", W / 2, 450f, 30f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        val t = env.uptime()
        if (taps.isNotEmpty() && t - taps.last() > 2500) taps.clear()
        taps.add(t); if (taps.size > 9) taps.removeAt(0)
        env.vibrate(10)
    }
}

class Calculator : Page("hesap", "Hesap Makinesi", "Araçlar") {
    private var expr = ""
    private val keys = listOf("C", "⌫", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "00", "0", ",", "=")
    private fun key(i: Int) = Button(8f + (i % 4) * 158f, 112f + (i / 4) * 74f, 150f, 66f)
    override fun draw(p: Painter, env: Env) {
        p.text(fit(p, expr.ifEmpty { "0" }, 68f, W - 40, true), W - 20, 55f, 68f, Col.WHITE, Align.RIGHT, bold = true)
        for ((i, k) in keys.withIndex()) {
            val op = i % 4 == 3
            key(i).draw(p, k, if (op) env.accent else Col.DARK, if (op) Col.BG else Col.WHITE, 36f)
        }
    }
    override fun tap(x: Float, y: Float, env: Env) {
        val i = keys.indices.firstOrNull { key(it).hit(x, y) } ?: return
        env.vibrate(8)
        if (expr == ERROR) expr = ""
        when (val k = keys[i]) {
            "C" -> expr = ""
            "⌫" -> expr = expr.dropLast(1)
            "=" -> expr = format(evaluate(expr))
            else -> if (expr.length < 24) expr += k
        }
    }

    companion object {
        const val ERROR = "Hata"
        fun format(v: Double?): String {
            if (v == null || v.isNaN() || v.isInfinite()) return ERROR
            if (v == Math.rint(v) && abs(v) < 1e15) return v.toLong().toString()
            return String.format(java.util.Locale.US, "%.8f", v).trimEnd('0').trimEnd('.').replace('.', ',')
        }

        /** + − × ÷ işlem önceliğiyle; % sayıyı 100'e böler. */
        fun evaluate(src: String): Double? {
            var pos = 0
            val s = src.replace(',', '.')
            fun number(): Double? {
                var sign = 1.0
                while (pos < s.length && (s[pos] == '−' || s[pos] == '-')) { sign = -sign; pos++ }
                val start = pos
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                var v = s.substring(start, pos).toDoubleOrNull() ?: return null
                while (pos < s.length && s[pos] == '%') { v /= 100; pos++ }
                return sign * v
            }
            fun term(): Double? {
                var v = number() ?: return null
                while (pos < s.length && (s[pos] == '×' || s[pos] == '÷')) {
                    val op = s[pos++]
                    val n = number() ?: return null
                    v = if (op == '×') v * n else v / n
                }
                return v
            }
            var v = term() ?: return null
            while (pos < s.length) {
                val op = s[pos++]
                if (op != '+' && op != '−' && op != '-') return null
                val n = term() ?: return null
                v = if (op == '+') v + n else v - n
            }
            return v
        }
    }
}

class Flashlight : Page("fener", "Fener ve Işık", "Araçlar") {
    override val full get() = true
    private var mode = 0
    private var torch = false
    private var startedAt = 0L
    private val names = listOf("Beyaz", "Sıcak", "Kırmızı", "Polis", "SOS", "Parti")
    private val torchButton = Button(160f, 400f, 320f, 70f)
    override val fps get() = if (mode >= 3) 20 else 1
    override fun enter(env: Env) { startedAt = env.uptime() }
    override fun leave(env: Env) { if (torch) { torch = false; env.torch(false) } }
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() - startedAt
        val color = when (mode) {
            0 -> -1
            1 -> 0xFFFFB46B.toInt()
            2 -> 0xFFFF0000.toInt()
            3 -> if (t / 250 % 2 == 0L) Col.RED else Col.BLUE
            4 -> if (sosOn(t)) -1 else Col.BG
            else -> Col.ACCENTS[(t / 200 % Col.ACCENTS.size).toInt()]
        }
        p.rect(0f, 0f, vw, 385f + (vh - H), color, 40f)
        p.text(names[mode], vw / 2, 350f, 32f, Col.GRAY, bold = true)
        torchButton.draw(p, if (torch) "Flaşı kapat" else "Flaşı aç", if (torch) Col.YELLOW else Col.DARK, if (torch) Col.BG else Col.WHITE)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (torchButton.hit(x, y)) { torch = !torch; env.torch(torch) } else { mode = (mode + 1) % names.size; startedAt = env.uptime() }
    }

    companion object {
        private const val SOS = "10101000111011101110001010100000000"
        fun sosOn(t: Long) = SOS[((t / 200) % SOS.length).toInt()] == '1'
    }
}

class Level : Page("terazi", "Su Terazisi", "Araçlar") {
    override val fps get() = 30
    override val needs get() = setOf(Need.TILT)
    override fun draw(p: Painter, env: Env) {
        val (x, y) = env.tilt() ?: run { p.text("Sensör bekleniyor…", W / 2, H / 2, 32f, Col.GRAY); return }
        val cx = W / 2
        val cy = 220f
        p.circle(cx, cy, 190f, Col.DARK)
        p.circle(cx, cy, 52f, Col.GRAY, 3f)
        p.line(cx - 190, cy, cx + 190, cy, Col.GRAY, 1f)
        p.line(cx, cy - 190, cx, cy + 190, Col.GRAY, 1f)
        var dx = x * 6f
        var dy = y * 6f
        val d = sqrt(dx * dx + dy * dy)
        if (d > 145) { dx *= 145 / d; dy *= 145 / d }
        val flat = abs(x) < 1 && abs(y) < 1
        p.circle(cx + dx, cy + dy, 44f, if (flat) Col.GREEN else env.accent)
        p.text(String.format(TR, "%.1f°   %.1f°", x, y), cx, 445f, 36f, Col.WHITE)
    }
}

class CompassPage : Page("pusula", "Pusula", "Araçlar") {
    override val fps get() = 30
    override val needs get() = setOf(Need.COMPASS)
    override fun draw(p: Painter, env: Env) {
        val h = env.heading() ?: run { p.text("Sensör bekleniyor…", W / 2, H / 2, 32f, Col.GRAY); return }
        val cx = W / 2
        val cy = H / 2
        p.circle(cx, cy, 230f, Col.DARK)
        for (deg in 0 until 360 step 15) {
            val a = Math.toRadians((deg - h).toDouble())
            val s = sin(a).toFloat()
            val c = cos(a).toFloat()
            p.line(cx + 205 * s, cy - 205 * c, cx + 225 * s, cy - 225 * c, Col.GRAY, 3f)
        }
        for ((i, n) in listOf("K", "D", "G", "B").withIndex()) {
            val a = Math.toRadians((i * 90 - h).toDouble())
            p.text(n, cx + 170 * sin(a).toFloat(), cy - 170 * cos(a).toFloat(), 50f, if (i == 0) Col.RED else Col.WHITE, bold = true)
        }
        p.poly(floatArrayOf(cx - 18, 18f, cx + 18, 18f, cx, 55f), env.accent)
        p.text("${h.toInt()}°", cx, cy, 80f, Col.WHITE, bold = true)
    }
}

class Speedometer : Page("hiz", "Hız Göstergesi", "Araçlar") {
    private var max = 0f
    override val fps get() = 4
    override val needs get() = setOf(Need.SPEED)
    override fun draw(p: Painter, env: Env) {
        val v = env.speedKmh()
        if (v != null && v > max) max = v
        p.arc(W / 2, 260f, 215f, 135f, 270f, Col.DARK, 30f)
        p.arc(W / 2, 260f, 215f, 135f, 270f * ((v ?: 0f) / 200f).coerceIn(0f, 1f), env.accent, 30f)
        p.text(v?.toInt()?.toString() ?: "—", W / 2, 245f, 170f, Col.WHITE, bold = true)
        p.text(if (v == null) "GPS aranıyor" else "km/sa", W / 2, 350f, 34f, Col.GRAY)
        p.text("En yüksek: ${max.toInt()}", W / 2, 450f, 32f, Col.GRAY)
    }
    override fun longPress(x: Float, y: Float, env: Env) { max = 0f }
}

class Steps : Page("adim", "Adım Sayar", "Araçlar") {
    override val needs get() = setOf(Need.STEPS)
    override fun draw(p: Painter, env: Env) {
        val total = env.steps() ?: run { p.text("Adım verisi bekleniyor…", W / 2, H / 2, 32f, Col.GRAY); return }
        val day = (env.now() + java.util.TimeZone.getDefault().getOffset(env.now())) / 86_400_000L
        // Sensör yeniden başlatmadan beri sayar; günün ilk okunan değeri taban alınır.
        if (env.get("adim.gun", "") != day.toString() || total < env.getInt("adim.taban", 0)) {
            env.put("adim.gun", day.toString()); env.putInt("adim.taban", total)
        }
        val n = total - env.getInt("adim.taban", total)
        p.arc(W / 2, 230f, 200f, 0f, 360f, Col.DARK, 28f)
        p.arc(W / 2, 230f, 200f, -90f, 360f * (n / 10000f).coerceAtMost(1f), Col.GREEN, 28f)
        p.text(n.toString(), W / 2, 215f, 110f, Col.WHITE, bold = true)
        p.text("adım · hedef 10000", W / 2, 305f, 28f, Col.GRAY)
        p.text(String.format(TR, "≈ %.2f km", n * 0.00072), W / 2, 460f, 30f, Col.GRAY)
    }
}

class LightMeter : Page("isik", "Işık Ölçer", "Araçlar") {
    override val fps get() = 8
    override val needs get() = setOf(Need.LIGHT)
    override fun draw(p: Painter, env: Env) {
        val lux = env.lux()
        p.text(lux?.toInt()?.toString() ?: "—", W / 2, 180f, 170f, env.accent, bold = true)
        p.text("lüks", W / 2, 300f, 40f, Col.GRAY)
        val text = when {
            lux == null -> "Sensör bekleniyor"
            lux < 10 -> "Karanlık"
            lux < 200 -> "Loş"
            lux < 1000 -> "Aydınlık iç mekân"
            lux < 10000 -> "Gün ışığı (gölge)"
            else -> "Doğrudan güneş"
        }
        p.text(text, W / 2, 390f, 40f, Col.WHITE)
    }
}

class Ruler : Page("cetvel", "Cetvel", "Araçlar") {
    // Arka panel 976×596, 2,9 inç: yaklaşık 394 piksel/inç.
    override fun draw(p: Painter, env: Env) {
        val scale = env.get("cetvel.olcek", "1").toFloatOrNull() ?: 1f
        val unitsPerMm = 394f / 25.4f * scale
        var mm = 0
        while (mm * unitsPerMm < W - 20) {
            val x = 10 + mm * unitsPerMm
            val len = if (mm % 10 == 0) 90f else if (mm % 5 == 0) 60f else 36f
            p.line(x, 140f, x, 140f + len, Col.WHITE, 2f)
            if (mm % 10 == 0) p.text((mm / 10).toString(), x + 4, 262f, 34f, env.accent)
            mm++
        }
        p.text("santimetre", W / 2, 320f, 30f, Col.GRAY)
        p.text("Gerçek cetvelle ayarla: dokun (sol −, sağ +)", W / 2, 420f, 24f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        val s = env.get("cetvel.olcek", "1").toFloatOrNull() ?: 1f
        env.put("cetvel.olcek", (s + if (x < W / 2) -0.01f else 0.01f).coerceIn(0.5f, 1.5f).toString())
    }
}

class Tip : Page("bolus", "Hesap Bölüşme", "Araçlar") {
    private var bill = 500
    private var people = 2
    private var tip = 10
    private val rows = listOf(60f, 170f, 280f)
    override fun draw(p: Painter, env: Env) {
        val labels = listOf("Tutar  $bill TL", "Kişi  $people", "Bahşiş  %$tip")
        for ((i, y) in rows.withIndex()) {
            Button(20f, y - 42, 100f, 84f).draw(p, "−", size = 50f)
            Button(520f, y - 42, 100f, 84f).draw(p, "+", size = 50f)
            p.text(labels[i], W / 2, y, 42f, Col.WHITE, bold = true)
        }
        val each = bill * (100 + tip) / 100.0 / people
        p.text("Kişi başı", W / 2, 375f, 28f, Col.GRAY)
        p.text(String.format(TR, "%.2f TL", each), W / 2, 435f, 64f, env.accent, bold = true)
    }
    private fun change(x: Float, y: Float, big: Boolean) {
        val d = if (x < 140) -1 else if (x > 500) 1 else return
        when {
            y < 115 -> bill = maxOf(0, bill + d * if (big) 500 else 50)
            y < 225 -> people = maxOf(1, people + d)
            y < 335 -> tip = (tip + d * 5).coerceIn(0, 50)
        }
    }
    override fun tap(x: Float, y: Float, env: Env) = change(x, y, false)
    override fun longPress(x: Float, y: Float, env: Env) = change(x, y, true)
}
