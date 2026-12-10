/* Telefon olmadan çekirdeği sınar: her sayfayı çizer, dokunur ve önizleme resmi üretir. */
import com.gokhan.arkaekran.core.*
import java.awt.*
import java.awt.geom.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random

class AwtPainter(private val g: Graphics2D) : Painter {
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
