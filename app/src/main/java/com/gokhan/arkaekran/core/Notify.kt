package com.gokhan.arkaekran.core

private const val W = Page.W
private const val H = Page.H

/** Liste → ayrıntı → hazır cevaplar veya klavye. */
class NotificationsPage : Page("bildirim", "Bildirimler", "Telefon") {
    private var first = 0
    private var selected: Note? = null
    private var typing = false
    private var text = ""
    private var symbols = false
    private var status = ""
    override val usesSwipe get() = selected == null
    override val fps get() = 2
    override fun enter(env: Env) { first = 0; selected = null; typing = false; status = "" }

    fun show(note: Note) { selected = note; typing = false; status = "" }

    private val back = Button(0f, 0f, 120f, 56f)
    private val replyButton = Button(10f, 400f, 300f, 76f)
    private val clearButton = Button(330f, 400f, 300f, 76f)

    private fun quick(env: Env) = env.get("hizli", "Tamam 👍|Geliyorum|Müsait değilim|Sonra ararım|Teşekkürler 🙏")
        .split('|').map { it.trim() }.filter { it.isNotEmpty() }.take(5)

    private fun quickButton(i: Int) = Button(10f + (i % 3) * 210f, 150f + (i / 3) * 70f, 200f, 60f)

    private fun rows() = if (symbols) listOf("1234567890", "-/:;()&@\"", ".,?!'+*=%")
    else listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç.?")

    private fun keys(): List<Pair<String, Button>> {
        val out = ArrayList<Pair<String, Button>>()
        for ((r, row) in rows().withIndex()) {
            val w = W / 12
            val left = (W - row.length * w) / 2
            for ((i, c) in row.withIndex()) out.add(c.toString() to Button(left + i * w + 2, 158f + r * 80f, w - 4, 74f))
        }
        out.add((if (symbols) "abc" else "123") to Button(2f, 400f, 110f, 76f))
        out.add("boşluk" to Button(118f, 400f, 250f, 76f))
        out.add("⌫" to Button(374f, 400f, 110f, 76f))
        out.add("Gönder" to Button(490f, 400f, 148f, 76f))
        return out
    }

    override fun draw(p: Painter, env: Env) {
        val note = selected
        if (note == null) { drawList(p, env); return }
        back.draw(p, "‹ geri", size = 24f)
        p.text(fit(p, "${note.app} · ${note.title}", 28f, 500f, true), 136f, 28f, 28f, env.accent, Align.LEFT, bold = true)
        if (typing) {
            p.rect(4f, 66f, W - 8, 84f, Col.DARK, 18f)
            var shown = "$text▏"
            while (p.textWidth(shown, 32f) > W - 40) shown = shown.drop(1)
            p.text(shown, 20f, 108f, 32f, Col.WHITE, Align.LEFT)
            for ((label, b) in keys()) {
                val send = label == "Gönder"
                b.draw(p, label, if (send) env.accent else Col.DARK, if (send) Col.BG else Col.WHITE, if (label.length > 1) 24f else 36f)
            }
            return
        }
        val lines = wrap(p, note.text, 30f, W - 40, if (note.canReply) 2 else 8)
        for ((i, line) in lines.withIndex()) p.text(line, 20f, 86f + i * 40f, 30f, Col.WHITE, Align.LEFT)
        if (note.canReply) {
            for ((i, q) in quick(env).withIndex()) quickButton(i).draw(p, fit(p, q, 22f, 184f, true), size = 22f)
            quickButton(quick(env).size).draw(p, "⌨ Yaz", env.accent, Col.BG, 24f)
            if (env.isLocked() && env.getInt("gizle", 1) == 1) p.text("Yanıt için telefonun kilidini aç", W / 2, 330f, 24f, Col.GRAY)
        }
        if (status.isNotEmpty()) p.text(status, W / 2, 365f, 28f, Col.GREEN)
        if (note.canReply) replyButton.draw(p, "Yanıt yaz", env.accent, Col.BG)
        clearButton.draw(p, "Bildirimi kaldır")
    }

