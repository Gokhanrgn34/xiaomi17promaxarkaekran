package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Bütün sayfalar. Yeni bir "uygulama" eklemek için sınıfını yazıp buraya eklemek yeterli. */
fun allPages(): List<Page> = listOf(
    LedStudio(), LedLights(), EmojiShow(), PixelArt(), LedPhoto(),
    DigitalClock(), AnalogClock(), GiantClock(), WordClock(), BinaryClock(), WorldClock(), CalendarPage(), YearProgress(), DayCounter(),
    NotificationsPage(), MiniLauncher(), PhoneControls(), RearBrightness(), NavigationPage(), MediaPage(), CameraPage(),
    ChargePage(), BatteryPage(), UsagePage(), SystemPage(),
    WeatherPage(), MusicShow(), AttentionPage(),
    Slideshow(), GalleryPage(),
    QrPage(), EmergencyPage(), NameCard(),
    Stopwatch(), Countdown(), Pomodoro(), Calculator(), Flashlight(), CompassPage(), Level(), Speedometer(), Steps(), LightMeter(),
    Tally("zikir", "Zikirmatik", 33), Tally("sayi", "Sayaç", 0), Scoreboard(), Metronome(), TapTempo(), Ruler(), Tip(),
    Snake(), Game2048(), TicTacToe(), Memory(), Flappy(), Breakout(), Mines(), SlidingPuzzle(), Simon(), Reaction(),
    Tetris(), Pong(), WhackAMole(), CarRace(), Maze(), SpaceShooter(), MathQuiz(), ConnectFour(),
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
    Teleprompter(), FlipClock(), ParkPage(),
    Marquee(), Matrix(), Starfield(), Fireworks(), Aquarium(), Waves(), Breathing(),
)

/** Arka panel: 976×596; soldaki bölümde iki kamera durur. */
object Panel {
    const val W = 976f
    const val H = 596f
    fun inset(env: Env) = env.getInt("kamera.pay", 296).coerceIn(0, 330).toFloat()
    fun cameraRight(env: Env) = env.getInt("kamera.sag", 0) == 1
    /** Normal sayfaların sol kenarı. */
    fun pageX(env: Env): Float {
        val free = (W - inset(env) - Page.W) / 2
        return if (cameraRight(env)) free else inset(env) + free
    }
    const val PAGE_Y = 18f
    /** Kamera merkezleri (x, y1, y2) ve yarıçapı; ayarlardan hizalanabilir. */
    fun lenses(env: Env): Triple<Float, Float, Float> {
        val x = env.getInt("lens.x", 148).toFloat()
        return Triple(if (cameraRight(env)) W - x else x, env.getInt("lens.y1", 160).toFloat(), env.getInt("lens.y2", 436).toFloat())
    }
    fun lensRadius(env: Env) = env.getInt("lens.r", 105).toFloat()
}

/** Sayfa geçiş animasyonları. */
val TRANSITIONS = listOf(
    "Yok", "Yandan kayma", "Alttan yükselme", "Solma", "Büyüme", "Çevirme", "Dönme", "Perde", "Jaluzi", "Pikseller", "Zıplama",
)

/** Kameraların çevresine çizilen süsler. */
val LENS_STYLES = listOf("Yok", "Halka", "Nabız", "Gökkuşağı", "Gözler", "Radar", "Yörünge", "Pil halkası", "Saat halkası", "Ses halkası", "Kıvılcım",
    "RGB LED çember", "Sıralı LED", "Komple LED kaplama", "RGB nefes", "Çift dönen halka", "Kesik çizgiler", "Renk dalgası",
    "Polis ışığı", "Neon tüp", "Ateş halkası", "Yıldız parıltısı", "Elektrik", "Çift yönlü kovalamaca", "Kalp atışı",
    "Disko", "Dalgalı halka", "Dolan halka", "Tik tak çizgileri", "Çift katman RGB",
    "Ateş · Dönen noktalar", "Buz · Dönen noktalar", "Orman · Dönen noktalar", "Gün batımı · Dönen noktalar",
    "Okyanus · Dönen noktalar", "Neon · Dönen noktalar", "Altın · Dönen noktalar", "Mor rüya · Dönen noktalar",
    "Gökkuşağı · Dönen noktalar", "Şeker · Dönen noktalar", "Ateş · Kuyruklu yıldız", "Buz · Kuyruklu yıldız",
    "Orman · Kuyruklu yıldız", "Gün batımı · Kuyruklu yıldız", "Okyanus · Kuyruklu yıldız", "Neon · Kuyruklu yıldız",
    "Altın · Kuyruklu yıldız", "Mor rüya · Kuyruklu yıldız", "Gökkuşağı · Kuyruklu yıldız", "Şeker · Kuyruklu yıldız",
    "Ateş · Parlayan halka", "Buz · Parlayan halka", "Orman · Parlayan halka", "Gün batımı · Parlayan halka",
    "Okyanus · Parlayan halka", "Neon · Parlayan halka", "Altın · Parlayan halka", "Mor rüya · Parlayan halka",
    "Gökkuşağı · Parlayan halka", "Şeker · Parlayan halka", "Ateş · Işın demeti", "Buz · Işın demeti",
    "Orman · Işın demeti", "Gün batımı · Işın demeti", "Okyanus · Işın demeti", "Neon · Işın demeti",
    "Altın · Işın demeti", "Mor rüya · Işın demeti", "Gökkuşağı · Işın demeti", "Şeker · Işın demeti",
    "Ateş · Dalga halka", "Buz · Dalga halka", "Orman · Dalga halka", "Gün batımı · Dalga halka",
    "Okyanus · Dalga halka", "Neon · Dalga halka", "Altın · Dalga halka", "Mor rüya · Dalga halka",
    "Gökkuşağı · Dalga halka", "Şeker · Dalga halka", "Ateş · Yıldız yağmuru", "Buz · Yıldız yağmuru",
    "Orman · Yıldız yağmuru", "Gün batımı · Yıldız yağmuru", "Okyanus · Yıldız yağmuru", "Neon · Yıldız yağmuru",
    "Altın · Yıldız yağmuru", "Mor rüya · Yıldız yağmuru", "Gökkuşağı · Yıldız yağmuru", "Şeker · Yıldız yağmuru",
    "Ateş · Dolan parçalar", "Buz · Dolan parçalar", "Orman · Dolan parçalar", "Gün batımı · Dolan parçalar",
    "Okyanus · Dolan parçalar", "Neon · Dolan parçalar", "Altın · Dolan parçalar", "Mor rüya · Dolan parçalar",
    "Gökkuşağı · Dolan parçalar", "Şeker · Dolan parçalar", "Ateş · Spiral kollar", "Buz · Spiral kollar",
    "Orman · Spiral kollar", "Gün batımı · Spiral kollar", "Okyanus · Spiral kollar", "Neon · Spiral kollar",
    "Altın · Spiral kollar", "Mor rüya · Spiral kollar", "Gökkuşağı · Spiral kollar", "Şeker · Spiral kollar",
    "Ateş · Dönen çokgen", "Buz · Dönen çokgen", "Orman · Dönen çokgen", "Gün batımı · Dönen çokgen",
    "Okyanus · Dönen çokgen", "Neon · Dönen çokgen", "Altın · Dönen çokgen", "Mor rüya · Dönen çokgen",
    "Gökkuşağı · Dönen çokgen", "Şeker · Dönen çokgen", "Ateş · Yanıp sönen LED", "Buz · Yanıp sönen LED",
    "Orman · Yanıp sönen LED", "Gün batımı · Yanıp sönen LED", "Okyanus · Yanıp sönen LED", "Neon · Yanıp sönen LED",
    "Altın · Yanıp sönen LED", "Mor rüya · Yanıp sönen LED", "Gökkuşağı · Yanıp sönen LED", "Şeker · Yanıp sönen LED")
