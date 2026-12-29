/* Telefon olmadan çekirdeği sınar: her sayfayı çizer, dokunur ve önizleme resmi üretir. */
import com.gokhan.arkaekran.core.*
import java.awt.*
import java.awt.geom.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

class AwtPainter(private var g: Graphics2D) : Painter {
    private val stack = ArrayList<Graphics2D>()
    override fun save() { stack.add(g); g = g.create() as Graphics2D }
    override fun restore() { g.dispose(); g = stack.removeAt(stack.size - 1) }
    override fun translate(dx: Float, dy: Float) = g.translate(dx.toDouble(), dy.toDouble())
    override fun scale(sx: Float, sy: Float, px: Float, py: Float) {
        g.translate(px.toDouble(), py.toDouble()); g.scale(if (sx == 0f) 0.001 else sx.toDouble(), if (sy == 0f) 0.001 else sy.toDouble()); g.translate(-px.toDouble(), -py.toDouble())
    }
    override fun rotate(degrees: Float, px: Float, py: Float) = g.rotate(Math.toRadians(degrees.toDouble()), px.toDouble(), py.toDouble())
    override fun clip(x: Float, y: Float, w: Float, h: Float) { g.clip(Rectangle2D.Float(x, y, w, h)) }
    override fun fade(alpha: Float) { save(); g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha.coerceIn(0f, 1f)) }
    private var style = 0
    override fun font(style: Int) { this.style = style }
    override fun media(key: String, x: Float, y: Float, w: Float, h: Float, crop: Boolean): Boolean {
        val n = key.substringAfter(':').toInt()
        if (key.startsWith("art:")) {
            val im = ImageIO.read(File("app/src/main/assets/muzik/m%02d.jpg".format(n)))
            val sc = maxOf(w / im.width, h / im.height)
            val sw = (w / sc).toInt(); val sh = (h / sc).toInt()
            val o = g.clip; g.clip(Rectangle2D.Float(x, y, w, h))
            g.drawImage(im, x.toInt(), y.toInt(), (x + w).toInt(), (y + h).toInt(), (im.width - sw) / 2, (im.height - sh) / 2, (im.width + sw) / 2, (im.height + sh) / 2, null)
            g.clip = o
            return true
        }
        c(hsv(n * 0.17f, 0.6f, 0.7f)); g.fill(Rectangle2D.Float(x, y, w, h))
        c(hsv(n * 0.17f + 0.5f, 0.5f, 0.9f)); g.fill(Ellipse2D.Float(x + w / 4, y + h / 4, w / 2, h / 2))
        return true
    }
    override fun warp(key: String, cols: Int, rows: Int, verts: FloatArray): Boolean {
        val n = key.substringAfter(':').toInt()
        val im = ImageIO.read(File("app/src/main/assets/muzik/m%02d.jpg".format(n)))
        fun vx(i: Int, j: Int) = verts[(j * (cols + 1) + i) * 2].toDouble()
        fun vy(i: Int, j: Int) = verts[(j * (cols + 1) + i) * 2 + 1].toDouble()
        fun tri(sx: DoubleArray, sy: DoubleArray, dx: DoubleArray, dy: DoubleArray) {
            val det = (sx[1] - sx[0]) * (sy[2] - sy[0]) - (sx[2] - sx[0]) * (sy[1] - sy[0])
            if (Math.abs(det) < 1e-9) return
            val a = ((dx[1] - dx[0]) * (sy[2] - sy[0]) - (dx[2] - dx[0]) * (sy[1] - sy[0])) / det
            val cc = ((dx[2] - dx[0]) * (sx[1] - sx[0]) - (dx[1] - dx[0]) * (sx[2] - sx[0])) / det
            val b = ((dy[1] - dy[0]) * (sy[2] - sy[0]) - (dy[2] - dy[0]) * (sy[1] - sy[0])) / det
            val d = ((dy[2] - dy[0]) * (sx[1] - sx[0]) - (dy[1] - dy[0]) * (sx[2] - sx[0])) / det
            val e = dx[0] - a * sx[0] - cc * sy[0]
            val f = dy[0] - b * sx[0] - d * sy[0]
            val old = g.clip; val ot = g.transform
            val path = java.awt.geom.Path2D.Double()
            path.moveTo(dx[0], dy[0]); path.lineTo(dx[1], dy[1]); path.lineTo(dx[2], dy[2]); path.closePath()
            g.clip(path)
            g.transform(java.awt.geom.AffineTransform(a, b, cc, d, e, f))
            g.drawImage(im, 0, 0, null)
            g.transform = ot; g.clip = old
        }
        for (j in 0 until rows) for (i in 0 until cols) {
            val s0x = im.width.toDouble() * i / cols; val s1x = im.width.toDouble() * (i + 1) / cols
            val s0y = im.height.toDouble() * j / rows; val s1y = im.height.toDouble() * (j + 1) / rows
            tri(doubleArrayOf(s0x, s1x, s0x), doubleArrayOf(s0y, s0y, s1y), doubleArrayOf(vx(i, j), vx(i + 1, j), vx(i, j + 1)), doubleArrayOf(vy(i, j), vy(i + 1, j), vy(i, j + 1)))
            tri(doubleArrayOf(s1x, s1x, s0x), doubleArrayOf(s0y, s1y, s1y), doubleArrayOf(vx(i + 1, j), vx(i + 1, j + 1), vx(i, j + 1)), doubleArrayOf(vy(i + 1, j), vy(i + 1, j + 1), vy(i, j + 1)))
        }
        return true
    }
    private fun c(color: Int) { g.color = Color(color, true) }
    private fun st(w: Float) { g.stroke = BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND) }
    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, radius: Float, stroke: Float) {
        c(color); val s = RoundRectangle2D.Float(x, y, w, h, radius * 2, radius * 2)
        if (stroke > 0) { st(stroke); g.draw(s) } else g.fill(s)
    }
    override fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float) {
        c(color); val s = Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2)
        if (stroke > 0) { st(stroke); g.draw(s) } else g.fill(s)
    }
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) { c(color); st(width); g.draw(Line2D.Float(x1, y1, x2, y2)) }
    override fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, color: Int, width: Float) {
        c(color); g.stroke = BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND)
        g.draw(Arc2D.Float(cx - r, cy - r, r * 2, r * 2, -start, -sweep, Arc2D.OPEN))
    }
    override fun poly(points: FloatArray, color: Int) {
        c(color); val p = Path2D.Float(); p.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) p.lineTo(points[i], points[i + 1])
        p.closePath(); g.fill(p)
    }
    private fun font(size: Float, bold: Boolean) = Font(if (style == 1) "DejaVu Serif" else if (style == 2) "DejaVu Sans Mono" else "DejaVu Sans", if (bold) Font.BOLD else Font.PLAIN, 1).deriveFont(size * 0.92f)
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align, bold: Boolean) {
        c(color); g.font = font(size, bold)
        val w = g.fontMetrics.stringWidth(s)
        val dx = when (align) { Align.LEFT -> x; Align.CENTER -> x - w / 2f; Align.RIGHT -> x - w }
        g.drawString(s, dx, y + (g.fontMetrics.ascent - g.fontMetrics.descent) / 2f)
    }
    override fun textWidth(s: String, size: Float, bold: Boolean) = g.getFontMetrics(font(size, bold)).stringWidth(s).toFloat()
}