    private fun drawList(p: Painter, env: Env) {
        val list = env.notifications()
        if (list == null) {
            p.text("Bildirim erişimi kapalı", W / 2, 200f, 36f, Col.WHITE)
            p.text("Telefondaki uygulamadan izin ver", W / 2, 260f, 28f, Col.GRAY)
            return
        }
        if (list.isEmpty()) { p.text("Bildirim yok", W / 2, H / 2, 40f, Col.GRAY); return }
        first = first.coerceIn(0, maxOf(0, list.size - 1) / 3 * 3)
        for ((i, n) in list.drop(first).take(3).withIndex()) {
            val y = 8f + i * 156f
            p.rect(10f, y, W - 20, 146f, Col.DARK, 28f)
            val icon = p.icon("app:${n.pkg}", 26f, y + 14, 40f)
            p.text(fit(p, n.app, 24f, 380f), if (icon) 78f else 34f, y + 34, 24f, env.accent, Align.LEFT, bold = true)
            p.text(hm(java.util.Calendar.getInstance().apply { timeInMillis = n.time }), W - 34, y + 34, 24f, Col.GRAY, Align.RIGHT)
            p.text(fit(p, n.title, 32f, W - 70, true), 34f, y + 78, 32f, Col.WHITE, Align.LEFT, bold = true)
            p.text(fit(p, n.text, 28f, W - 70), 34f, y + 118, 28f, Col.GRAY, Align.LEFT)
        }
    }

    private fun send(env: Env, message: String) {
        val note = selected ?: return
        if (message.isBlank()) return
        if (env.isLocked() && env.getInt("gizle", 1) == 1) { status = "Önce kilidi aç"; typing = false; return }
        status = if (env.reply(note.key, message)) "Gönderildi ✓" else "Gönderilemedi"
        text = ""; typing = false; env.vibrate(40)
    }

    override fun tap(x: Float, y: Float, env: Env) {
        val note = selected
        if (note == null) {
            val i = ((y - 8) / 156f).toInt()
            if (i in 0..2) env.notifications()?.getOrNull(first + i)?.let { show(it) }
            return
        }
        if (back.hit(x, y)) { if (typing) typing = false else selected = null; return }
        if (typing) {
            val key = keys().firstOrNull { it.second.hit(x, y) }?.first ?: return
            env.vibrate(8)
            when (key) {
                "123", "abc" -> symbols = !symbols
                "boşluk" -> text += " "
                "⌫" -> text = text.dropLast(1)
                "Gönder" -> send(env, text)
                else -> if (text.length < 200) text += key
            }
            return
        }
        if (note.canReply) {
            val q = quick(env)
            val i = (0..q.size).firstOrNull { quickButton(it).hit(x, y) }
            if (i != null) { if (i < q.size) send(env, q[i]) else { typing = true; text = "" }; return }
            if (replyButton.hit(x, y)) { typing = true; text = ""; return }
        }
        if (clearButton.hit(x, y)) { env.dismiss(note.key); selected = null }
    }

    override fun swipe(dir: Dir, env: Env) {
        if (dir == Dir.UP) first += 3 else if (dir == Dir.DOWN) first -= 3
        first = maxOf(0, first)
    }
}

/** Gelen veya süren arama; telefonun ve WhatsApp gibi uygulamaların arama bildiriminden okunur. */
class CallScreen : Page("arama", "Arama", "Telefon") {
    private val answer = Button(340f, 360f, 280f, 110f)
    private val decline = Button(20f, 360f, 280f, 110f)
    private val speaker = Button(30f, 388f, 180f, 82f)
    private val mute = Button(230f, 388f, 180f, 82f)
    private val hangup = Button(430f, 388f, 180f, 82f)
    private var startedAt = 0L
    private var lastKey = ""
    private var lastSeen = 0L
    private var shownAt = 0L