val LENS_MODES = listOf("Otomatik (tam ekran sayfada gizli)", "Her zaman göster (tam ekranda da)", "Yalnızca tam ekranda")
val LENS_COLORS = listOf("Tema rengi", "RGB (renk değiştirir)", "Kırmızı", "Turuncu", "Sarı", "Yeşil", "Camgöbeği", "Mavi", "Mor", "Pembe", "Beyaz")
private fun lensCol(env: Env, k: Float): Int = when (env.getInt("lens.renk", 0)) {
    0 -> env.accent
    1 -> hsv(((k + env.uptime() / 5000f) % 1f + 1f) % 1f)
    2 -> Col.RED; 3 -> Col.ORANGE; 4 -> Col.YELLOW; 5 -> Col.GREEN; 6 -> Col.CYAN; 7 -> Col.BLUE; 8 -> Col.PURPLE; 9 -> Col.PINK
    else -> Col.WHITE
}
private fun dot(p: Painter, x: Float, y: Float, r: Float, a: Float, rad: Float, color: Int, size: Float) =
    p.circle(x + cos(a) * rad, y + sin(a) * rad, size, color)

private val PALS: List<IntArray> = listOf(
    longArrayOf(0xFFFF3B30, 0xFFFF9500, 0xFFFFD60A), longArrayOf(0xFFFFFFFF, 0xFF64D2FF, 0xFF0A84FF),
    longArrayOf(0xFF1E8E3E, 0xFF32D74B, 0xFFB8F5A0), longArrayOf(0xFFFF9F0A, 0xFFFF375F, 0xFFBF5AF2),
    longArrayOf(0xFF0A84FF, 0xFF64D2FF, 0xFF30D5C8), longArrayOf(0xFFFF2D95, 0xFF00F0FF, 0xFFFF2D95),
    longArrayOf(0xFFFFD60A, 0xFFFF9F0A, 0xFFFFF3B0), longArrayOf(0xFF7B2FF7, 0xFFBF5AF2, 0xFFFF6AD5),
    longArrayOf(0xFFFF3B30, 0xFFFFD60A, 0xFF32D74B, 0xFF0A84FF, 0xFFBF5AF2), longArrayOf(0xFFFF8FB8, 0xFFFFFFFF, 0xFF8FE9FF),
).map { a -> IntArray(a.size) { a[it].toInt() } }
private fun palCol(pal: IntArray, k: Float): Int {
    val f = (((k % 1f) + 1f) % 1f) * pal.size
    val i = f.toInt() % pal.size; val j = (i + 1) % pal.size; val m = f - f.toInt()
    fun ch(sh: Int) = (((pal[i] shr sh and 255) * (1 - m) + (pal[j] shr sh and 255) * m).toInt() and 255) shl sh
    return ch(24) or ch(16) or ch(8) or ch(0)
}
private fun drawGen(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float) {
    val g = style - 30
    val pal = PALS[g % 10]
    val tp = 2 * PI.toFloat()
    val dir = if (n == 0) 1f else -1f
    when (g / 10) {
        0 -> for (i in 0 until 24) {
            val a = i * tp / 24 + t * 1.2f * dir
            dot(p, x, y, r, a, r + 16, palCol(pal, i / 24f + t * 0.1f), 6f + 3f * sin(t * 3 + i))
        }
        1 -> for (c in 0..1) for (j in 0 until 26) {
            val a = t * 3f * dir + c * PI.toFloat() - j * 0.07f
            dot(p, x, y, r, a, r + 16, Col.alpha(palCol(pal, j / 26f), 1f - j / 26f), 11f - j * 0.38f)
        }
        2 -> {
            val k = 0.5f + 0.5f * sin(t * 2f + n)
            for (w in 3 downTo 1) p.circle(x, y, r + 14, Col.alpha(palCol(pal, k), 0.10f * (4 - w) + 0.05f), 8f * w + 6f * k)
            p.circle(x, y, r + 14, Col.alpha(Col.WHITE, 0.9f), 3f)
        }
        3 -> for (i in 0 until 48) {
            val a = i * tp / 48
            val l = 8f + 26f * abs(sin(t * 2f + i * 0.5f))
            p.line(x + cos(a) * (r + 6), y + sin(a) * (r + 6), x + cos(a) * (r + 6 + l), y + sin(a) * (r + 6 + l), palCol(pal, i / 48f + t * 0.1f), 5f)
        }
        4 -> for (ring in 0..1) {
            var px = x + r + 16; var py = y
            for (i in 1..80) {
                val a = i * tp / 80
                val rr = r + 14 + ring * 14 + 7f * sin(a * (6 + ring * 3) + t * 3f * (if (ring == 0) 1 else -1))
                val nx = x + cos(a) * rr; val ny = y + sin(a) * rr
                p.line(px, py, nx, ny, palCol(pal, i / 80f + ring * 0.5f), 5f); px = nx; py = ny
            }
        }
        5 -> for (i in 0 until 22) {
            val k = (t * 0.8f + noise(i, n)) % 1f
            val a = noise(i, n + 5) * tp
            dot(p, x, y, r, a, r + 8 + k * 42, Col.alpha(palCol(pal, noise(i, 2)), 1 - k), 6f * (1 - k) + 1.5f)
        }
        6 -> {
            val head = (t * 3f).toInt() % 14
            for (i in 0 until 12) p.arc(x, y, r + 14, i * 30f - 90f, 26f, Col.alpha(palCol(pal, i / 12f), if (i <= head) 1f else 0.12f), 16f)
        }
        7 -> for (arm in 0 until 3) for (j in 0 until 22) {
            val a = arm * tp / 3 + j * 0.13f + t * 1.5f * dir
            dot(p, x, y, r, a, r + 8 + j * 1.6f, Col.alpha(palCol(pal, j / 22f), j / 22f), 2.5f + j * 0.2f)
        }
        8 -> for (poly in 0..1) {
            val sides = 5 + poly
            val rot = t * (0.8f + poly * 0.4f) * dir * (if (poly == 0) 1 else -1)
            val rr = r + 20 + poly * 12
            for (i in 0 until sides) {
                val a1 = rot + i * tp / sides; val a2 = rot + (i + 1) * tp / sides
                p.line(x + cos(a1) * rr, y + sin(a1) * rr, x + cos(a2) * rr, y + sin(a2) * rr, palCol(pal, i / sides.toFloat() + poly * 0.5f), 5f)
                p.circle(x + cos(a1) * rr, y + sin(a1) * rr, 5f, Col.WHITE)
            }
        }
        else -> for (ring in 0..1) for (i in 0 until 36) {
            val on = (i + (t * 6f).toInt() + ring) % 2 == 0
            dot(p, x, y, r, i * tp / 36, r + 10 + ring * 14, Col.alpha(palCol(pal, i / 36f + ring * 0.5f), if (on) 1f else 0.15f), 5f)
        }
    }
}
private fun drawLensExtra(p: Painter, env: Env, style: Int, x: Float, y: Float, r: Float, n: Int, t: Float) {
    if (style >= 30) { drawGen(p, env, style, x, y, r, n, t); return }
    val tp = 2 * PI.toFloat()
    when (style) {
        11 -> for (i in 0 until 48) dot(p, x, y, r, i * tp / 48, r + 16, hsv((i / 48f + t * 0.3f) % 1f), 7f)
        12 -> for (i in 0 until 40) {
            val head = (t * 14f + n * 20) % 40
            val d = ((head - i) % 40 + 40) % 40
            val c = lensCol(env, i / 40f)
            dot(p, x, y, r, i * tp / 40, r + 16, if (d < 10) Col.alpha(c, 1f - d / 10f) else Col.alpha(c, 0.12f), if (d < 1) 10f else 7f)
        }
        13 -> {
            val k = 0.55f + 0.25f * sin(t * 3f)
            p.circle(x, y, r, Col.alpha(lensCol(env, 0f), k))
            for (i in 0 until 36) dot(p, x, y, r, i * tp / 36, r + 12, hsv((i / 36f + t * 0.4f) % 1f), 8f)
        }
        14 -> {
            val k = 0.5f + 0.5f * sin(t * 2.2f)
            for (i in 0 until 36) p.arc(x, y, r + 14, i * 10f, 10.5f, hsv((i / 36f + t * 0.15f) % 1f), 8f + 14f * k)
        }
        15 -> {
            for (i in 0 until 3) p.arc(x, y, r + 10, t * 120 + i * 120f, 80f, lensCol(env, i / 3f), 10f)
            for (i in 0 until 3) p.arc(x, y, r + 28, -t * 160 + i * 120f, 80f, lensCol(env, 0.5f + i / 3f), 10f)
        }
        16 -> for (i in 0 until 16) p.arc(x, y, r + 16, t * 70 + i * 22.5f, 13f, lensCol(env, i / 16f), 14f)
        17 -> for (i in 0 until 60) {
            val v = 0.5f + 0.5f * sin(t * 4f - i * 0.35f)
            p.arc(x, y, r + 14, i * 6f, 6.5f, Col.alpha(lensCol(env, i / 60f), 0.1f + 0.9f * v), 8f + 10f * v)
        }
        18 -> {
            val on = (t * 5f).toInt() % 2 == 0
            val a = if (on) 0f else 180f
            p.arc(x, y, r + 14, a + 90, 180f, Col.alpha(Col.RED, if (on) 1f else 0.15f), 18f)
            p.arc(x, y, r + 14, a + 270, 180f, Col.alpha(Col.BLUE, if (on) 0.15f else 1f), 18f)
        }
        19 -> {
            val fl = if (sin(t * 23f + n) > 0.93f) 0.6f else 1f
            val c = lensCol(env, 0f)
            p.circle(x, y, r + 14, Col.alpha(c, 0.12f * fl), 34f)
            p.circle(x, y, r + 14, Col.alpha(c, 0.3f * fl), 20f)
            p.circle(x, y, r + 14, Col.alpha(Col.WHITE, 0.95f * fl), 5f)
        }
        20 -> for (i in 0 until 40) {
            val k = (t * 1.6f + noise(i, n + 9)) % 1f
            val a = i * tp / 40
            val col = if (k < 0.4f) Col.YELLOW else if (k < 0.7f) Col.ORANGE else Col.RED
            dot(p, x, y, r, a, r + 6 + k * 34, Col.alpha(col, 1 - k), 9f * (1 - k) + 2f)
        }
        21 -> for (i in 0 until 12) {
            val a = i * tp / 12
            val v = (0.5f + 0.5f * sin(t * 3f + i * 1.7f)).coerceIn(0f, 1f)
            val cx = x + cos(a) * (r + 18); val cy = y + sin(a) * (r + 18)
            val c = Col.alpha(lensCol(env, i / 12f), 0.3f + 0.7f * v); val l = 6f + 14f * v
            p.line(cx - l, cy, cx + l, cy, c, 4f); p.line(cx, cy - l, cx, cy + l, c, 4f)
            p.circle(cx, cy, 4f, Col.WHITE)
        }
        22 -> {
            val seg = 72
            var px = x + (r + 14); var py = y
            val c = lensCol(env, 0f)
            val seed = (t * 12).toInt()
            for (i in 1..seg) {
                val a = i * tp / seg
                val j = if (i == seg) 0f else (noise(i, seed + n * 50) - 0.5f) * 22f
                val nx = x + cos(a) * (r + 14 + j); val ny = y + sin(a) * (r + 14 + j)
                p.line(px, py, nx, ny, c, 4f)
                p.line(px, py, nx, ny, Col.alpha(Col.WHITE, 0.7f), 1.5f)
                px = nx; py = ny
            }
        }
        23 -> for (i in 0 until 40) {
            val head = (t * 12f) % 40
            val d1 = ((head - i) % 40 + 40) % 40
            val d2 = ((i - (40 - head)) % 40 + 40) % 40
            val v = maxOf(if (d1 < 8) 1f - d1 / 8f else 0f, if (d2 < 8) 1f - d2 / 8f else 0f)
            dot(p, x, y, r, i * tp / 40, r + 16, Col.alpha(lensCol(env, i / 40f), 0.12f + 0.88f * v), 7f + 3f * v)
        }
        24 -> {
            val ph = (t * 1.1f) % 1f
            val b = if (ph < 0.12f) ph / 0.12f else if (ph < 0.25f) 1f - (ph - 0.12f) / 0.13f
                else if (ph < 0.37f) (ph - 0.25f) / 0.12f * 0.8f else if (ph < 0.55f) 0.8f * (1f - (ph - 0.37f) / 0.18f) else 0f
            p.circle(x, y, r + 12 + b * 12, Col.alpha(lensCol(env, 0f), 0.25f + 0.75f * b), 8f + 10f * b)
        }
        25 -> for (i in 0 until 24) {
            val f = (t * 6f + noise(i, n)).toInt()
            dot(p, x, y, r, i * tp / 24, r + 16, hsv(noise(i, f + n * 7)), 9f)
        }
        26 -> {
            val seg = 90
            var px = x + (r + 16 + 8 * sin(t * 4f)); var py = y
            for (i in 1..seg) {
                val a = i * tp / seg
                val rr = r + 16 + 9 * sin(a * 8 + t * 4f)
                val nx = x + cos(a) * rr; val ny = y + sin(a) * rr
                p.line(px, py, nx, ny, lensCol(env, i / seg.toFloat()), 6f)
                px = nx; py = ny
            }
        }
        27 -> {
            val k = (t * 0.35f + n * 0.5f) % 2f
            val fill = if (k < 1f) k else 2f - k
            p.arc(x, y, r + 14, 0f, 360f, Col.alpha(Col.WHITE, 0.1f), 14f)
            if (k < 1f) p.arc(x, y, r + 14, -90f, 360f * fill, lensCol(env, 0f), 14f)
            else p.arc(x, y, r + 14, -90f + 360f * (1 - fill), 360f * fill, lensCol(env, 0f), 14f)
        }
        28 -> {
            val sec = (t * 4f).toInt() % 60
            for (i in 0 until 60) {
                val a = i * tp / 60 - PI.toFloat() / 2
                val big = i % 5 == 0
                val on = i == sec
                val r1 = r + 8; val r2 = r + (if (big) 26 else 18) + (if (on) 8 else 0)
                p.line(x + cos(a) * r1, y + sin(a) * r1, x + cos(a) * r2, y + sin(a) * r2,
                    if (on) lensCol(env, 0f) else Col.alpha(Col.WHITE, if (big) 0.7f else 0.35f), if (big) 5f else 3f)
            }
        }
        else -> {
            for (i in 0 until 36) p.arc(x, y, r + 10, i * 10f + t * 100, 10.5f, hsv((i / 36f + t * 0.2f) % 1f), 9f)
            for (i in 0 until 36) p.arc(x, y, r + 26, -i * 10f - t * 140, 10.5f, hsv((i / 36f - t * 0.2f + 0.5f) % 1f), 9f)
        }
    }
}

