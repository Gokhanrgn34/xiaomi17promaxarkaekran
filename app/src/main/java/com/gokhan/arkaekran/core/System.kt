package com.gokhan.arkaekran.core

private const val W = Page.W
private const val H = Page.H

/** Telefon ayarlarını arka ekrandan yönetir. */
class PhoneControls : Page("kontrolpaneli", "Kontrol Paneli", "Telefon") {
    override val fps get() = 2
    override val usesSwipe get() = true
    private var first = 0

    private fun cell(i: Int) = Button(4f + (i % 3) * 213f, 4f + (i / 3) * 119f, 206f, 112f)

    override fun draw(p: Painter, env: Env) {
        for ((i, item) in ITEMS.drop(first).take(12).withIndex()) {
            val (id, label, symbol) = item
            val on = env.control(id) == true
            val b = cell(i)
            p.rect(b.x, b.y, b.w, b.h, if (on) env.accent else Col.DARK, 28f)
            p.text(symbol, b.x + b.w / 2, b.y + 40, 40f, if (on) Col.BG else Col.WHITE)
            p.text(label, b.x + b.w / 2, b.y + 86, 23f, if (on) Col.BG else Col.WHITE, bold = true)
        }
        if (ITEMS.size > 12) p.text("↕ ${first / 12 + 1}/${(ITEMS.size + 11) / 12}", W - 8, 488f, 20f, Col.GRAY, Align.RIGHT)
    }

    override fun tap(x: Float, y: Float, env: Env) {
        val i = (0 until 12).firstOrNull { cell(it).hit(x, y) } ?: return
        val item = ITEMS.getOrNull(first + i) ?: return
        env.vibrate(25)
        when (item.first) {
            "fener" -> { val on = env.control("fener") != true; env.torch(on) }
            "ses+" -> env.volume(1)
            "ses-" -> env.volume(-1)
            "ayna", "karart", "kilit", "uyu" -> env.action(item.first)
            else -> env.action("ayar:${item.first}")
        }
    }

    override fun swipe(dir: Dir, env: Env) {
        if (dir == Dir.UP || dir == Dir.LEFT) first = (first + 12).coerceAtMost((ITEMS.size - 1) / 12 * 12) else first = maxOf(0, first - 12)
    }

    companion object {
        val ITEMS = listOf(
            Triple("wifi", "Wi-Fi", "📶"), Triple("bt", "Bluetooth", "ᛒ"), Triple("veri", "Mobil veri", "⇅"),
            Triple("ucak", "Uçak modu", "✈"), Triple("rahatsiz", "Rahatsız etme", "🌙"), Triple("sessiz", "Sessiz", "🔕"),
            Triple("fener", "Fener", "🔦"), Triple("konum", "Konum", "📍"), Triple("karanlik", "Karanlık mod", "◐"),
            Triple("dondur", "Oto döndür", "⟳"), Triple("ses-", "Ses −", "🔉"), Triple("ses+", "Ses +", "🔊"),
            Triple("tasarruf", "Pil tasarrufu", "🔋"), Triple("parlak-", "Ön parlaklık −", "🔅"), Triple("parlak+", "Ön parlaklık +", "🔆"),
            Triple("ayna", "Uygulamayı yansıt", "⇄"), Triple("karart", "Ön ekranı karart", "■"), Triple("kilit", "Telefonu kilitle", "🔒"),
            Triple("uyu", "Arka ekranı kapat", "⏻"),
        )
    }
}

class RearBrightness : Page("parlaklik", "Arka Ekran Parlaklığı", "Telefon") {
    private fun value(env: Env) = env.getInt("parlaklik", 100).coerceIn(10, 100)
    private val presets = listOf(10, 30, 60, 100)
    override fun draw(p: Painter, env: Env) {
        val v = value(env)
        p.text("%$v", W / 2, 100f, 120f, Col.WHITE, bold = true)
        p.rect(30f, 210f, W - 60, 90f, Col.DARK, 45f)
        p.rect(30f, 210f, maxOf(90f, (W - 60) * v / 100f), 90f, env.accent, 45f)
        p.text("☀", 76f, 255f, 40f, Col.BG)
        for ((i, preset) in presets.withIndex()) Button(30f + i * 148f, 350f, 136f, 90f).draw(p, "%$preset", size = 32f)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (y in 200f..315f) env.putInt("parlaklik", ((x - 30) / (W - 60) * 100).toInt().coerceIn(10, 100))
        else if (y in 340f..450f) env.putInt("parlaklik", presets[((x - 30) / 148f).toInt().coerceIn(0, 3)])
    }
}

