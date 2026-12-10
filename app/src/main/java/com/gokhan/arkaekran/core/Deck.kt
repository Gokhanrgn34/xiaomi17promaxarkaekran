package com.gokhan.arkaekran.core

/** Bütün sayfalar. Yeni bir "uygulama" eklemek için sınıfını yazıp buraya eklemek yeterli. */
fun allPages(): List<Page> = listOf(
    DigitalClock(), AnalogClock(), GiantClock(), WordClock(), BinaryClock(), WorldClock(), CalendarPage(), YearProgress(), DayCounter(),
    BatteryPage(), MediaPage(), NotificationsPage(), CameraPage(), SystemPage(),
    Stopwatch(), Countdown(), Pomodoro(), Calculator(), Flashlight(), CompassPage(), Level(), Speedometer(), Steps(), LightMeter(),
    Tally("zikir", "Zikirmatik", 33), Tally("sayi", "Sayaç", 0), Scoreboard(), Metronome(), TapTempo(), Ruler(), Tip(),
    Snake(), Game2048(), TicTacToe(), Memory(), Flappy(), Breakout(), Mines(), SlidingPuzzle(), Simon(), Reaction(),
    Dice(), Coin(), Wheel(), RandomNumber(),
    Picker("kure", "Sihirli Küre", "Sorunu sor, dokun", listOf(
        "Kesinlikle evet", "Hayır", "Büyük ihtimalle", "Şimdi söyleyemem", "Hiç şüphen olmasın", "Pek sanmıyorum",
        "Daha sonra tekrar sor", "İşaretler evet diyor", "Buna güvenme", "Olabilir")),
    Picker("soz", "Atasözleri", "Günün atasözü", listOf(
        "Damlaya damlaya göl olur.", "Sakla samanı, gelir zamanı.", "Ağaç yaşken eğilir.", "Bir elin nesi var, iki elin sesi var.",
        "Acele işe şeytan karışır.", "Tatlı dil yılanı deliğinden çıkarır.", "İşleyen demir ışıldar.", "Ak akçe kara gün içindir.",
        "Sabreden derviş muradına ermiş.", "Ne ekersen onu biçersin.", "Gülü seven dikenine katlanır.", "Komşu komşunun külüne muhtaçtır.")),
    Picker("karar", "Ne Yesem?", "Bugün ne yesem?", listOf(
        "Mercimek çorbası", "Kuru fasulye pilav", "Mantı", "Lahmacun", "İskender", "Menemen", "Karnıyarık", "Pide",
        "Izgara köfte", "Makarna", "Balık ekmek", "Zeytinyağlı sarma")),
    Eyes(), Pet(),
    PhotoPage(), NameCard(), Marquee(), Matrix(), Starfield(), Fireworks(), Aquarium(), Waves(), Breathing(),
)

/**
 * Sayfalar arasında gezinme. Tuval [W]×[H]: üstte sayfa alanı, altta "‹ Menü ›" çubuğu.
 */
class Deck(val pages: List<Page>) {
    private var current: Page = pages.first()
    private var menu = false
    private var category: String? = null
    private var menuFirst = 0
    private var active = false

    val page get() = current
    val inMenu get() = menu
    val fps get() = if (menu) 1 else current.fps
    val needs: Set<Need> get() = if (menu) emptySet() else current.needs

    private val prev = Button(0f, 492f, 180f, 68f)
    private val home = Button(196f, 492f, 248f, 68f)
    private val next = Button(460f, 492f, 180f, 68f)

    private fun enabled(env: Env): List<Page> {
        val off = env.get("kapali", "").split(',').toSet()
        return pages.filter { it.id !in off }.ifEmpty { pages }
    }

    fun start(env: Env) {
        if (active) return
        val saved = env.get("sayfa", "")
        current = enabled(env).firstOrNull { it.id == saved } ?: enabled(env).first()
        active = true
        current.enter(env)
    }