val CONTROL_MODES = listOf("Butonlar (kendiliğinden gizlenir)", "Butonlar hep görünsün", "Yalnızca kaydırma")

fun drawLenses(p: Painter, env: Env, style: Int) {
    if (style <= 0) return
    val (x, y1, y2) = Panel.lenses(env)
    val r = Panel.lensRadius(env)
    val t = env.uptime() / 1000f
    for ((n, y) in floatArrayOf(y1, y2).withIndex()) {
        when (style) {
            1 -> p.circle(x, y, r + 8, env.accent, 8f)
            2 -> for (i in 0..2) {
                val k = (t * 0.7f + i / 3f) % 1f
                p.circle(x, y, r + k * 34, Col.alpha(env.accent, 1 - k), 6f)
            }
            3 -> for (i in 0 until 36) p.arc(x, y, r + 12, i * 10f + t * 90, 10.5f, hsv(i / 36f), 14f)
            4 -> {
                p.circle(x, y, r + 30, Col.WHITE, 40f)
                val a = t * 1.7f + n * 0.3f
                p.circle(x + cos(a) * (r + 24), y + sin(a * 0.8f) * (r + 24), 20f, Col.BG)
            }
            5 -> for (i in 0 until 12) p.arc(x, y, r + 14, t * 160 - i * 12 + n * 180, 12f, Col.alpha(Col.GREEN, 1 - i / 12f), 18f)
            6 -> for (i in 0 until 6) {
                val a = t * (1.5f + n * 0.4f) + i * PI.toFloat() / 3
                p.circle(x + cos(a) * (r + 18), y + sin(a) * (r + 18), 10f, Col.ACCENTS[i % 7])
            }
            7 -> {
                val b = env.battery()
                p.arc(x, y, r + 12, 0f, 360f, Col.DARK, 12f)
                p.arc(x, y, r + 12, -90f, b.level * 3.6f, if (b.charging) Col.GREEN else env.accent, 12f)
            }
            8 -> {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = env.now() }
                val frac = if (n == 0) (c.get(java.util.Calendar.HOUR) * 60 + c.get(java.util.Calendar.MINUTE)) / 720f
                else (c.get(java.util.Calendar.MINUTE) * 60 + c.get(java.util.Calendar.SECOND)) / 3600f
                p.arc(x, y, r + 12, 0f, 360f, Col.DARK, 12f)
                p.arc(x, y, r + 12, -90f, frac * 360, env.accent, 12f)
            }
            9 -> {
                val s = env.spectrum()
                for (i in 0 until 32) {
                    val v = s?.getOrNull((i + n * 7) % s.size) ?: (0.3f + 0.3f * sin(t * 6 + i))
                    val a = i * PI.toFloat() / 16
                    p.line(x + cos(a) * (r + 6), y + sin(a) * (r + 6), x + cos(a) * (r + 8 + v * 34), y + sin(a) * (r + 8 + v * 34), hsv(i / 32f), 7f)
                }
            }
            10 -> for (i in 0 until 14) {
                val k = (t * 1.3f + noise(i, n)) % 1f
                val a = noise(i, n + 3) * 2 * PI.toFloat()
                p.circle(x + cos(a) * (r + 6 + k * 36), y + sin(a) * (r + 6 + k * 36), 6 * (1 - k) + 1, Col.alpha(Col.YELLOW, 1 - k))
            }
            else -> drawLensExtra(p, env, style, x, y, r, n, t)
        }
    }
}