/** Arka ekran için küçük başlatıcı: seçilen uygulama arka ekrana açılır. */
class MiniLauncher : Page("launcher", "Mini Başlatıcı", "Telefon") {
    override val usesSwipe get() = true
    override val fps get() = if (Math.abs(target - shown) > 0.01f) 40 else 2
    /** Kaydırma konumu satır cinsinden; hedefe doğru yumuşakça gider. */
    private var shown = 0f
    private var target = 0
    private var lastAt = 0L

    private fun list(env: Env): List<AppInfo> {
        val favorites = env.get("favori", "").split(',').filter { it.isNotEmpty() }
        return env.apps().sortedBy { favorites.indexOf(it.pkg).let { i -> if (i < 0) 999 else i } }
    }
    private fun cell(i: Int, row: Float = 0f) = Button((i % 5) * 128f + 2, 52f + ((i / 5) - row) * 142f, 124f, 138f)

    override fun draw(p: Painter, env: Env) {
        val apps = list(env)
        val c = cal(env)
        p.text(hm(c), 16f, 24f, 34f, Col.WHITE, Align.LEFT, bold = true)
        p.text("%${env.battery().level}", W - 16, 24f, 30f, Col.WHITE, Align.RIGHT)
        if (apps.isEmpty()) { p.text("Uygulama listesi alınamadı", W / 2, H / 2, 30f, Col.GRAY); return }
        val rows = (apps.size + 4) / 5
        target = target.coerceIn(0, maxOf(0, rows - 3))
        val now = env.uptime()
        val dt = ((now - lastAt) / 1000f).coerceIn(0f, 0.1f)
        lastAt = now
        shown += (target - shown) * minOf(1f, dt * 12)
        p.text("↕", W / 2, 24f, 24f, Col.GRAY)
        p.save()
        p.clip(0f, 50f, W, H - 50f)
        for ((i, app) in apps.withIndex()) {
            if (i / 5 < shown - 1 || i / 5 > shown + 3) continue
            val b = cell(i, shown)
            if (!p.icon("app:${app.pkg}", b.x + 20, b.y + 6, 84f)) {
                p.rect(b.x + 20, b.y + 6, 84f, 84f, Col.ACCENTS[Math.floorMod(app.pkg.hashCode(), 7)], 24f)
                p.text(app.label.take(1), b.x + 62, b.y + 48, 44f, Col.BG, bold = true)
            }
            p.text(fit(p, app.label, 20f, 120f), b.x + 62, b.y + 112, 20f, Col.WHITE)
        }
        p.restore()
    }

    override fun tap(x: Float, y: Float, env: Env) {
        if (y < 50) return
        val apps = list(env)
        val i = apps.indices.firstOrNull { cell(it, shown).hit(x, y) } ?: return
        val app = apps[i]
        env.vibrate(30)
        env.action("uygulama:${app.pkg}")
    }

    override fun swipe(dir: Dir, env: Env) {
        // Yukarı kaydırınca liste yukarı gider (alt satırlar gelir).
        when (dir) {
            Dir.UP, Dir.LEFT -> target += 3
            Dir.DOWN, Dir.RIGHT -> target -= 3
        }
    }
}

/** Instagram, Wi-Fi, IBAN gibi bilgileri karekodla gösterir. */
class QrPage : Page("qr", "QR Kartvizit", "Kartım") {
    private var index = 0

    companion object {
        /** (başlık, karekod içeriği, altta okunur metin) — yalnızca doldurulanlar. */
        fun entries(env: Env): List<Triple<String, String, String>> {
            fun v(k: String) = env.get(k, "").trim()
            fun wifiEscape(s: String) = s.replace(Regex("""([\\;,:"])"""), "\\\\\$1")
            val out = ArrayList<Triple<String, String, String>>()
            v("qr.instagram").removePrefix("@").takeIf { it.isNotEmpty() }?.let { out.add(Triple("Instagram", "https://instagram.com/$it", "@$it")) }
            if (v("qr.wifi.ad").isNotEmpty()) {
                val pass = env.get("qr.wifi.sifre", "")
                val type = if (pass.isEmpty()) "nopass" else "WPA"
                out.add(Triple("Wi-Fi", "WIFI:T:$type;S:${wifiEscape(v("qr.wifi.ad"))};P:${wifiEscape(pass)};;", v("qr.wifi.ad")))
            }
            v("qr.iban").replace(" ", "").uppercase(java.util.Locale.ROOT).takeIf { it.isNotEmpty() }?.let {
                out.add(Triple("IBAN" + v("qr.iban.ad").let { n -> if (n.isEmpty()) "" else " · $n" }, it, it.chunked(4).joinToString(" ")))
            }
            v("qr.whatsapp").filter { it.isDigit() }.takeIf { it.isNotEmpty() }?.let { out.add(Triple("WhatsApp", "https://wa.me/$it", "+$it")) }
            v("qr.ozel").takeIf { it.isNotEmpty() }?.let { out.add(Triple("Bağlantım", it, it)) }
            return out
        }
    }

