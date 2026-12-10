package com.gokhan.arkaekran.core

private const val W = Page.W
private const val H = Page.H

class BatteryPage : Page("pil", "Pil Durumu", "Telefon") {
    override val fps get() = 10
    override fun draw(p: Painter, env: Env) {
        val b = env.battery()
        val color = if (b.level <= 15) Col.RED else if (b.level <= 35) Col.YELLOW else Col.GREEN
        p.arc(W / 2, 215f, 190f, 0f, 360f, Col.DARK, 34f)
        p.arc(W / 2, 215f, 190f, -90f, 3.6f * b.level, color, 34f)
        if (b.charging) {
            val a = (env.uptime() % 1500) * 360f / 1500
            p.arc(W / 2, 215f, 150f, a, 60f, Col.alpha(color, 0.7f), 8f)
        }
        p.text("%${b.level}", W / 2, 205f, 120f, Col.WHITE, bold = true)
        p.text(if (b.charging) "Şarj oluyor" else "Pilde", W / 2, 295f, 32f, color)
        p.text(String.format(TR, "%.1f °C    %.2f V", b.tempC, b.volt), W / 2, 450f, 34f, Col.GRAY)
    }
}

class SystemPage : Page("sistem", "Sistem Bilgisi", "Telefon") {
    private fun gb(v: Long) = String.format(TR, "%.1f", v / 1e9)
    override fun draw(p: Painter, env: Env) {
        val s = env.stats()
        val rows = listOf(Triple("Bellek (RAM)", s.ramUsed, s.ramTotal), Triple("Depolama", s.diskUsed, s.diskTotal))
        for ((i, r) in rows.withIndex()) {
            val y = 60f + i * 150f
            val frac = if (r.third > 0) r.second.toFloat() / r.third else 0f
            p.text(r.first, 30f, y, 38f, Col.WHITE, Align.LEFT, bold = true)
            p.text("${gb(r.second)} / ${gb(r.third)} GB", 30f, y + 90f, 30f, Col.GRAY, Align.LEFT)
            p.rect(30f, y + 36f, W - 60, 26f, Col.DARK, 13f)
            p.rect(30f, y + 36f, maxOf(26f, (W - 60) * frac), 26f, env.accent, 13f)
        }
        val m = s.uptimeMs / 60_000
        p.text("Açık kalma: ${m / 1440} gün ${m / 60 % 24} sa ${m % 60} dk", W / 2, 420f, 32f, Col.GRAY)
    }
}

class NotificationsPage : Page("bildirim", "Bildirimler", "Telefon") {
    private var first = 0
    override val usesSwipe get() = true
    override fun enter(env: Env) { first = 0 }
    override fun draw(p: Painter, env: Env) {
        val list = env.notifications()
        if (list == null) {
            p.text("Bildirim erişimi kapalı", W / 2, 200f, 36f, Col.WHITE)
            p.text("Telefondaki uygulamadan izin ver", W / 2, 260f, 28f, Col.GRAY)
            return
        }
        if (list.isEmpty()) { p.text("Bildirim yok", W / 2, H / 2, 40f, Col.GRAY); return }
        first = first.coerceIn(0, maxOf(0, list.size - 3))
        for ((i, n) in list.drop(first).take(3).withIndex()) {
            val y = 8f + i * 156f
            p.rect(10f, y, W - 20, 146f, Col.DARK, 28f)
            p.text(fit(p, n.app, 24f, 420f), 34f, y + 28, 24f, env.accent, Align.LEFT, bold = true)
            p.text(hm(java.util.Calendar.getInstance().apply { timeInMillis = n.time }), W - 34, y + 28, 24f, Col.GRAY, Align.RIGHT)
            p.text(fit(p, n.title, 32f, W - 70, true), 34f, y + 70, 32f, Col.WHITE, Align.LEFT, bold = true)
            p.text(wrap(p, n.text, 28f, W - 70, 1).firstOrNull() ?: "", 34f, y + 114, 28f, Col.GRAY, Align.LEFT)
        }
    }
    override fun swipe(dir: Dir, env: Env) {
        if (dir == Dir.UP) first += 3 else if (dir == Dir.DOWN) first -= 3
        first = maxOf(0, first)
    }
}

class MediaPage : Page("muzik", "Müzik Kontrol", "Telefon") {
    override val fps get() = 8
    private val prev = Button(50f, 270f, 150f, 110f)
    private val play = Button(230f, 270f, 180f, 110f)
    private val next = Button(440f, 270f, 150f, 110f)
    private val quieter = Button(50f, 400f, 250f, 70f)
    private val louder = Button(340f, 400f, 250f, 70f)
    private var volume = -1
    override fun enter(env: Env) { volume = env.volume(0) }
    override fun draw(p: Painter, env: Env) {
        val m = env.media()
        p.text(fit(p, m?.title ?: "Çalan parça yok", 52f, W - 40, true), W / 2, 80f, 52f, Col.WHITE, bold = true)
        p.text(fit(p, m?.artist ?: "", 32f, W - 40), W / 2, 140f, 32f, Col.GRAY)
        for (i in 0 until 24) {
            val h = if (m?.playing == true) 10 + ((env.uptime() / 120 * (i + 3) * 7 + i * 31) % 55) else 8
            p.rect(80f + i * 20f, 225f - h, 12f, h.toFloat(), env.accent, 6f)
        }
        prev.draw(p, "◀◀"); next.draw(p, "▶▶")
        play.draw(p, if (m?.playing == true) "❚❚" else "▶", env.accent, Col.BG, 48f)
        quieter.draw(p, "Ses −"); louder.draw(p, "Ses +")
        p.text(if (volume >= 0) "%$volume" else "", W / 2, 435f, 22f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        when {
            prev.hit(x, y) -> env.mediaCommand("prev")
            play.hit(x, y) -> env.mediaCommand("play")
            next.hit(x, y) -> env.mediaCommand("next")
            quieter.hit(x, y) -> volume = env.volume(-1)
            louder.hit(x, y) -> volume = env.volume(1)
        }
    }
}

class CameraPage : Page("kamera", "Selfie Kamera", "Telefon") {
    private val open = Button(150f, 330f, 340f, 100f)
    override fun draw(p: Painter, env: Env) {
        p.circle(W / 2, 150f, 100f, Col.DARK)
        p.circle(W / 2, 150f, 62f, env.accent, 14f)
        p.circle(W / 2, 150f, 24f, Col.WHITE)
        p.text("Ana kamerayla selfie çek", W / 2, 285f, 32f, Col.GRAY)
        open.draw(p, "Kamerayı aç", env.accent, Col.BG, 36f)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (open.hit(x, y)) env.openCamera() }
}
