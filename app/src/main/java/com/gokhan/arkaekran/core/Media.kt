package com.gokhan.arkaekran.core

private const val W = Page.W
private const val H = Page.H

/** Kullanıcının eklediği resim, GIF ve videolardan slayt gösterisi. */
class Slideshow : Page("slayt", "Slayt Gösterisi", "Medya") {
    override val fps get() = 30
    override val full get() = true
    override val usesSwipe get() = true
    private var index = 0
    private var from = 0
    private var changedAt = 0L
    private var paused = false

    override fun enter(env: Env) { changedAt = env.uptime(); from = index }

    private fun go(env: Env, next: Int) {
        val n = env.userMedia().size
        if (n == 0) return
        from = index
        index = next.mod(n)
        changedAt = env.uptime()
    }

    override fun tap(x: Float, y: Float, env: Env) { paused = !paused; env.vibrate(20) }
    override fun swipe(dir: Dir, env: Env) = go(env, index + if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1)

    private fun item(p: Painter, env: Env, list: List<Boolean>, i: Int) {
        if (list[i]) p.video("u:$i", 0f, 0f, vw, vh)
        else p.media("u:$i", 0f, 0f, vw, vh, env.getInt("slayt.doldur", 1) == 1)
    }

    override fun draw(p: Painter, env: Env) {
        val list = env.userMedia()
        val cx = inset + (vw - inset) / 2
        if (list.isEmpty()) {
            p.text("Henüz resim veya video yok", cx, vh / 2 - 30, 36f, Col.WHITE)
            p.text("Telefondaki “Medya” bölümünden ekle", cx, vh / 2 + 30, 26f, Col.GRAY)
            return
        }
        index = index.mod(list.size)
        from = from.mod(list.size)
        val seconds = env.getInt("slayt.sure", 5).coerceAtLeast(2)
        // Videolar kendi uzunluğunda değil, en az 15 saniye oynar.
        val hold = if (list[index]) maxOf(15, seconds) else seconds
        if (!paused && list.size > 1 && env.uptime() - changedAt >= hold * 1000L) {
            go(env, if (env.getInt("slayt.rastgele", 0) == 1) index + 1 + (noise((env.uptime() / 7).toInt()) * (list.size - 1)).toInt() else index + 1)
        }
        val k = ((env.uptime() - changedAt) / 800f).coerceIn(0f, 1f)
        if (k < 1 && from != index && !list[from] && !list[index]) {
            val kind = (noise(index, from) * 3).toInt()
            item(p, env, list, from)
            p.save()
            when (kind) {
                0 -> { p.fade(k); item(p, env, list, index); p.restore() }
                1 -> { p.translate((1 - k) * (1 - k) * vw, 0f); item(p, env, list, index) }
                else -> { p.scale(k, k, vw / 2, vh / 2); item(p, env, list, index) }
            }
            p.restore()
        } else item(p, env, list, index)
        if (env.getInt("slayt.saat", 0) == 1) {
            p.rect(vw - 230, vh - 200, 215f, 90f, Col.alpha(Col.BG, 0.5f), 28f)
            p.text(hm(cal(env)), vw - 122, vh - 155, 66f, Col.WHITE, bold = true)
        }
        if (paused) p.text("❚❚", cx, 50f, 44f, Col.alpha(Col.WHITE, 0.8f))
    }
}

class GalleryPage : Page("galeri", "Galeri", "Medya") {
    override val usesSwipe get() = true
    private var first = 0
    private var open = -1
    private val app = Button(170f, 410f, 300f, 66f)
    override fun enter(env: Env) { open = -1 }
    private fun cell(i: Int) = Button(4f + (i % 4) * 159f, 4f + (i / 2 / 2) * 200f, 155f, 196f)

