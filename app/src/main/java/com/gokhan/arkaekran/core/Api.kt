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
    fun clip(x: Float, y: Float, w: Float, h: Float)
    /** [restore] çağrılana kadar çizilenler [alpha] saydamlığında olur. */
    fun fade(alpha: Float)
    /** Sonraki yazıların biçimi ([FONTS] sırası); 0 varsayılan. */
    fun font(style: Int) {}
    /** Uygulama simgesi ("app:paket") veya arayan fotoğrafı ("call", "nav"). */
    fun icon(key: String, x: Float, y: Float, size: Float): Boolean = false
    /** Resim veya GIF ("u:3" kullanıcı medyası, "g:3" galeri). [crop] alanı doldurur. */
    fun media(key: String, x: Float, y: Float, w: Float, h: Float, crop: Boolean = true): Boolean = false
    /** Paketli "art:N" görselini ızgara bozulmasıyla çizer; [verts] (cols+1)*(rows+1) köşenin hedef x,y konumlarıdır (görselin tamamı). */
    fun warp(key: String, cols: Int, rows: Int, verts: FloatArray): Boolean = false
    /** Videoyu verilen alanda oynatır (platform ayrı katmanda gösterir). */
    fun video(key: String, x: Float, y: Float, w: Float, h: Float): Boolean = false
}

val FONTS = listOf("Düz", "Serifli", "Eş aralıklı", "Dar", "İnce", "El yazısı", "Siyah (kalın)", "Eğik")

enum class Align { LEFT, CENTER, RIGHT }
enum class Dir { LEFT, RIGHT, UP, DOWN }

/** Sayfanın açıkken ihtiyaç duyduğu donanım. */
enum class Need { TILT, COMPASS, STEPS, SPEED, LIGHT, AUDIO, LOCATION }

data class Loc(val lat: Double, val lon: Double, val acc: Float)

data class Battery(
    val level: Int, val charging: Boolean, val tempC: Float, val volt: Float,
    /** Anlık şarj gücü (W) ve dolmaya kalan dakika; bilinmiyorsa null. */
    val watts: Float? = null, val minutesToFull: Int? = null,
)
data class Note(
    val app: String, val title: String, val text: String, val time: Long,
    val key: String = "", val pkg: String = "", val canReply: Boolean = false,
)
data class Call(val key: String, val name: String, val app: String, val ringing: Boolean)
data class CallAudio(val speaker: Boolean, val muted: Boolean)
data class Weather(
    val city: String, val temp: Float, val feels: Float, val code: Int, val day: Boolean,
    val humidity: Int, val wind: Float, val daily: List<Triple<Int, Float, Float>>,
)
data class AppInfo(val pkg: String, val label: String)
data class Usage(val todayMin: Int, val totalMin: Int, val sessions: Int, val batteryUsed: Int, val days: List<Int>)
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
    fun location(): Loc? = null
    fun lux(): Float?
    fun get(key: String, def: String): String
    fun put(key: String, value: String)
    fun vibrate(ms: Long)
    fun torch(on: Boolean)
    fun volume(delta: Int): Int
    fun openCamera()
    fun isLocked(): Boolean = false
    fun reply(key: String, text: String): Boolean = false
    fun dismiss(key: String) {}
    fun call(): Call? = null
    fun callAudio(): CallAudio = CallAudio(false, false)
    /** "yanitla", "reddet", "kapat", "hoparlor" veya "sessiz". */
    fun callAction(action: String) {}
    fun navigation(): Note? = null
    /** Son hava durumu; eskiyse arka planda yeniler. */
    fun weather(): Weather? = null
    fun weatherError(): String? = null
    /** 0–1 arası frekans çubukları; ses alınamıyorsa null. */
    fun spectrum(): FloatArray? = null
    /** Kullanıcının eklediği dosyalar; true = video. */
    fun userMedia(): List<Boolean> = emptyList()
    fun galleryCount(): Int = 0
    /** Resmi [cols]×[rows] renge indirger. */
    fun pixels(key: String, cols: Int, rows: Int): IntArray? = null
    fun qr(text: String): Array<BooleanArray>? = null
    fun apps(): List<AppInfo> = emptyList()
    /** Telefon ayarı açık mı; okunamıyorsa null. */
    fun control(name: String): Boolean? = null
    /** Platform eylemi: "ayar:wifi", "uygulama:paket", "ayna", "karart", "harita", "galeri", "uyu", "kilit". */
    fun action(command: String) {}
    fun usage(): Usage = Usage(0, 0, 0, 0, emptyList())
    fun beep(kind: Int) {}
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
    /** true ise tam ekran modunda bütün panele (kameraların çevresi dahil) çizer. */
    open val full: Boolean get() = false
    /** true ise parmakla sürükleme [drag] ve fırlatma [fling] olarak gelir (akıcı liste). */
    open val usesDrag: Boolean get() = false
    /** true ise "tam ekran" ayarından bağımsız bütün panele çizer. */
    open val alwaysFull: Boolean get() = false
    /** İki parmakla açma ([out]) veya daraltma. */
    open fun pinch(out: Boolean, env: Env) {}
    open fun drag(dx: Float, dy: Float, env: Env) {}
    open fun fling(vx: Float, vy: Float, env: Env) {}
    /** Çizim alanı; [full] sayfalar tam ekranda 976×596 alır. */
    var vw = W
    var vh = H
    /** Tam ekranda kameraların kapladığı soldaki genişlik; yazılar bunun sağında tutulmalı. */
    var inset = 0f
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