    companion object {
        val VISUALS = listOf("Sade", "Nabız halkaları", "Ses dalgası", "Neon tabela", "Kayıt ışığı", "Aurora")
        const val DEFAULT_TEXT = "Şu an görüşme yapılıyor · Rahatsız etmeyin"
        fun clock(ms: Long): String {
            val s = (ms / 1000).toInt().coerceAtLeast(0)
            return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
        }
    }

    private fun buttonsVisible(env: Env): Boolean {
        val sec = env.getInt("arama.dugme", 3)
        return sec <= 0 || env.uptime() - shownAt < sec * 1000L
    }

    private fun track(call: Call, env: Env) {
        val now = env.uptime()
        if (call.key != lastKey || now - lastSeen > 3000) { lastKey = call.key; startedAt = 0; shownAt = now }
        lastSeen = now
        if (call.ringing) startedAt = 0 else if (startedAt == 0L) { startedAt = now; shownAt = now }
    }

    override val fps get() = 20

    override fun draw(p: Painter, env: Env) {
        val call = env.call() ?: return
        track(call, env)
        val t = env.uptime() / 1000f
        val talking = !call.ringing
        val visual = if (talking) env.getInt("arama.gorsel", 1).coerceIn(0, VISUALS.size - 1) else 1
        val showPhoto = env.getInt(if (talking) "arama.foto.konusma" else "arama.foto.caldir", if (talking) 1 else 0) == 1
        val cx = W / 2
        val cy = if (talking) 124f else 110f
        val accent = if (talking) env.accent else Col.GREEN
        background(p, env, visual, t, cx, cy, accent, talking)

        // Profil resmi (veya baş harf)
        val r = 70f
        p.circle(cx, cy, r + 6, Col.alpha(accent, 0.55f), stroke = 4f)
        if (!(showPhoto && p.icon("call", cx - r, cy - r, r * 2))) {
            p.circle(cx, cy, r, 0xFF26262A.toInt())
            p.text(call.name.firstOrNull { it.isLetterOrDigit() }?.toString()?.uppercase(TR) ?: "?", cx, cy + 2, 76f, accent, bold = true)
        }
        p.text(fit(p, call.name, 50f, W - 40, true), cx, 232f, 50f, Col.WHITE, bold = true)
        val status = if (talking) "Görüşme · ${clock(env.uptime() - startedAt)} · ${call.app}" else "Arıyor · ${call.app}"
        p.text(status, cx, 276f, 28f, Col.GRAY)

        if (talking) {
            if (env.getInt("arama.yazi.goster", 1) == 1) banner(p, env, visual, t, accent)
            val a = if (buttonsVisible(env)) 1f else 0f
            // Düğmeler 3 sn sonra kaybolur; dokununca geri gelir
            val fade = fadeValue(env, a)
            if (fade > 0.01f) {
                p.fade(fade)
                val audio = env.callAudio()
                round(p, speaker, "speaker", "Hoparlör", if (audio.speaker) Col.BLUE else 0xFF2C2C2E.toInt())
                round(p, mute, "mic", "Sessiz", if (audio.muted) Col.ORANGE else 0xFF2C2C2E.toInt(), audio.muted)
                round(p, hangup, "x", "Bitir", Col.RED)
                p.restore()
            }
        } else {
            decline.draw(p, "Reddet", Col.RED, Col.WHITE, 38f)
            answer.draw(p, "Yanıtla 🔊", Col.GREEN, Col.BG, 38f)
        }
    }

    private var fadeNow = 1f
    private fun fadeValue(env: Env, target: Float): Float {
        fadeNow += (target - fadeNow) * 0.25f
        if (kotlin.math.abs(target - fadeNow) < 0.02f) fadeNow = target
        return fadeNow
    }