open class FakeEnv : Env {
    var clock = 1_000_000L
    val prefs = HashMap<String, String>().also { it["muzik.oto"] = "0" }
    override fun now() = 1_791_630_960_000L + clock
    override fun uptime() = clock
    override val accent = Col.ORANGE
    var plugged = true
    var ringing: Call? = null
    val actions = ArrayList<String>()
    override fun battery() = Battery(78, plugged, 31.5f, 4.12f, 67f, 23)
    override fun call() = ringing
    override fun navigation() = Note("Haritalar", "250 m sonra sağa dön", "Atatürk Caddesi · 12 dk (4,3 km)", now())
    override fun weather() = Weather("İstanbul", 14.6f, 13f, 61, true, 72, 18f, listOf(Triple(61, 16f, 11f), Triple(3, 15f, 10f), Triple(0, 17f, 9f), Triple(71, 5f, 0f), Triple(95, 12f, 8f)))
    override fun userMedia() = listOf(false, false, false)
    override fun galleryCount() = 11
    override fun pixels(key: String, cols: Int, rows: Int) = IntArray(cols * rows) { hsv((it % cols) / cols.toFloat(), 0.8f, 1f - (it / cols) / (rows * 1.4f)) }
    override fun qr(text: String) = Array(25) { r -> BooleanArray(25) { c -> (r * 31 + c * 17 + r * c) % 3 == 0 } }
    override fun apps() = (1..23).map { AppInfo("p$it", "Uygulama $it") }
    override fun action(command: String) { actions.add(command) }
    override fun callAction(action: String) { actions.add(action) }
    var loc: Loc? = Loc(41.015, 28.979, 8f)
    override fun location() = loc
    override fun usage() = Usage(47, 1310, 58, 9, listOf(30, 55, 20, 80, 45, 62, 47))
    override fun stats() = SystemStats(6_800_000_000, 12_000_000_000, 190_000_000_000, 512_000_000_000, 93_000_000)
    override fun notifications() = listOf(Note("WhatsApp", "Ayşe", "Akşam görüşelim mi?", 1_791_630_900_000L, "a", "com.whatsapp", true), Note("Takvim", "Toplantı", "15:00 proje görüşmesi", 1_791_630_800_000L, "b", "takvim"))
    override fun media() = Media("Örnek Parça", "Örnek Sanatçı", true)
    override fun mediaCommand(cmd: String) {}
    override fun tilt() = 6f to -4f
    override fun heading() = 42f
    override fun steps() = 4321
    override fun speedKmh() = 63f
    override fun lux() = 340f
    override fun get(key: String, def: String) = prefs[key] ?: def
    override fun put(key: String, value: String) { prefs[key] = value }
    override fun vibrate(ms: Long) {}
    override fun torch(on: Boolean) {}
    override fun volume(delta: Int) = 55
    override fun openCamera() {}
}