/**
 * Panelin tamamını yönetir: sayfalar, "‹ Menü ›" çubuğu, geçişler, rutin ve üstte çıkan
 * ekranlar (arama, şarj, bildirim). Bütün koordinatlar panel koordinatıdır (976×596).
 */
class Deck(val pages: List<Page>, private val persist: Boolean = true) {
    private var current: Page = pages.first()
    private var previous: Page? = null
    private var menu = false
    /** Mini başlatıcıda alttan yukarı çekince çıkan Geri / Ana menü çubuğunun kapanma zamanı. */
    private var navUntil = 0L
    private var category: String? = null
    private var menuFirst = 0
    private var active = false

    private var enteredAt = -100_000L
    private var touchedAt = -100_000L
    private var shownBarAt = -100_000L
    private var transition = 0
    private var forward = true
    private var animating = false
    private var routineAt = 0

    private var wasCharging: Boolean? = null
    private var chargeUntil = 0L
    private var chargeText = ""
    private var seenNote = ""
    private var banner: Note? = null
    private var bannerUntil = 0L
    private val callScreen = CallScreen()
    private var inCall = false
    private var musicFrom: String? = null
    private var wasPlaying = false
    private var mediaCheck = 0L
    private val chargeOverlay = ChargePage()

    val page get() = current
    val inMenu get() = menu
    val lastTouch get() = touchedAt
    val fps: Int get() = when {
        animating -> 60
        inCall -> 20
        chargeUntil > 0 -> 30
        else -> maxOf(if (menu) 1 else current.fps, lensFps, if (banner != null) 10 else 1)
    }
    private var lensFps = 1
    private var lensStyle = 0
    val needs: Set<Need> get() {
        val page = if (menu) emptySet() else current.needs
        return page +
            (if (chargeUntil > 0) setOf(Need.TILT) else emptySet()) +
            (if (lensStyle == LENS_STYLES.indexOf("Ses halkası")) setOf(Need.AUDIO) else emptySet())
    }