    fun stop(env: Env) {
        if (!active) return
        current.leave(env)
        active = false
    }

    fun open(page: Page, env: Env) {
        if (page !== current) current.leave(env)
        current = page
        menu = false
        env.put("sayfa", page.id)
        page.enter(env)
    }

    fun step(delta: Int, env: Env) {
        val list = enabled(env)
        val i = list.indexOf(current).coerceAtLeast(0)
        open(list[Math.floorMod(i + delta, list.size)], env)
    }

    fun draw(p: Painter, env: Env) {
        pages.forEach { if (it !== current || menu) it.background(env) }
        if (menu) drawMenu(p, env) else current.draw(p, env)
        p.rect(0f, 486f, Page.W, 80f, Col.BG)
        val faint = Col.alpha(Col.WHITE, 0.10f)
        prev.draw(p, "‹", faint, Col.WHITE, 48f)
        next.draw(p, "›", faint, Col.WHITE, 48f)
        home.draw(p, if (menu) "Kapat" else fit(p, current.title, 26f, 220f, true), faint, env.accent, 26f)
    }

    private fun items(env: Env): List<String> =
        category?.let { c -> enabled(env).filter { it.category == c }.map { it.title } }
            ?: enabled(env).map { it.category }.distinct()

    private fun cell(i: Int) = Button(6f + (i % 2) * 318f, 62f + (i / 2) * 104f, 310f, 94f)

    private fun drawMenu(p: Painter, env: Env) {
        val all = items(env)
        p.text(category ?: "Kategoriler", Page.W / 2, 28f, 34f, Col.WHITE, bold = true)
        if (category != null) p.text("‹ geri", 14f, 28f, 26f, env.accent, Align.LEFT)
        if (all.size > 8) p.text("${menuFirst / 8 + 1}/${(all.size + 7) / 8} ↕", Page.W - 14, 28f, 24f, Col.GRAY, Align.RIGHT)
        for ((i, label) in all.drop(menuFirst).take(8).withIndex()) {
            val b = cell(i)
            b.draw(p, fit(p, label, 30f, 290f, true), Col.DARK, Col.WHITE, 30f)
        }
    }

    private fun scrollMenu(delta: Int, env: Env) {
        val n = items(env).size
        menuFirst = (menuFirst + delta).coerceIn(0, maxOf(0, (n - 1) / 8 * 8))
    }

    fun tap(x: Float, y: Float, env: Env) {
        if (y >= 486f) {
            when {
                home.hit(x, y) -> { menu = !menu; category = null; menuFirst = 0 }
                prev.hit(x, y) -> if (menu) scrollMenu(-8, env) else step(-1, env)
                next.hit(x, y) -> if (menu) scrollMenu(8, env) else step(1, env)
            }
            return
        }
        if (!menu) { current.tap(x, y, env); return }
        if (y < 56) { category = null; menuFirst = 0; return }
        val all = items(env)
        val i = (0 until 8).firstOrNull { cell(it).hit(x, y) } ?: return
        val label = all.getOrNull(menuFirst + i) ?: return
        val c = category
        if (c == null) { category = label; menuFirst = 0 }
        else open(enabled(env).first { it.category == c && it.title == label }, env)
    }

    fun longPress(x: Float, y: Float, env: Env) {
        if (!menu && y < 486f) current.longPress(x, y, env)
    }

    fun swipe(dir: Dir, env: Env) {
        if (menu) {
            if (dir == Dir.UP) scrollMenu(8, env) else if (dir == Dir.DOWN) scrollMenu(-8, env)
            return
        }
        if (current.usesSwipe) { current.swipe(dir, env); return }
        when (dir) {
            Dir.LEFT -> step(1, env)
            Dir.RIGHT -> step(-1, env)
            Dir.UP -> { menu = true; category = null; menuFirst = 0 }
            Dir.DOWN -> {}
        }
    }
}
