package com.gokhan.arkaekran.core

/** Çizim yüzeyi. Android'de Canvas, önizleme aracında java.awt ile uygulanır. */
interface Painter {
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, radius: Float = 0f, stroke: Float = 0f)
    fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float = 0f)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float = 3f)
    /** Açı derece cinsinden, 0 = saat 3 yönü, saat yönünde artar. */
    fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float, color: Int, width: Float)
    fun poly(points: FloatArray, color: Int)
    /** [y] yazının dikey ortasıdır. */
    fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align = Align.CENTER, bold: Boolean = false)
    fun textWidth(s: String, size: Float, bold: Boolean = false): Float
    fun save()
    fun restore()
    fun translate(dx: Float, dy: Float)
    fun scale(sx: Float, sy: Float, px: Float, py: Float)
    fun rotate(degrees: Float, px: Float, py: Float)
    /** Kullanıcının seçtiği fotoğrafı alanı dolduracak şekilde çizer; yoksa false. */
    fun photo(x: Float, y: Float, w: Float, h: Float): Boolean = false
}

enum class Align { LEFT, CENTER, RIGHT }
enum class Dir { LEFT, RIGHT, UP, DOWN }

/** Sayfanın açıkken ihtiyaç duyduğu donanım. */
enum class Need { TILT, COMPASS, STEPS, SPEED, LIGHT }

data class Battery(val level: Int, val charging: Boolean, val tempC: Float, val volt: Float)
data class Note(val app: String, val title: String, val text: String, val time: Long)
data class Media(val title: String, val artist: String, val playing: Boolean)
data class SystemStats(val ramUsed: Long, val ramTotal: Long, val diskUsed: Long, val diskTotal: Long, val uptimeMs: Long)

/** Telefonla ilgili her şey bunun arkasında; çekirdek Android'i tanımaz. */
interface Env {
    /** Duvar saati (ms). */
    fun now(): Long
    /** Cihaz açıldığından beri geçen süre (ms); kronometre ve oyunlar bunu kullanır. */
    fun uptime(): Long
    val accent: Int
    fun battery(): Battery
    fun stats(): SystemStats
    fun notifications(): List<Note>?
    fun media(): Media?
    fun mediaCommand(cmd: String)
    /** Eğim (derece): x sağa-sola, y ileri-geri. */
    fun tilt(): Pair<Float, Float>?
    fun heading(): Float?
    fun steps(): Int?
    fun speedKmh(): Float?
    fun lux(): Float?
    fun get(key: String, def: String): String
    fun put(key: String, value: String)
    fun vibrate(ms: Long)
    fun torch(on: Boolean)
    fun volume(delta: Int): Int
    fun openCamera()
}

fun Env.getInt(key: String, def: Int) = get(key, def.toString()).toIntOrNull() ?: def
fun Env.putInt(key: String, v: Int) = put(key, v.toString())

/** Arka ekranda tek bir "uygulama". Alan [W]×[H] mantıksal birimdir. */
abstract class Page(val id: String, val title: String, val category: String) {
    /** Saniyede kaç kez yeniden çizilsin. */
    open val fps: Int get() = 1
    /** true ise kaydırmalar sayfaya gider; sayfa değiştirmek için alttaki oklar kullanılır. */
    open val usesSwipe: Boolean get() = false
    open val needs: Set<Need> get() = emptySet()
    /** true ise birkaç saniye dokunulmayınca alttaki çubuk gizlenir. */
    open val immersive: Boolean get() = false
    open fun enter(env: Env) {}
    open fun leave(env: Env) {}
    /** Sayfa görünmese de çalışır (zamanlayıcı alarmı gibi). */
    open fun background(env: Env) {}
    abstract fun draw(p: Painter, env: Env)
    open fun tap(x: Float, y: Float, env: Env) {}
    open fun longPress(x: Float, y: Float, env: Env) {}
    open fun swipe(dir: Dir, env: Env) {}

    companion object {
        const val W = 640f
        const val H = 480f
    }
}

object Col {
    val BG = 0xFF000000.toInt()
    val WHITE = 0xFFF5F5F7.toInt()
    val GRAY = 0xFF8E8E93.toInt()
    val DARK = 0xFF1C1C1E.toInt()
    val RED = 0xFFFF453A.toInt()
    val GREEN = 0xFF32D74B.toInt()
    val BLUE = 0xFF0A84FF.toInt()
    val YELLOW = 0xFFFFD60A.toInt()
    val ORANGE = 0xFFFF9F0A.toInt()
    val PURPLE = 0xFFBF5AF2.toInt()
    val CYAN = 0xFF64D2FF.toInt()
    val PINK = 0xFFFF375F.toInt()
    val ACCENTS = intArrayOf(ORANGE, BLUE, GREEN, PURPLE, PINK, CYAN, YELLOW, WHITE)
    fun alpha(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
}

/** Dokunmatik düğme. */
class Button(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun hit(px: Float, py: Float) = px >= x && px <= x + w && py >= y && py <= y + h
    fun draw(p: Painter, label: String, color: Int = Col.DARK, textColor: Int = Col.WHITE, size: Float = 30f) {
        p.rect(x, y, w, h, color, radius = minOf(h / 2, 28f))
        p.text(label, x + w / 2, y + h / 2, size, textColor, bold = true)
    }
}

/** Metni verilen genişliğe sığacak satırlara böler. */
fun wrap(p: Painter, s: String, size: Float, width: Float, maxLines: Int): List<String> {
    val lines = ArrayList<String>()
    var line = ""
    for (word in s.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
        val next = if (line.isEmpty()) word else "$line $word"
        if (p.textWidth(next, size) <= width || line.isEmpty()) line = next
        else { lines.add(line); line = word }
    }
    if (line.isNotEmpty()) lines.add(line)
    val out = lines.take(maxLines).toMutableList()
    if (lines.size > maxLines) out[out.size - 1] = out.last() + "…"
    return out.map { fit(p, it, size, width) }
}

fun fit(p: Painter, s: String, size: Float, width: Float, bold: Boolean = false): String {
    if (p.textWidth(s, size, bold) <= width) return s
    var t = s
    while (t.isNotEmpty() && p.textWidth("$t…", size, bold) > width) t = t.dropLast(1)
    return "$t…"
}