    private fun enabled(env: Env): List<Page> {
        val off = env.get("kapali", "").split(',').toSet()
        // Müzik ışık gösterisi yalnızca müzik çalarken veya elle açılınca gösterilir.
        val music = persist && !wasPlaying
        return pages.filter { it.id !in off && !(music && it.id == "ekolayzer" && it !== current) }.ifEmpty { pages }
    }

    fun find(id: String) = pages.firstOrNull { it.id == id }

    /** Rutin: "kimlik:saniye,..." */
    private fun routine(env: Env): List<Pair<Page, Int>> = env.get("rutin", "").split(',').mapNotNull {
        val page = find(it.substringBefore(':')) ?: return@mapNotNull null
        page to (it.substringAfter(':', "10").toIntOrNull() ?: 10)
    }

    private fun routineOn(env: Env) = env.getInt("rutin.acik", 0) == 1 && routine(env).isNotEmpty()
    private fun auto(env: Env) = routineOn(env) || env.getInt("oto", 0) > 0

    fun start(env: Env) {
        if (active) return
        val saved = env.get("sayfa", "")
        current = pages.firstOrNull { it.id == saved } ?: enabled(env).first()
        active = true
        shownBarAt = env.uptime()
        current.enter(env)
    }

    fun stop(env: Env) {
        if (!active) return
        current.leave(env)
        active = false
    }

    fun open(page: Page, env: Env) {
        if (page !== current) {
            current.leave(env)
            previous = current
            enteredAt = env.uptime()
            val choice = pick(env, "gecis.tur", TRANSITIONS.size - 1, 0) + 1
            transition = if (env.getInt("gecis.acik", 1) == 1) choice else 0
        }
        current = page
        menu = false
        if (persist) env.put("sayfa", page.id)
        page.enter(env)
    }

    fun step(delta: Int, env: Env) {
        val list = enabled(env)
        val i = list.indexOf(current).coerceAtLeast(0)
        forward = delta >= 0
        open(list[Math.floorMod(i + delta, list.size)], env)
    }