    override fun draw(p: Painter, env: Env) {
        val list = entries(env)
        if (list.isEmpty()) {
            p.text("Karekod bilgisi yok", W / 2, 200f, 36f, Col.WHITE)
            p.text("Telefondaki “Kartım” bölümünü doldur", W / 2, 260f, 26f, Col.GRAY)
            return
        }
        val (title, content, label) = list[index.mod(list.size)]
        p.text(fit(p, title, 34f, W - 20, true), W / 2, 26f, 34f, env.accent, bold = true)
        val matrix = env.qr(content)
        if (matrix != null) {
            val box = 380f
            val cell = (box - 36) / matrix.size
            val left = (W - box) / 2
            p.rect(left, 52f, box, box, -1, 16f)
            for (r in matrix.indices) for (c in matrix[r].indices) {
                if (matrix[r][c]) p.rect(left + 18 + c * cell, 70 + r * cell, cell + 0.4f, cell + 0.4f, 0xFF000000.toInt())
            }
        }
        p.text(fit(p, label, 28f, W - 20), W / 2, 460f, 28f, Col.WHITE)
        if (list.size > 1) p.text("›", W - 40, 240f, 80f, Col.GRAY)
    }

    override fun tap(x: Float, y: Float, env: Env) { index++ }
}

/** Kaza veya kayıp durumunda kilit açılmadan görülebilen bilgiler. */
class EmergencyPage : Page("acil", "Acil Durum Bilgisi", "Kartım") {
    override fun draw(p: Painter, env: Env) {
        fun v(k: String) = env.get(k, "").trim()
        p.rect(0f, 0f, W, 70f, Col.RED, 24f)
        p.text("✚ ACİL DURUM", W / 2, 35f, 40f, Col.WHITE, bold = true)
        val rows = listOf("Ad" to v("ice.ad"), "Kan grubu" to v("ice.kan"), "Alerji" to v("ice.alerji"), "Not / ilaç" to v("ice.not"),
            "Aranacak" to v("ice.kisi"), "Telefon" to v("ice.tel")).filter { it.second.isNotEmpty() }
        if (rows.isEmpty()) {
            p.text("Bilgi girilmemiş", W / 2, 220f, 36f, Col.WHITE)
            p.text("Telefondaki “Kartım” bölümünden doldur", W / 2, 280f, 26f, Col.GRAY)
            return
        }
        var y = 108f
        for ((k, value) in rows) {
            p.text(k, 16f, y, 26f, Col.GRAY, Align.LEFT)
            val size = if (k == "Kan grubu" || k == "Telefon") 46f else 32f
            for (line in wrap(p, value, size, 440f, 2)) {
                p.text(line, 190f, y, size, Col.WHITE, Align.LEFT, bold = true)
                y += size + 12
            }
            y += 12
        }
    }
}

class AboutPage : Page("hakkinda", "Hakkında", "Kartım") {
    override val fps get() = 30
    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000f
        for (i in 0 until 40) p.circle(noise(i) * W, (noise(i, 1) * H + t * (10 + noise(i, 2) * 30)) % H, 2 + noise(i, 3) * 3, Col.alpha(env.accent, 0.5f))
        p.text("Arka Ekran", W / 2, 150f, 72f, Col.WHITE, bold = true)
        p.text("bu uygulama", W / 2, 245f, 30f, Col.GRAY)
        p.text("Gökhan Ergün", W / 2, 310f, 66f, hsv(t * 0.08f, 0.7f), bold = true)
        p.text("tarafından", W / 2, 375f, 30f, Col.GRAY)
    }
}