    override fun draw(p: Painter, env: Env) {
        val n = env.galleryCount()
        if (n == 0) {
            p.text("Galeriye erişilemiyor veya boş", W / 2, 180f, 32f, Col.WHITE)
            p.text("Telefondan galeri izni ver", W / 2, 240f, 28f, Col.GRAY)
        } else if (open >= 0) {
            p.media("g:$open", 0f, 0f, W, H, false)
            p.text("${open + 1}/$n", W / 2, 462f, 24f, Col.GRAY)
            return
        } else {
            for (i in 0 until 8) {
                if (first + i >= n) break
                val b = cell(i)
                if (!p.media("g:${first + i}", b.x, b.y, b.w, b.h)) p.rect(b.x, b.y, b.w, b.h, Col.DARK, 16f)
            }
        }
        app.draw(p, "Galeri uygulaması", Col.alpha(0xFF2C2C2E.toInt(), 0.92f), size = 26f)
    }

    override fun tap(x: Float, y: Float, env: Env) {
        if (open >= 0) { open = -1; return }
        if (app.hit(x, y)) { env.action("galeri"); return }
        val i = (0 until 8).firstOrNull { cell(it).hit(x, y) } ?: return
        if (first + i < env.galleryCount()) open = first + i
    }

    override fun swipe(dir: Dir, env: Env) {
        val n = env.galleryCount()
        if (n == 0) return
        val d = if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1
        if (open >= 0) open = (open + d).mod(n) else first = (first + d * 8).coerceIn(0, (n - 1) / 8 * 8)
    }
}

/** Eklenen resimleri LED panel gibi noktalarla gösterir. */
class LedPhoto : Page("ledfoto", "LED Fotoğraf", "LED") {
    override val fps get() = 10
    override val full get() = true
    override val alwaysFull get() = true
    override val usesSwipe get() = true
    private var index = 0
    private var changedAt = 0L
    private var infoUntil = 0L

    override fun pinch(out: Boolean, env: Env) { env.putInt("ledfoto.alan", if (out) 1 else 0); env.vibrate(20) }

    override fun tap(x: Float, y: Float, env: Env) {
        env.putInt("ledfoto.piksel", (env.getInt("ledfoto.piksel", 2) + 1).mod(SIZES.size + 1))
        infoUntil = env.uptime() + 1500
    }
    override fun swipe(dir: Dir, env: Env) { index += if (dir == Dir.LEFT || dir == Dir.UP) 1 else -1; changedAt = env.uptime() }

    override fun draw(p: Painter, env: Env) {
        val images = env.userMedia().withIndex().filter { !it.value }.map { it.index }
        // Alan: 1 bütün ekran (varsayılan), 0 kameralardan sonrası.
        val left = if (env.getInt("ledfoto.alan", 1) == 1) 0f else inset
        val cx = left + (vw - left) / 2
        if (images.isEmpty()) {
            p.text("Önce telefondan resim ekle", cx, vh / 2, 34f, Col.WHITE)
            return
        }
        if (env.uptime() - changedAt > env.getInt("slayt.sure", 5) * 1000L) { index++; changedAt = env.uptime() }
        val choice = env.getInt("ledfoto.piksel", 2).mod(SIZES.size + 1)
        // Son seçenek "otomatik": çözünürlük kendiliğinden gidip gelir.
        val cols = if (choice < SIZES.size) SIZES[choice] else SIZES[((env.uptime() / 1500) % SIZES.size).toInt()]
        val area = vw - left
        val cell = area / cols
        val rows = Math.ceil((vh / cell).toDouble()).toInt()
        val data = env.pixels("u:${images[index.mod(images.size)]}", cols, rows)
        if (data != null) for (r in 0 until rows) for (c in 0 until cols) {
            p.circle(left + (c + 0.5f) * cell, (r + 0.5f) * cell, cell * 0.45f, data[r * cols + c])
        }
        if (env.uptime() < infoUntil) {
            p.rect(cx - 180, 16f, 360f, 54f, Col.alpha(Col.BG, 0.85f), 27f)
            p.text(if (choice < SIZES.size) "$cols sütun" else "Otomatik piksel", cx, 43f, 28f, Col.WHITE)
        }
    }

    companion object {
        val SIZES = listOf(16, 24, 32, 48, 64)
    }
}