    private fun autoAdvance(env: Env) {
        if (menu || inCall || !persist || musicFrom != null) return
        val idle = env.uptime() - maxOf(enteredAt, touchedAt)
        if (routineOn(env)) {
            val list = routine(env)
            val here = list.getOrNull(routineAt)?.takeIf { it.first === current }
            // Elle başka sayfaya geçildiyse 20 saniye sonra rutine dönülür.
            if (here != null && idle < here.second * 1000L) return
            if (here == null && env.uptime() - touchedAt < 20_000) return
            routineAt = if (env.getInt("rutin.rastgele", 0) == 1) (noise((env.uptime() / 100).toInt(), 7) * 9973).toInt() % list.size
            else if (here == null) 0 else (routineAt + 1) % list.size
            forward = true
            open(list[routineAt].first, env)
            return
        }
        val seconds = env.getInt("oto", 0)
        if (seconds > 0 && idle >= seconds * 1000L) step(1, env)
    }

    /** Şarj, bildirim ve arama gibi üstte çıkan şeyleri izler. */
    /** Çizim olmasa da (arka ekran kapalıyken) müzik başlangıcını yakalamak için. */
    fun poll(env: Env) = watch(env)

    private fun watch(env: Env) {
        val battery = env.battery()
        val before = wasCharging
        if (persist && before != null && before != battery.charging && env.getInt("sarj.acik", 1) == 1) {
            chargeText = if (battery.charging) "Şarja takıldı" else "Şarjdan çıkarıldı"
            val seconds = if (battery.charging) env.getInt("sarj.sure", 12) else 4
            chargeUntil = if (seconds == 0) Long.MAX_VALUE else env.uptime() + seconds * 1000L
        }
        if (!battery.charging && chargeUntil == Long.MAX_VALUE) chargeUntil = 0
        wasCharging = battery.charging
        if (chargeUntil > 0 && env.uptime() >= chargeUntil) chargeUntil = 0

        val newest = env.notifications()?.firstOrNull()
        val id = newest?.let { it.key + it.time } ?: ""
        if (newest != null && id != seenNote) {
            if (seenNote.isNotEmpty() && env.getInt("bildirim.acilir", 1) == 1) {
                banner = newest
                bannerUntil = env.uptime() + env.getInt("bildirim.sure", 6) * 1000L
            }
            seenNote = id
        } else if (newest == null) seenNote = "-"
        if (banner != null && env.uptime() >= bannerUntil) banner = null

        inCall = persist && env.getInt("arama.acik", 1) == 1 && env.call() != null

        // Müzik başlayınca ışık gösterisine geç, bitince eski sayfaya dön.
        if (persist && env.getInt("muzik.oto", 1) == 1 && env.uptime() - mediaCheck > 1000) {
            mediaCheck = env.uptime()
            val playing = env.media()?.playing == true
            if (playing && !wasPlaying && current.id != "ekolayzer" && !inCall) {
                musicFrom = current.id
                find("ekolayzer")?.let { open(it, env) }
            } else if (!playing && wasPlaying) {
                val back = musicFrom
                musicFrom = null
                if (back != null && current.id == "ekolayzer") find(back)?.let { open(it, env) }
            }
            wasPlaying = playing
        }
    }

    private fun barVisible(env: Env): Boolean {
        if (menu) return true
        return when (env.getInt("kontrol", 0)) {
            1 -> !auto(env) || env.uptime() - shownBarAt < 4000
            2 -> false
            // Kendiliğinden gizlenir; gösteri modunda yalnızca dokunuşla çıkar.
            else -> env.uptime() - maxOf(shownBarAt, if (auto(env)) -100_000L else enteredAt) < env.getInt("buton.sure", 4) * 1000L
        }
    }

    private fun barButtons(env: Env): List<Button> {
        val x = Panel.pageX(env)
        return listOf(Button(x, 508f, 180f, 76f), Button(x + 196, 508f, 248f, 76f), Button(x + 460, 508f, 180f, 76f))
    }

    private fun fullScreen(env: Env, page: Page) = page.alwaysFull || (page.full && env.getInt("tam", 1) == 1)

    private fun render(p: Painter, env: Env, page: Page) {
        p.save()
        if (fullScreen(env, page)) {
            page.vw = Panel.W; page.vh = Panel.H
            page.inset = if (Panel.cameraRight(env)) 0f else Panel.inset(env)
            if (Panel.cameraRight(env)) page.vw = Panel.W - Panel.inset(env)
            page.draw(p, env)
        } else {
            page.vw = Page.W; page.vh = Page.H; page.inset = 0f
            p.translate(Panel.pageX(env), Panel.PAGE_Y)
            p.clip(-4f, -4f, Page.W + 8, Page.H + 8)
            page.draw(p, env)
        }
        p.restore()
    }