    private fun round(p: Painter, b: Button, icon: String, label: String, color: Int, on: Boolean = false) {
        p.rect(b.x, b.y, b.w, b.h, color, radius = b.h / 2)
        p.rect(b.x, b.y, b.w, b.h / 2, Col.alpha(Col.WHITE, 0.07f), radius = b.h / 2)
        val ix = b.x + 38
        val iy = b.y + b.h / 2
        val w = Col.WHITE
        when (icon) {
            "speaker" -> {
                p.poly(floatArrayOf(ix - 16, iy - 7, ix - 7, iy - 7, ix + 4, iy - 17, ix + 4, iy + 17, ix - 7, iy + 7, ix - 16, iy + 7), w)
                p.arc(ix + 4, iy, 11f, -45f, 90f, w, 3f)
                p.arc(ix + 4, iy, 19f, -45f, 90f, w, 3f)
            }
            "mic" -> {
                p.rect(ix - 7, iy - 19, 14f, 26f, w, radius = 7f)
                p.arc(ix, iy - 3, 14f, 20f, 140f, w, 3f)
                p.line(ix, iy + 11, ix, iy + 19, w, 3f)
                p.line(ix - 8, iy + 19, ix + 8, iy + 19, w, 3f)
                if (on) p.line(ix - 18, iy - 20, ix + 18, iy + 20, w, 4f)
            }
            else -> {
                p.line(ix - 13, iy - 13, ix + 13, iy + 13, w, 5f)
                p.line(ix + 13, iy - 13, ix - 13, iy + 13, w, 5f)
            }
        }
        p.text(label, b.x + 66, iy, 26f, w, Align.LEFT, bold = true)
    }

    /** "Görüşmede" uyarısı; yazı uygulamadan değiştirilir. */
    private fun banner(p: Painter, env: Env, visual: Int, t: Float, accent: Int) {
        val text = env.get("arama.yazi", DEFAULT_TEXT).ifBlank { return }
        val size = 22f
        val w = minOf(W - 24, p.textWidth(text, size, true) + 80)
        val x = (W - w) / 2
        val y = 304f
        val pulse = 0.5f + 0.5f * kotlin.math.sin(t * 3f)
        when (visual) {
            3 -> { // neon
                for (i in 3 downTo 1) p.rect(x - i * 3, y - i * 3, w + i * 6, 52f + i * 6, Col.alpha(accent, 0.07f + 0.05f * pulse), radius = 30f + i * 3)
                p.rect(x, y, w, 52f, 0xFF0A0A0C.toInt(), radius = 26f)
                p.rect(x, y, w, 52f, Col.alpha(accent, 0.6f + 0.4f * pulse), radius = 26f, stroke = 3f)
                p.text(fit(p, text, size, w - 40, true), W / 2, y + 27, size, accent, bold = true)
            }
            4 -> { // kayıt ışığı
                p.rect(x, y, w, 52f, Col.alpha(Col.RED, 0.22f), radius = 26f)
                p.circle(x + 30, y + 26, 9f, Col.alpha(Col.RED, 0.4f + 0.6f * pulse))
                p.text(fit(p, text, size, w - 80, true), W / 2 + 14, y + 27, size, Col.WHITE, bold = true)
            }
            else -> {
                p.rect(x, y, w, 52f, Col.alpha(Col.WHITE, 0.10f), radius = 26f)
                p.rect(x, y, w, 52f, Col.alpha(accent, 0.45f), radius = 26f, stroke = 2f)
                p.text(fit(p, text, size, w - 40, true), W / 2, y + 27, size, Col.WHITE, bold = true)
            }
        }
    }