private fun render(draw: (Painter) -> Unit): BufferedImage {
    val img = BufferedImage(976, 596, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g.color = Color.BLACK; g.fillRect(0, 0, 976, 596)
    val painter = AwtPainter(g.create() as Graphics2D)
    draw(painter)
    // Kamera mercekleri
    g.color = Color(30, 30, 34)
    for (y in intArrayOf(160, 436)) g.fillOval(148 - 100, y - 100, 200, 200)
    g.color = Color(70, 70, 80)
    for (y in intArrayOf(160, 436)) g.fillOval(148 - 45, y - 45, 90, 90)
    g.dispose()
    return img
}

private fun check(ok: Boolean, what: String) { if (!ok) error("BAŞARISIZ: $what") }

fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    check(Calculator.evaluate("2+3×4") == 14.0, "işlem önceliği")
    check(Calculator.format(Calculator.evaluate("1÷0")) == "Hata", "sıfıra bölme")
    check(Calculator.format(Calculator.evaluate("0,1+0,2")) == "0,3", "ondalık")
    check(Calculator.evaluate("5+") == null, "yarım ifade")
    check(Game2048.merge(listOf(2, 2, 2, 2)) == (listOf(4, 4, 0, 0) to 8), "2048 birleştirme")
    check(WordClock.words(14, 16) == "on dört on altı", "yazıyla saat")

    val pages = allPages()
    check(pages.map { it.id }.toSet().size == pages.size, "kimlikler benzersiz")
    // Her sayfaya rastgele dokunuş: hiçbiri çökmemeli.
    val r = Random(7)
    val env = FakeEnv()
    val deck = Deck(pages)
    deck.start(env)
    for (page in pages) {
        deck.open(page, env)
        repeat(600) {
            env.clock += r.nextLong(1, 400)
            val x = r.nextFloat() * 640; val y = r.nextFloat() * 480
            try {
                when (r.nextInt(10)) {
                    0 -> page.longPress(x, y, env)
                    1 -> page.swipe(Dir.values()[r.nextInt(4)], env)
                    else -> page.tap(x, y, env)
                }
                render { deck.draw(it, env) }
            } catch (e: Exception) { throw RuntimeException(page.id, e) }
        }
    }
    repeat(3000) {
        env.clock += 50
        val x = r.nextFloat() * 976; val y = r.nextFloat() * 596
        if (r.nextInt(8) == 0) deck.swipe(Dir.values()[r.nextInt(4)], x, y, env) else deck.tap(x, y, env)
        render { deck.draw(it, env) }
    }
    // Her LED efekti, renk, stil, ışık deseni, emoji animasyonu ve geçiş en az bir kez çizilir.
    val led = FakeEnv()
    led.prefs["led.yazi"] = "Çağrı İĞÜŞÖ ışık 123 ❤️👨‍👩‍👧|A"
    val ld = Deck(allPages())
    ld.start(led)
    fun frames(id: String) {
        ld.open(ld.pages.first { it.id == "pil" }, led); ld.open(ld.pages.first { it.id == id }, led)
        repeat(40) { led.clock += 97; render { ld.draw(it, led) } }
    }
    for (e in Led.EFFECTS.indices) for (s in 0..1) for (m in 0..1) {
        led.prefs["led.efekt"] = "$e"; led.prefs["led.stil"] = "$s"; led.prefs["led.mesaj"] = "$m"; led.prefs["led.renk"] = "${e % Led.COLORS.size}"; frames("led")
    }
    for (i in LedLights.NAMES.indices) { led.prefs["isik.desen"] = "$i"; led.prefs["isik.yazi"] = "${i % 2}"; frames("isiklar") }
    for (i in EmojiShow.ANIMS.indices) { led.prefs["emoji.anim"] = "$i"; frames("emoji") }
    for (i in PixelArt.ART.indices) { led.prefs["piksel.no"] = "$i"; frames("piksel") }
    for (i in 0 until TRANSITIONS.size - 1) { led.prefs["gecis.tur"] = "$i"; frames("dijital") }
    for (i in Charge.STYLES.indices) { led.prefs["sarj.stil"] = "$i"; frames("sarj") }
    for (i in MusicShow.STYLES.indices) { led.prefs["muzik.stil"] = "$i"; frames("ekolayzer") }
    for (i in 0..5) { led.prefs["bak.sahne"] = "$i"; frames("bakburaya") }
    for (th in 0..3) for (i in 0..6) { led.prefs["hava.tema"] = "$th"; led.prefs["hava.onizle"] = "$i"; frames("hava") }
    led.prefs["hava.tema"] = "0"
    for (i in LENS_STYLES.indices) { led.prefs["lens.sus"] = "$i"; frames("dijital") }
    for (c in 0..12) for (z in 0..3) { led.prefs["lens.c1"] = "$c"; led.prefs["lens.c2"] = "${(c * 5 + z) % 14}"; led.prefs["lens.zaman"] = "$z"
        for (i in LENS_STYLES.indices step 23) { led.prefs["lens.sus"] = "$i"; frames("dijital") } }
    led.prefs["lens.c1"] = "0"; led.prefs["lens.c2"] = "0"; led.prefs["lens.zaman"] = "0"; led.prefs["lens.sus"] = "0"
    for (tam in 0..1) for (side in 0..1) { led.prefs["tam"] = "$tam"; led.prefs["kamera.sag"] = "$side"; for (id in listOf("led", "isiklar", "hava", "sarj", "slayt", "matrix", "fener")) frames(id) }
    led.prefs["tam"] = "1"; led.prefs["kamera.sag"] = "0"
    // Seçim: sırayla ve rastgele yalnızca işaretlenenlerden seçer.
    led.prefs["x.sec"] = "2,5"; led.prefs["x.mod"] = "1"
    check((0..9).map { led.clock += 6000; pick(led, "x", 9) }.toSet() == setOf(2, 5), "sırayla seçim")
    led.prefs["x.mod"] = "2"
    check((0..40).map { led.clock += 6000; pick(led, "x", 9) }.toSet() == setOf(2, 5), "rastgele seçim")
    // Rutin: süresi dolan sayfa sıradakine geçer.
    led.prefs["rutin"] = "pil:5,analog:5"; led.prefs["rutin.acik"] = "1"
    val rd = Deck(allPages()); rd.start(led)
    led.clock += 30_000; render { rd.draw(it, led) }
    check(rd.page.id == "pil", "rutin başlar")
    led.clock += 6000; render { rd.draw(it, led) }
    check(rd.page.id == "analog", "rutin ilerler")
    led.prefs["rutin.acik"] = "0"
    // Arama ekranı ve şarj uyarısı
    led.ringing = Call("c", "Annem", "Telefon", true); render { rd.draw(it, led) }; rd.tap(Panel.pageX(led) + 480, 430f, led); led.ringing = null
    // Konuşma ekranı: 6 görsel, düğmeler 3 sn sonra gizlenir, dokununca geri gelir, işlemler iletilir
    run {
        val cd = Deck(allPages()); cd.start(led)
        led.ringing = Call("k", "Gökhan Ergün", "WhatsApp", false)
        led.prefs["arama.donus"] = "5"
        for (v in 0..11) { led.prefs["arama.gorseller"] = v.toString(); for (r in 0..9) { led.prefs["arama.renk"] = r.toString(); for (i in 0 until 3) { led.clock += 200; render { cd.draw(it, led) } } } }
        led.prefs["arama.isim.konusma"] = "0"; render { cd.draw(it, led) }; led.prefs["arama.isim.konusma"] = "1"; led.prefs["arama.renk"] = "0"
        val sheet = BufferedImage(976 * 3, 596 * 4, BufferedImage.TYPE_INT_RGB)
        val sg = sheet.createGraphics()
        for (v in 0..11) { led.prefs["arama.gorseller"] = v.toString(); led.prefs["arama.renk"] = (if (v == 6) 1 else if (v % 2 == 0) 0 else 3 + v % 4).toString(); led.clock += 200; cd.tap(Panel.pageX(led) + 320, Panel.PAGE_Y + 200f, led); for (k in 0 until 6) { led.clock += 50; render { cd.draw(it, led) } }; led.ringing = Call("k", "Gökhan Ergün", "WhatsApp", false); val img = render { cd.draw(it, led) }; sg.drawImage(img, (v % 3) * 976, (v / 3) * 596, null) }
        sg.dispose(); ImageIO.write(sheet, "png", File("/tmp/claude-0/arama.png"))
        led.prefs["arama.gorseller"] = "1"; led.prefs["arama.renk"] = "0"
        led.actions.clear()
        val px = Panel.pageX(led)
        cd.tap(px + 320, Panel.PAGE_Y + 200f, led) // gizli düğmeleri getirir
        cd.tap(px + 520, Panel.PAGE_Y + 430f, led); check(led.actions.lastOrNull() == "kapat", "bitir düğmesi")
        cd.tap(px + 120, Panel.PAGE_Y + 430f, led); check(led.actions.lastOrNull() == "hoparlor", "hoparlör düğmesi")
        cd.tap(px + 320, Panel.PAGE_Y + 430f, led); check(led.actions.lastOrNull() == "sessiz", "sessiz düğmesi")
        for (i in 0 until 18) { led.clock += 200; render { cd.draw(it, led) } }
        led.actions.clear()
        cd.tap(px + 520, Panel.PAGE_Y + 430f, led); check(led.actions.isEmpty(), "gizliyken ilk dokunuş sadece düğmeleri getirir")
        cd.tap(px + 520, Panel.PAGE_Y + 430f, led); check(led.actions.lastOrNull() == "kapat", "geri gelince çalışır")
        led.prefs["arama.yazi"] = "Toplantıdayım, sonra ararım"; render { cd.draw(it, led) }
        led.ringing = null
    }
    run {
        val pg = KediKopekPage(); pg.vw = 976f; pg.vh = 596f; pg.inset = 296f
        val sheet = BufferedImage(680 * 3, 596 * 3, BufferedImage.TYPE_INT_RGB)
        val sg = sheet.createGraphics()
        var n = 0
        for (sc in 1..3) for (shot in 0 until 3) {
            led.prefs["kk.sahne"] = "$sc"; led.prefs["kk.hayvan"] = (if (sc == 1) 0 else if (sc == 2) 1 else 2).toString()
            if (shot > 0) { pg.tap(296f + 680f * (if (shot == 1) 0.28f else 0.74f), 380f, led); led.clock += 1200 }
            for (i in 0 until 6) { led.clock += 160; render { pg.draw(it, led) } }
            val img = render { pg.draw(it, led) }
            sg.drawImage(img.getSubimage(296, 0, 680, 596), (n % 3) * 680, (n / 3) * 596, null); n++
        }
        sg.dispose(); ImageIO.write(sheet, "png", File("/tmp/claude-0/evcil.png"))
    }
    run {
        val pg = OtterPage(); pg.vw = 976f; pg.vh = 596f; pg.inset = 296f
        val sheet = BufferedImage(976, 596 * 2, BufferedImage.TYPE_INT_RGB)
        val sg = sheet.createGraphics()
        for (n in 0 until 2) {
            if (n == 1) { pg.tap(300f, 300f, led); led.clock += 350 }
            else led.clock += 500
            val img = render { pg.draw(it, led) }
            sg.drawImage(img, 0, n * 596, null)
        }
        sg.dispose(); ImageIO.write(sheet, "png", File("/tmp/claude-0/samur.png"))
    }
    run {
        val f = FlipClock(); f.vw = 976f; f.vh = 596f; f.inset = 296f
        val sheet = BufferedImage(680 * 5, 596 * 4, BufferedImage.TYPE_INT_RGB)
        val sg = sheet.createGraphics()
        for (th in 0 until 20) {
            led.prefs["retro.tema"] = th.toString()
            for (k in 0 until 3) { led.clock += 100; render { f.draw(it, led) } }
            led.clock += 20000; render { f.draw(it, led) }; led.clock += 240
            val img = render { f.draw(it, led) }
            sg.drawImage(img.getSubimage(296, 0, 680, 596), (th % 5) * 680, (th / 5) * 596, null)
        }
        sg.dispose(); ImageIO.write(sheet, "png", File("/tmp/claude-0/retro.png"))
        val extra = BufferedImage(680 * 3, 596, BufferedImage.TYPE_INT_RGB); val eg = extra.createGraphics()
        for ((n, pg) in listOf<Page>(Teleprompter(), ParkPage()).withIndex()) {
            pg.vw = 976f; pg.vh = 596f; pg.inset = 296f
            if (pg is ParkPage) { pg.vw = 640f; pg.vh = 480f; pg.inset = 0f; led.prefs["park.lat"] = "41.0150"; led.prefs["park.lon"] = "28.9800"; led.prefs["park.zaman"] = (led.now() - 3_600_000).toString() }
            for (k in 0 until 4) { led.clock += 100; render { pg.draw(it, led) } }
            if (pg is Teleprompter) { pg.tap(500f, 300f, led); for (k in 0 until 30) { led.clock += 100; render { pg.draw(it, led) } } }
            eg.drawImage(render { pg.draw(it, led) }.getSubimage(296, 0, 680, 596), n * 680, 0, null)
        }
        eg.dispose(); ImageIO.write(extra, "png", File("/tmp/claude-0/ekstra.png"))
        led.prefs.remove("park.lat"); led.prefs.remove("park.lon")
    }
    led.plugged = false; render { rd.draw(it, led) }; led.plugged = true; render { rd.draw(it, led) }
    // Bildirime yanıt akışı
    val note = NotificationsPage(); note.enter(led); note.tap(100f, 60f, led); note.tap(560f, 260f, led); render { note.draw(it, led) }
    for (key in 0 until 60) note.tap(r.nextFloat() * 640, 160f + r.nextFloat() * 300, led)
    check("ABCÇĞİÖŞÜ0123456789!?.,:-+'%/*♥()#".all { PixelFont.glyph(it)?.length == 45 }, "piksel yazı tipi eksiksiz")
    check(PixelArt.ART.all { art -> art.frames.map { it.split('/').size }.toSet().size == 1 && art.frames.all { f -> f.split('/').all { it.length == 11 } } }, "piksel kareleri aynı boyda")
    check(graphemes("a❤️👨‍👩‍👧").size == 3, "emoji bölünmemeli")

    // LED örnek sayfası
    val demo = FakeEnv()
    demo.prefs["gecis.acik"] = "0"; demo.prefs["led.yazi"] = "GÜNAYDIN ŞAHİN"
    val dd = Deck(allPages()); dd.start(demo)
    // Mini başlatıcı: her yönde ve alanda simgelere dokununca uygulama açılmalı; sürükleme sonrası da.
    for (yon in 1..3) for (tam in 0..2) for (kam in 0..1) {
        val e = object : FakeEnv() { override fun apps() = (1..80).map { AppInfo("p$it", "Uygulama $it") } }
        e.prefs["launcher.yon"] = "$yon"; e.prefs["launcher.tam"] = "$tam"; e.prefs["kamera.sag"] = "$kam"
        val d = Deck(allPages())
        d.start(e)
        d.open(d.pages.first { it.id == "launcher" }, e)
        e.clock += 20_000
        fun scan(): Set<String> {
            val painter = AwtPainter(BufferedImage(976, 596, BufferedImage.TYPE_INT_ARGB).createGraphics())
            d.draw(painter, e)
            e.actions.clear()
            val hit = HashSet<String>()
            var y = 40f
            while (y < 480f) { var x = 5f; while (x < 970f) { d.tap(x, y, e); hit.addAll(e.actions); e.actions.clear(); x += 12f }; y += 12f }
            return hit
        }
        val first = scan()
        check(first.size >= 8 && first.all { it.startsWith("uygulama:p") }, "başlatıcı dokunma yön=$yon tam=$tam kamera=$kam: ${first.size} uygulama")
        // Küçük titreme sonrası dokunma yutulmamalı
        val page = d.page
        page.drag(0f, 3f, e); page.fling(0f, 200f, e)
        val again = scan()
        check(again.size >= 8, "titreme sonrası dokunma yön=$yon tam=$tam: ${again.size}")
        // Kaydırınca farklı uygulamalar görünmeli
        val dxs = if (yon == 3) 400f else -400f; page.drag(dxs, 400f, e); page.drag(dxs, 400f, e)
        val scrolled = scan()
        check(scrolled.any { it !in first }, "kaydırma yön=$yon tam=$tam")
    }
    // Başlatıcıda alttan yukarı çekince Geri / Ana menü çubuğu çıkmalı
    run {
        val e = FakeEnv(); val d = Deck(allPages()); d.start(e)
        d.open(d.pages.first { it.id == "launcher" }, e)
        e.clock += 20_000; render { d.draw(it, e) }
        d.swipe(Dir.UP, 400f, 560f, e)
        check(!d.inMenu, "alt çekme menüyü doğrudan açmamalı")
        render { d.draw(it, e) }
        d.tap(Panel.W / 2 + Panel.inset(e) / 2 + 80f, 540f, e)
        check(d.inMenu, "alt çubuktaki ana menü düğmesi")
    }
    val samples = ArrayList<BufferedImage>()
    fun shot(id: String, set: Map<String, String>, ms: Long) {
        demo.prefs.putAll(set)
        dd.open(dd.pages.first { it.id == "pil" }, demo); dd.open(dd.pages.first { it.id == id }, demo)
        demo.clock += ms
        demo.prefs["sarj.acik"] = "0"
        samples.add(render { dd.draw(it, demo) })
    }
    shot("led", mapOf("led.efekt" to "4", "led.stil" to "1", "led.renk" to "9"), 2100)
    shot("hava", mapOf("hava.onizle" to "-1"), 2100)
    shot("sarj", mapOf("sarj.stil" to "1"), 2500)
    shot("sarj", mapOf("sarj.stil" to "29"), 2500)
    shot("ekolayzer", mapOf("muzik.stil" to "2"), 2500)
    shot("bakburaya", mapOf("bak.sahne" to "1"), 2500)
    shot("bakburaya", mapOf("bak.sahne" to "2"), 2500)
    shot("kontrolpaneli", mapOf(), 100)
    shot("launcher", mapOf(), 100)
    shot("launcher", mapOf("launcher.yon" to "2"), 100)
    shot("launcher", mapOf("launcher.yon" to "1"), 100)
    shot("bildirim", mapOf(), 100)
    shot("tetris", mapOf(), 100)
    run {
        val picks = ArrayList<Int>()
        for (fam in listOf("Parlayan halka (RGB)", "Neon tüp (RGB)", "Nefes alan halka (RGB)", "Flaş (RGB)")) for (pal in listOf("RGB", "Kırmızı", "Turkuaz-Pembe", "Gökkuşağı"))
            picks.add(LENS_STYLES.indexOf("$pal · $fam"))
        check(picks.all { it >= 0 } && LENS_STYLES.size == 400 && LENS_GROUPS.size == 400, "yeni süsler listede")
        val sheet = BufferedImage(4 * 488, 4 * 298, BufferedImage.TYPE_INT_RGB)
        val sg = sheet.createGraphics()
        for ((k, idx) in picks.withIndex()) {
            demo.prefs["lens.sus"] = "$idx"
            val lp = LensPreview(idx)
            demo.clock += 1700
            val img = render { lp.draw(it, demo) }
            sg.drawImage(img.getScaledInstance(488, 298, java.awt.Image.SCALE_SMOOTH), (k % 4) * 488, (k / 4) * 298, null)
        }
        sg.dispose(); ImageIO.write(sheet, "png", File("/tmp/claude-0/lens.png"))
    }
    shot("dijital", mapOf("lens.sus" to "3"), 100)
    shot("analog", mapOf("lens.sus" to "4"), 100)
    shot("qr", mapOf("lens.sus" to "0", "qr.instagram" to "ornek"), 100)
    shot("isiklar", mapOf("isik.desen" to "5", "isik.yazi" to "1"), 2500)
    shot("ledfoto", mapOf(), 100)
    val ledSheet = BufferedImage(4 * 400, 4 * 250, BufferedImage.TYPE_INT_RGB)
    val lg = ledSheet.createGraphics()
    lg.color = Color(60, 60, 66); lg.fillRect(0, 0, ledSheet.width, ledSheet.height)
    for ((i, img) in samples.withIndex()) lg.drawImage(img, i % 4 * 400 + 6, i / 4 * 250 + 4, 388, 237, null)
    lg.dispose()
    ImageIO.write(ledSheet, "png", File(out, "led-ornekler.png"))

    samples.clear()
    for (m in MUSIC_ART.indices) shot("ekolayzer", mapOf("muzik.stil" to "${MusicShow.BASE_STYLES.size + m}"), 2500)
    val newSheet = BufferedImage(4 * 400, 6 * 250, BufferedImage.TYPE_INT_RGB)
    val ng = newSheet.createGraphics()
    ng.color = Color(60, 60, 66); ng.fillRect(0, 0, newSheet.width, newSheet.height)
    for ((i, img) in samples.withIndex()) ng.drawImage(img, i % 4 * 400 + 6, i / 4 * 250 + 4, 388, 237, null)
    ng.dispose()
    ImageIO.write(newSheet, "png", File(out, "yeni-ornekler.png"))

    // Temiz önizlemeler
    val clean = FakeEnv()
    clean.prefs["gecis.acik"] = "0"; clean.prefs["sarj.acik"] = "0"; clean.prefs["kontrol"] = "1"
    clean.prefs["qr.instagram"] = "ornek"; clean.prefs["ice.ad"] = "Ad Soyad"; clean.prefs["ice.kan"] = "0 Rh+"; clean.prefs["ice.tel"] = "05xx xxx xx xx"
    val shown = allPages()
    val d = Deck(shown)
    d.start(clean)
    val images = shown.map { page ->
        d.open(page, clean)
        if (page.id in listOf("yilan", "kus", "tugla", "kure", "soz", "karar", "zar", "havai", "rastgele", "tetris", "pong", "kostebek", "araba", "labirent", "uzay", "matematik")) page.tap(320f, 240f, clean)
        repeat(30) { clean.clock += 45; render { d.draw(it, clean) } }
        page.id to render { d.draw(it, clean) }
    }
    for ((id, img) in images) ImageIO.write(img, "png", File(out, "$id.png"))
    val cols = 5
    val rows = (images.size + cols - 1) / cols
    val sheet = BufferedImage(cols * 400, rows * 250, BufferedImage.TYPE_INT_RGB)
    val g = sheet.createGraphics()
    g.color = Color(60, 60, 66); g.fillRect(0, 0, sheet.width, sheet.height)
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    for ((i, pair) in images.withIndex()) g.drawImage(pair.second, i % cols * 400 + 6, i / cols * 250 + 4, 388, 237, null)
    g.dispose()
    ImageIO.write(sheet, "png", File(out, "tumu.png"))
    println("${pages.size} sayfa tamam")
}