    private fun drawPages(p: Painter, env: Env) {
        val k = ((env.uptime() - enteredAt) / env.getInt("gecis.ms", 550).coerceIn(200, 1500).toFloat()).coerceIn(0f, 1f)
        val old = previous
        animating = transition != 0 && old != null && k < 1f
        if (!animating) { previous = null; render(p, env, current); return }
        // Yumuşak giriş ve çıkış.
        val e = if (k < 0.5f) 4 * k * k * k else 1 - (-2 * k + 2) * (-2 * k + 2) * (-2 * k + 2) / 2
        val w = Panel.W
        val h = Panel.H
        val side = if (forward) 1 else -1
        fun at(page: Page, alpha: Float = 1f, move: () -> Unit = {}) {
            if (alpha <= 0.01f) return
            p.save()
            if (alpha < 0.99f) p.fade(alpha)
            move()
            render(p, env, page)
            if (alpha < 0.99f) p.restore()
            p.restore()
        }
        when (transition) {
            1 -> { at(old!!) { p.translate(-e * w * side, 0f) }; at(current) { p.translate((1 - e) * w * side, 0f) } }
            2 -> { at(old!!) { p.translate(0f, -e * h) }; at(current) { p.translate(0f, (1 - e) * h) } }
            3 -> { at(old!!, 1 - e); at(current, e) }
            4 -> { at(old!!, 1 - e) { p.scale(1 + e * 0.35f, 1 + e * 0.35f, w / 2, h / 2) }; at(current, e) { p.scale(0.65f + e * 0.35f, 0.65f + e * 0.35f, w / 2, h / 2) } }
            5 -> if (e < 0.5f) at(old!!) { p.scale(1 - e * 2, 1f, w / 2, h / 2) } else at(current) { p.scale(e * 2 - 1, 1f, w / 2, h / 2) }
            6 -> { at(old!!, 1 - e) { p.rotate(e * 90 * side, w / 2, h) }; at(current, e) { p.rotate((e - 1) * 90 * side, w / 2, h) } }
            7 -> {
                val closing = e < 0.5f
                at(if (closing) old!! else current)
                val c = if (closing) e * 2 else 2 - e * 2
                p.rect(0f, 0f, w / 2 * c, h, env.accent); p.rect(w - w / 2 * c, 0f, w / 2 * c, h, env.accent)
            }
            8 -> { at(current); for (i in 0 until 9) p.rect(0f, i * h / 9, w, h / 9 * (1 - e), Col.BG) }
            9 -> { at(current); for (x in 0 until 25) for (y in 0 until 15) if (noise(x, y) > e) p.rect(x * 40f, y * 40f, 40f, 40f, Col.BG) }
            else -> at(current) { p.translate(0f, -h * kotlin.math.abs(cos(k * 7.85f)) * (1 - k) * (1 - k)) }
        }
    }

    private fun items(env: Env): List<String> =
        category?.let { c -> enabled(env).filter { it.category == c }.map { it.title } }
            ?: enabled(env).map { it.category }.distinct()

    private fun cell(env: Env, i: Int) = Button(Panel.pageX(env) + 6 + (i % 2) * 318f, 80f + (i / 2) * 104f, 310f, 94f)

    private fun drawMenu(p: Painter, env: Env) {
        val x = Panel.pageX(env)
        val all = items(env)
        p.text(category ?: "Kategoriler", x + Page.W / 2, 44f, 34f, Col.WHITE, bold = true)
        if (category != null) p.text("‹ geri", x + 14, 44f, 28f, env.accent, Align.LEFT)
        if (all.size > 8) p.text("${menuFirst / 8 + 1}/${(all.size + 7) / 8} ↕", x + Page.W - 14, 44f, 26f, Col.GRAY, Align.RIGHT)
        for ((i, label) in all.drop(menuFirst).take(8).withIndex()) {
            cell(env, i).draw(p, fit(p, label, 30f, 290f, true), Col.DARK, Col.WHITE, 30f)
        }
    }

    private fun scrollMenu(delta: Int, env: Env) {
        val n = items(env).size
        menuFirst = (menuFirst + delta).coerceIn(0, maxOf(0, (n - 1) / 8 * 8))
    }

    private fun openMenu() { menu = true; category = null; menuFirst = 0 }

    private val iceBadge = Button(0f, 0f, 120f, 56f)
    private fun badge(env: Env) = Button(Panel.pageX(env) + Page.W - 124, 10f, iceBadge.w, iceBadge.h)
    private fun badgeVisible(env: Env) =
        env.getInt("ice.kilit", 0) == 1 && env.isLocked() && current.id != "acil" && !menu

    fun draw(p: Painter, env: Env) {
        // OLED yanma önleyici: bütün görüntü dakikada bir birkaç piksel kayar.
        if (env.getInt("oled.kaydir", 0) == 1) {
            val m = env.now() / 60000
            p.save(); p.translate(((m * 7) % 9 - 4).toFloat(), ((m * 5) % 7 - 3).toFloat())
            drawNow(p, env)
            p.restore()
        } else drawNow(p, env)
    }

    private fun drawNow(p: Painter, env: Env) {
        watch(env)
        pages.forEach { if (it !== current || menu) it.background(env) }
        autoAdvance(env)
        p.rect(0f, 0f, Panel.W, Panel.H, Col.BG)
        val x = Panel.pageX(env)
        if (inCall) {
            animating = false
            p.save(); p.translate(x, Panel.PAGE_Y); callScreen.draw(p, env); p.restore()
            drawLenses(p, env, 2)
            return
        }
        val style = pick(env, "lens.sus", LENS_STYLES.size)
        lensFps = if (style == 0) 1 else 24
        lensStyle = style
        val covered = !menu && fullScreen(env, current)
        if (menu) { animating = false; drawMenu(p, env) } else drawPages(p, env)
        val lensMode = env.getInt("lens.tam", 0)
        if (when (lensMode) { 1 -> true; 2 -> covered; else -> !covered }) drawLenses(p, env, style)

        if (chargeUntil > 0) {
            chargeOverlay.vw = Panel.W; chargeOverlay.vh = Panel.H
            chargeOverlay.inset = if (Panel.cameraRight(env)) 0f else Panel.inset(env)
            p.rect(0f, 0f, Panel.W, Panel.H, Col.BG)
            chargeOverlay.drawCharge(p, env, chargeText)
            return
        }
        banner?.let { n ->
            p.rect(x, 12f, Page.W, 132f, 0xF22C2C2E.toInt(), 32f)
            val icon = p.icon("app:${n.pkg}", x + 20, 40f, 76f)
            val tx = x + if (icon) 116 else 30
            p.text(fit(p, "${n.app} · ${n.title}", 30f, x + Page.W - 20 - tx, true), tx, 54f, 30f, env.accent, Align.LEFT, bold = true)
            p.text(fit(p, n.text, 30f, x + Page.W - 20 - tx), tx, 104f, 30f, Col.WHITE, Align.LEFT)
        }
        if (badgeVisible(env)) badge(env).draw(p, "ACİL", Col.RED, Col.WHITE, 28f)
        if (navActive(env)) {
            val (b, h) = navButtons(env)
            p.rect(b.x - 14, b.y - 10, h.x + h.w - b.x + 28, b.h + 20, 0xEE1C1C1E.toInt(), 44f)
            b.draw(p, "◀", Col.alpha(Col.WHITE, 0.16f), Col.WHITE, 40f)
            h.draw(p, "⌂", Col.alpha(Col.WHITE, 0.16f), env.accent, 40f)
        }
        if (barVisible(env)) {
            val (prev, home, next) = barButtons(env)
            val back = if (covered) 0xB8000000.toInt() else Col.alpha(Col.WHITE, 0.12f)
            prev.draw(p, "‹", back, Col.WHITE, 52f)
            next.draw(p, "›", back, Col.WHITE, 52f)
            home.draw(p, if (menu) "Kapat" else fit(p, current.title, 26f, 220f, true), back, env.accent, 26f)
        }
    }

