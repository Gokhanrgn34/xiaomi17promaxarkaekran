package com.gokhan.arkaekran.core

/** Bütün sayfalar. Yeni bir "uygulama" eklemek için sınıfını yazıp buraya eklemek yeterli. */
fun allPages(): List<Page> = listOf(
    LedStudio(), LedLights(), EmojiShow(), PixelArt(),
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

/** Sayfa geçiş animasyonları. */
val TRANSITIONS = listOf(
    "Yok", "Rastgele", "Yandan kayma", "Alttan yükselme", "Solma", "Büyüme", "Çevirme", "Dönme",
    "Perde", "Jaluzi", "Pikseller", "Zıplama",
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
    private var enteredAt = -10_000L
    private var touchedAt = -10_000L
    private var transition = 0
    private var forward = true
    private var animating = false
    val fps get() = if (animating) 60 else if (menu) 1 else current.fps

    /** Seçili geçiş: 0 yok, 1 rastgele, sonrası [TRANSITIONS] sırasıyla. */
    private fun beginTransition(env: Env) {
        enteredAt = env.uptime()
        val choice = env.getInt("gecis", 1).mod(TRANSITIONS.size)
        transition = if (choice == 1) 2 + (env.uptime() % (TRANSITIONS.size - 2)).toInt() else choice
    }

    private fun drawPage(p: Painter, env: Env) {
        val k = ((env.uptime() - enteredAt) / 450f).coerceIn(0f, 1f)
        animating = transition != 0 && k < 1f
        if (!animating) { current.draw(p, env); return }
        val e = 1 - (1 - k) * (1 - k) * (1 - k)
        val w = Page.W
        val h = Page.H
        val side = if (forward) 1 else -1
        p.save()
        when (transition) {
            2 -> p.translate((1 - e) * w * side, 0f)
            3 -> p.translate(0f, (1 - e) * h)
            5 -> p.scale(0.3f + 0.7f * e, 0.3f + 0.7f * e, w / 2, h / 2)
            6 -> p.scale(e, 1f, w / 2, h / 2)
            7 -> { p.rotate((1 - e) * 180 * side, w / 2, h / 2); p.scale(e, e, w / 2, h / 2) }
            11 -> p.translate(0f, -h * kotlin.math.abs(kotlin.math.cos(k * 7.85f)) * (1 - k))
        }
        current.draw(p, env)
        p.restore()
        when (transition) {
            4 -> p.rect(0f, 0f, w, h, Col.alpha(Col.BG, 1 - k))
            8 -> { p.rect(0f, 0f, w / 2 * (1 - e), h, env.accent); p.rect(w / 2 * (1 + e), 0f, w / 2 * (1 - e), h, env.accent) }
            9 -> for (i in 0 until 8) p.rect(0f, i * h / 8, w, h / 8 * (1 - e), Col.BG)
            10 -> for (x in 0 until 16) for (y in 0 until 12) if (noise(x, y) > k) p.rect(x * 40f, y * 40f, 40f, 40f, Col.BG)
        }
    }

    /** Gösteri modu: belirlenen süre dokunulmazsa sıradaki sayfaya geçer. */
    private fun autoAdvance(env: Env) {
        val seconds = env.getInt("oto", 0)
        if (seconds > 0 && !menu && env.uptime() - maxOf(enteredAt, touchedAt) >= seconds * 1000L) step(1, env)
    }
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
        if (page !== current) { current.leave(env); beginTransition(env) }
        current = page
        menu = false
        env.put("sayfa", page.id)
        page.enter(env)
    }

    fun step(delta: Int, env: Env) {
        val list = enabled(env)
        val i = list.indexOf(current).coerceAtLeast(0)
        forward = delta >= 0
        open(list[Math.floorMod(i + delta, list.size)], env)
    }

    fun draw(p: Painter, env: Env) {
        pages.forEach { if (it !== current || menu) it.background(env) }
        autoAdvance(env)
        if (menu) { animating = false; drawMenu(p, env) } else drawPage(p, env)
        p.rect(0f, 486f, Page.W, 80f, Col.BG)
        if (barHidden(env)) return
        val faint = Col.alpha(Col.WHITE, 0.10f)
        prev.draw(p, "‹", faint, Col.WHITE, 48f)
        next.draw(p, "›", faint, Col.WHITE, 48f)
        home.draw(p, if (menu) "Kapat" else fit(p, current.title, 26f, 220f, true), faint, env.accent, 26f)
    }

    private fun barHidden(env: Env) = !menu && current.immersive && env.uptime() - maxOf(enteredAt, touchedAt) > 4000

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
        val hidden = barHidden(env)
        touchedAt = env.uptime()
        if (y >= 486f) {
            // Gizli çubuğa ilk dokunuş yalnızca çubuğu gösterir.
            if (hidden) return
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
        touchedAt = env.uptime()
        if (!menu && y < 486f) current.longPress(x, y, env)
    }

    fun swipe(dir: Dir, env: Env) {
        touchedAt = env.uptime()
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