    private fun background(p: Painter, env: Env, visual: Int, t: Float, cx: Float, cy: Float, accent: Int, talking: Boolean) {
        when (visual) {
            0 -> {}
            1 -> for (i in 0 until 4) { // nabız halkaları
                val k = ((t * 0.5f + i * 0.25f) % 1f)
                p.circle(cx, cy, 76f + k * 170f, Col.alpha(accent, (1 - k) * 0.5f), stroke = 3f)
            }
            2 -> for (i in 0 until 40) { // ışın gibi ses çubukları
                val a = i * 9f
                val h = 10f + 26f * (0.5f + 0.5f * kotlin.math.sin(t * 5f + i * 0.9f)) * (0.6f + 0.4f * kotlin.math.sin(t * 1.7f + i * 0.3f))
                p.save(); p.rotate(a, cx, cy)
                p.rect(cx + 84, cy - 2, h, 4f, Col.alpha(accent, 0.85f), radius = 2f)
                p.restore()
            }
            3 -> { // neon çerçeve
                val pulse = 0.5f + 0.5f * kotlin.math.sin(t * 2.4f)
                for (i in 2 downTo 0) p.rect(6f + i * 3, 6f + i * 3, W - 12 - i * 6, H - 12 - i * 6, Col.alpha(accent, 0.12f + 0.25f * pulse), radius = 40f, stroke = 3f)
            }
            4 -> { // kenar parıltısı
                val pulse = 0.5f + 0.5f * kotlin.math.sin(t * 3f)
                p.rect(0f, 0f, W, 8f, Col.alpha(Col.RED, 0.25f + 0.5f * pulse))
                p.rect(0f, H - 8f, W, 8f, Col.alpha(Col.RED, 0.25f + 0.5f * pulse))
                p.circle(26f, 30f, 8f, Col.alpha(Col.RED, 0.4f + 0.6f * pulse))
                p.text("CANLI", 46f, 30f, 20f, Col.alpha(Col.RED, 0.9f), Align.LEFT, bold = true)
            }
            5 -> { // aurora
                val colors = intArrayOf(accent, Col.PURPLE, Col.CYAN)
                for ((i, c) in colors.withIndex()) {
                    val x = W / 2 + 200f * kotlin.math.sin(t * 0.4f + i * 2.1f)
                    val y = 170f + 90f * kotlin.math.cos(t * 0.33f + i * 1.7f)
                    for (k in 4 downTo 1) p.circle(x, y, 60f + k * 38f, Col.alpha(c, 0.045f))
                }
            }
        }
    }

    override fun tap(x: Float, y: Float, env: Env) {
        val call = env.call() ?: return
        if (call.ringing) {
            if (answer.hit(x, y)) env.callAction("yanitla") else if (decline.hit(x, y)) env.callAction("reddet")
            return
        }
        // Düğmeler gizliyken ilk dokunuş yalnızca onları geri getirir
        if (!buttonsVisible(env)) { shownAt = env.uptime(); return }
        shownAt = env.uptime()
        when {
            speaker.hit(x, y) -> env.callAction("hoparlor")
            mute.hit(x, y) -> env.callAction("sessiz")
            hangup.hit(x, y) -> env.callAction("kapat")
        }
    }
}

class NavigationPage : Page("navigasyon", "Navigasyon", "Telefon") {
    override val full get() = true
    override val alwaysFull get() = true
    private var move = Button(0f, 0f, 1f, 1f)
    override val fps get() = 2
    override fun draw(p: Painter, env: Env) {
        val x0 = inset + 24
        val w = vw - x0 - 24
        move = Button(x0, vh - 190f, w, 84f)
        val n = env.navigation()
        if (n == null) {
            p.text("Yol tarifi başlatılmadı", x0 + w / 2, 170f, 46f, Col.WHITE)
            p.text("Google Maps'te rota başlatınca", x0 + w / 2, 240f, 30f, Col.GRAY)
            p.text("dönüş bilgisi burada tam ekran görünür", x0 + w / 2, 285f, 30f, Col.GRAY)
        } else {
            val icon = p.icon("nav", x0, 30f, 200f)
            val left = if (icon) x0 + 230 else x0
            val lines = wrap(p, n.title, 72f, vw - left - 24, 2)
            for ((i, line) in lines.withIndex()) p.text(line, left, 90f + i * 84f, 72f, env.accent, Align.LEFT, bold = true)
            for ((i, line) in wrap(p, n.text, 44f, w, 3).withIndex()) p.text(line, x0, 280f + i * 56f, 44f, Col.WHITE, Align.LEFT)
        }
        move.draw(p, "Haritayı arka ekrana taşı", env.accent, Col.BG, 34f)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (move.hit(x, y)) env.action("harita") }
}
