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
    private fun font(size: Float, bold: Boolean) = Font("DejaVu Sans", if (bold) Font.BOLD else Font.PLAIN, 1).deriveFont(size * 0.92f)
    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align, bold: Boolean) {
        c(color); g.font = font(size, bold)
        val w = g.fontMetrics.stringWidth(s)
        val dx = when (align) { Align.LEFT -> x; Align.CENTER -> x - w / 2f; Align.RIGHT -> x - w }
        g.drawString(s, dx, y + (g.fontMetrics.ascent - g.fontMetrics.descent) / 2f)
    }
    override fun textWidth(s: String, size: Float, bold: Boolean) = g.getFontMetrics(font(size, bold)).stringWidth(s).toFloat()
}

class FakeEnv : Env {
    var clock = 1_000_000L
    val prefs = HashMap<String, String>()
    override fun now() = 1_791_630_960_000L + clock
    override fun uptime() = clock
    override val accent = Col.ORANGE
    override fun battery() = Battery(78, true, 31.5f, 4.12f)
    override fun stats() = SystemStats(6_800_000_000, 12_000_000_000, 190_000_000_000, 512_000_000_000, 93_000_000)
    override fun notifications() = listOf(Note("Mesajlar", "Ayşe", "Akşam görüşelim mi?", now()), Note("Takvim", "Toplantı", "15:00 proje görüşmesi", now()))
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
    // Kamera bölgesi
    g.color = Color(28, 28, 30)
    for (y in intArrayOf(60, 330)) { g.fillOval(50, y, 200, 200); }
    g.translate(316, 18); g.clipRect(0, 0, 640, 560)
    draw(AwtPainter(g)); g.dispose()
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
        val x = r.nextFloat() * 640; val y = r.nextFloat() * 566
        if (r.nextInt(8) == 0) deck.swipe(Dir.values()[r.nextInt(4)], env) else deck.tap(x, y, env)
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
    for (i in LedLights.NAMES.indices) { led.prefs["isik.desen"] = "$i"; frames("isiklar") }
    for (i in EmojiShow.ANIMS.indices) { led.prefs["emoji.anim"] = "$i"; frames("emoji") }
    for (i in PixelArt.ART.indices) { led.prefs["piksel.no"] = "$i"; frames("piksel") }
    for (i in TRANSITIONS.indices) { led.prefs["gecis"] = "$i"; frames("dijital") }
    check("ABCÇĞİÖŞÜ0123456789!?.,:-+'%/*♥()#".all { PixelFont.glyph(it)?.length == 45 }, "piksel yazı tipi eksiksiz")
    check(PixelArt.ART.all { art -> art.frames.map { it.split('/').size }.toSet().size == 1 && art.frames.all { f -> f.split('/').all { it.length == 11 } } }, "piksel kareleri aynı boyda")
    check(graphemes("a❤️👨‍👩‍👧").size == 3, "emoji bölünmemeli")

    // LED örnek sayfası
    val demo = FakeEnv()
    demo.prefs["gecis"] = "0"; demo.prefs["led.yazi"] = "GÜNAYDIN ŞAHİN"
    val dd = Deck(allPages()); dd.start(demo)
    val samples = ArrayList<BufferedImage>()
    fun shot(id: String, set: Map<String, String>, ms: Long) {
        demo.prefs.putAll(set)
        dd.open(dd.pages.first { it.id == "pil" }, demo); dd.open(dd.pages.first { it.id == id }, demo)
        demo.clock += ms
        samples.add(render { dd.draw(it, demo) })
    }
    shot("led", mapOf("led.efekt" to "4", "led.stil" to "1", "led.renk" to "9"), 2100)
    shot("led", mapOf("led.efekt" to "7", "led.renk" to "10"), 2100)
    shot("led", mapOf("led.efekt" to "0", "led.renk" to "0"), 2100)
    for (i in listOf(0, 4, 5, 7, 11, 12, 18, 3, 8)) shot("isiklar", mapOf("isik.desen" to "$i"), 2500)
    for (i in 0..3) shot("piksel", mapOf("piksel.no" to "$i"), 100)
    val ledSheet = BufferedImage(4 * 400, 4 * 250, BufferedImage.TYPE_INT_RGB)
    val lg = ledSheet.createGraphics()
    lg.color = Color(60, 60, 66); lg.fillRect(0, 0, ledSheet.width, ledSheet.height)
    for ((i, img) in samples.withIndex()) lg.drawImage(img, i % 4 * 400 + 6, i / 4 * 250 + 4, 388, 237, null)
    lg.dispose()
    ImageIO.write(ledSheet, "png", File(out, "led-ornekler.png"))

    // Temiz önizlemeler
    val clean = FakeEnv()
    val shown = allPages()
    val d = Deck(shown)
    d.start(clean)
    val images = shown.map { page ->
        d.open(page, clean)
        if (page.id in listOf("yilan", "kus", "tugla", "kure", "soz", "karar", "zar", "havai", "rastgele")) page.tap(320f, 240f, clean)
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