    private fun navActive(env: Env) = !menu && current.id == "launcher" && env.uptime() < navUntil

    private fun navButtons(env: Env): Pair<Button, Button> {
        val cx = Panel.W / 2 + (if (Panel.cameraRight(env)) 0f else Panel.inset(env) / 2)
        return Button(cx - 150, 508f, 140f, 70f) to Button(cx + 10, 508f, 140f, 70f)
    }

    fun tap(x: Float, y: Float, env: Env) {
        if (navActive(env)) {
            val (b, h) = navButtons(env)
            navUntil = 0
            touchedAt = env.uptime()
            if (b.hit(x, y)) { step(-1, env); return }
            if (h.hit(x, y)) { openMenu(); return }
        }
        val visible = barVisible(env)
        touchedAt = env.uptime()
        val px = x - Panel.pageX(env)
        if (inCall) { callScreen.tap(px, y - Panel.PAGE_Y, env); return }
        if (chargeUntil > 0) { chargeUntil = 0; return }
        banner?.let { n ->
            if (y < 150) {
                banner = null
                (find("bildirim") as? NotificationsPage)?.let { page -> open(page, env); page.show(n) }
                return
            }
        }
        if (badgeVisible(env) && badge(env).hit(x, y)) { find("acil")?.let { open(it, env) }; return }
        val mode = env.getInt("kontrol", 0)
        if (visible) {
            val (prev, home, next) = barButtons(env)
            when {
                home.hit(x, y) -> { shownBarAt = env.uptime(); if (menu) menu = false else openMenu(); return }
                prev.hit(x, y) -> { shownBarAt = env.uptime(); if (menu) scrollMenu(-8, env) else step(-1, env); return }
                next.hit(x, y) -> { shownBarAt = env.uptime(); if (menu) scrollMenu(8, env) else step(1, env); return }
            }
        } else if (mode != 2 && !menu) {
            // Gizli çubuk: alt kenara veya gösteri sırasında herhangi bir yere ilk dokunuş yalnızca çubuğu getirir.
            shownBarAt = env.uptime()
            if (y >= 490 || auto(env)) return
        }
        if (menu) {
            if (y < 74) { category = null; menuFirst = 0; return }
            val all = items(env)
            val i = (0 until 8).firstOrNull { cell(env, it).hit(x, y) } ?: return
            val label = all.getOrNull(menuFirst + i) ?: return
            val c = category
            if (c == null) { category = label; menuFirst = 0 }
            else open(enabled(env).first { it.category == c && it.title == label }, env)
            return
        }
        if (fullScreen(env, current)) current.tap(x, y, env) else current.tap(px, y - Panel.PAGE_Y, env)
    }

    fun longPress(x: Float, y: Float, env: Env) {
        touchedAt = env.uptime()
        if (menu || inCall) return
        // Kamera bölgesine basılı tutmak menüyü açar.
        val onCamera = if (Panel.cameraRight(env)) x > Panel.W - Panel.inset(env) else x < Panel.inset(env)
        if (onCamera) { openMenu(); return }
        if (fullScreen(env, current)) current.longPress(x, y, env)
        else current.longPress(x - Panel.pageX(env), y - Panel.PAGE_Y, env)
    }

    fun pinch(out: Boolean, env: Env) {
        if (menu || inCall) return
        touchedAt = env.uptime()
        current.pinch(out, env)
    }

    private fun dragTarget(x: Float, y: Float, env: Env): Boolean {
        if (menu || inCall || !current.usesDrag) return false
        val edge = y > 500 || (if (Panel.cameraRight(env)) x > Panel.W - Panel.inset(env) else x < Panel.inset(env) && !fullScreen(env, current))
        return !edge
    }

    /** Parmak sürüklenirken; sayfa akıcı kaydırma istiyorsa true döner. [dx],[dy] panel birimidir. */
    fun drag(x: Float, y: Float, dx: Float, dy: Float, env: Env): Boolean {
        if (!dragTarget(x, y, env)) return false
        touchedAt = env.uptime()
        current.drag(dx, dy, env)
        return true
    }

    fun fling(x: Float, y: Float, vx: Float, vy: Float, env: Env): Boolean {
        if (!dragTarget(x, y, env)) return false
        touchedAt = env.uptime()
        current.fling(vx, vy, env)
        return true
    }

    /** [x], [y] kaydırmanın başladığı nokta. */
    fun swipe(dir: Dir, x: Float, y: Float, env: Env) {
        touchedAt = env.uptime()
        if (inCall) return
        chargeUntil = 0
        if (menu) {
            when (dir) {
                Dir.UP -> scrollMenu(8, env)
                Dir.DOWN -> scrollMenu(-8, env)
                Dir.RIGHT -> if (category != null) category = null else menu = false
                Dir.LEFT -> menu = false
            }
            return
        }
        // Alt kenardan veya kamera bölgesinden başlayan kaydırma her sayfada gezinir.
        val edge = y > 490 || (if (Panel.cameraRight(env)) x > Panel.W - Panel.inset(env) else x < Panel.inset(env))
        if (current.id == "launcher" && y > 490 && dir == Dir.UP) { navUntil = env.uptime() + 5000; return }
        if (current.usesSwipe && !edge) { current.swipe(dir, env); return }
        when (dir) {
            Dir.LEFT -> step(1, env)
            Dir.RIGHT -> step(-1, env)
            Dir.UP -> openMenu()
            Dir.DOWN -> find("kontrolpaneli")?.let { open(it, env) }
        }
    }
}
