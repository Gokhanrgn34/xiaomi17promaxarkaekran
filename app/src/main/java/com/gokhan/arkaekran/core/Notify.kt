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
    private val hangup = Button(180f, 360f, 280f, 110f)
    override fun draw(p: Painter, env: Env) {
        val call = env.call() ?: return
        if (!p.icon("call", W / 2 - 90, 6f, 180f)) {
            p.circle(W / 2, 96f, 88f, Col.DARK)
            p.text(call.name.take(1).uppercase(TR), W / 2, 96f, 90f, env.accent, bold = true)
        }
        p.text(fit(p, call.name, 56f, W - 20, true), W / 2, 240f, 56f, Col.WHITE, bold = true)
        p.text((if (call.ringing) "Arıyor · " else "Görüşme · ") + call.app, W / 2, 305f, 30f, Col.GRAY)
        if (call.ringing) {
            decline.draw(p, "Reddet", Col.RED, Col.WHITE, 38f)
            answer.draw(p, "Yanıtla 🔊", Col.GREEN, Col.BG, 38f)
        } else hangup.draw(p, "Kapat", Col.RED, Col.WHITE, 38f)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        val call = env.call() ?: return
        if (call.ringing) {
            if (answer.hit(x, y)) env.callAction("yanitla") else if (decline.hit(x, y)) env.callAction("reddet")
        } else if (hangup.hit(x, y)) env.callAction("kapat")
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
