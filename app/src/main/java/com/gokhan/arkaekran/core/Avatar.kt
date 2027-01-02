package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Kendi çizgi avatarın: parçaları ayarlardan seçilir, gözünü kırpar, nefes alır, dokununca tepki verir. */
class AvatarPage : Page("avatar", "Kendi Avatarım", "LED") {
    override val fps get() = 30
    override val full get() = true
    override val alwaysFull get() = true
    override val needs get() = setOf(Need.TILT)

    companion object {
        val SKIN = listOf("Çok açık", "Açık", "Buğday", "Bronz", "Esmer", "Koyu", "Mavi (fantastik)", "Yeşil (fantastik)")
        val SKIN_C = intArrayOf(0xFFFFE3D0.toInt(), 0xFFF7CDB0.toInt(), 0xFFE5A97F.toInt(), 0xFFC98A5E.toInt(), 0xFF9B6240.toInt(), 0xFF6B3F27.toInt(), 0xFF7CC4E8.toInt(), 0xFF8FD48A.toInt())
        val HAIRC = listOf("Siyah", "Koyu kahve", "Kahve", "Sarı", "Kızıl", "Gri", "Beyaz", "Mavi", "Pembe", "Mor")
        val HAIRC_C = intArrayOf(0xFF17140F.toInt(), 0xFF3B2416.toInt(), 0xFF6B4226.toInt(), 0xFFE8C26A.toInt(), 0xFFB5441E.toInt(), 0xFF8A8D93.toInt(), 0xFFF1F1F1.toInt(), 0xFF2F7DE1.toInt(), 0xFFF06AA8.toInt(), 0xFF8B4FD8.toInt())
        val EYEC = listOf("Kahve", "Siyah", "Mavi", "Yeşil", "Ela", "Mor")
        val EYEC_C = intArrayOf(0xFF6B3E1F.toInt(), 0xFF1A1A1A.toInt(), 0xFF3C8DDE.toInt(), 0xFF3FA05A.toInt(), 0xFF9C7A2B.toInt(), 0xFF8B4FD8.toInt())
        val SHIRT_C = intArrayOf(0xFFFF9F0A.toInt(), 0xFF0A84FF.toInt(), 0xFF32D74B.toInt(), 0xFFBF5AF2.toInt(), 0xFFFF375F.toInt(), 0xFF64D2FF.toInt(), 0xFFF5F5F7.toInt(), 0xFF2C2C2E.toInt())
        val COLORS = listOf("Turuncu", "Mavi", "Yeşil", "Mor", "Pembe", "Camgöbeği", "Beyaz", "Siyah")
        val BACK_C = intArrayOf(0xFF151B2E.toInt(), 0xFF2B1240.toInt(), 0xFF0E2A2E.toInt(), 0xFF3A1A14.toInt(), 0xFF1B1B1B.toInt(), 0xFF10301C.toInt(), 0xFF3A2E10.toInt(), 0xFF000000.toInt())
        val BACKS = listOf("Lacivert", "Mor", "Petrol", "Kiremit", "Gri", "Koyu yeşil", "Hardal", "Siyah")

        /** (ayar adı, anahtar, seçenekler) */
        val PARTS: List<Triple<String, String, List<String>>> = listOf(
            Triple("Yüz şekli", "av.yuz", listOf("Oval", "Yuvarlak", "Köşeli", "Uzun")),
            Triple("Ten rengi", "av.ten", SKIN),
            Triple("Saç stili", "av.sac", listOf("Saçsız", "Kısa", "Uzun", "Topuz", "Kıvırcık", "At kuyruğu", "Dik saç", "Yanları kısa", "Küt (bob)", "Mohawk")),
            Triple("Saç rengi", "av.sacr", HAIRC),
            Triple("Gözler", "av.goz", listOf("Yuvarlak", "Gülen", "Büyük parlak", "Çekik", "Yıldız", "Noktalı")),
            Triple("Göz rengi", "av.gozr", EYEC),
            Triple("Kaşlar", "av.kas", listOf("Düz", "Kalkık", "Kalın", "Çatık")),
            Triple("Ağız", "av.agiz", listOf("Gülümseme", "Geniş gülüş", "Düz", "Şaşkın", "Dil çıkaran", "Yan sırıtış")),
            Triple("Sakal ve bıyık", "av.sakal", listOf("Yok", "Bıyık", "Kısa sakal", "Uzun sakal")),
            Triple("Gözlük", "av.gozluk", listOf("Yok", "Yuvarlak", "Kare", "Güneş gözlüğü")),
            Triple("Başlık", "av.sapka", listOf("Yok", "Bere", "Şapka", "Taç", "Kulaklık")),
            Triple("Kıyafet rengi", "av.kiyaf", COLORS),
            Triple("Arka plan", "av.arka", BACKS),
        )
        val defaults = mapOf("av.ten" to 1, "av.sac" to 1, "av.sacr" to 1, "av.agiz" to 0, "av.kiyaf" to 1)
    }

    private var reactAt = 0L
    private var react = 0

    override fun tap(x: Float, y: Float, env: Env) {
        react = (react % 5) + 1
        reactAt = env.uptime()
        env.vibrate(18)
    }

    private fun v(env: Env, key: String, n: Int) = env.getInt(key, defaults[key] ?: 0).mod(n)

    private fun ell(p: Painter, cx: Float, cy: Float, rx: Float, ry: Float, color: Int, stroke: Float = 0f) {
        p.save(); p.scale(1f, ry / rx, cx, cy); p.circle(cx, cy, rx, color, stroke); p.restore()
    }

    override fun draw(p: Painter, env: Env) {
        val t = env.uptime() / 1000f
        val cx = inset + (vw - inset) / 2
        val cy = vh * 0.46f
        val skin = SKIN_C[v(env, "av.ten", 8)]
        val dark = mixC(skin, 0xFF000000.toInt(), 0.18f)
        val hairC = HAIRC_C[v(env, "av.sacr", 10)]
        val hairD = mixC(hairC, 0xFF000000.toInt(), 0.25f)
        val eyeC = EYEC_C[v(env, "av.gozr", 6)]
        val hair = v(env, "av.sac", 10)
        val face = v(env, "av.yuz", 4)
        val (fx, fy) = when (face) { 0 -> 1f to 1.12f; 1 -> 1.08f to 1.0f; 2 -> 1f to 1.05f; else -> 0.92f to 1.22f }
        val R = 150f
        val mode = env.getInt("av.mod", 0).mod(3)
        if (mode != 0 && env.get("av.foto.var", "0") == "1") { drawPhoto(p, env, t, mode); return }
        val reacting = env.uptime() - reactAt < 1700 && react != 0
        val rc = if (reacting) react else 0
        // Arka plan
        p.rect(0f, 0f, vw, vh, BACK_C[v(env, "av.arka", 8)])
        p.circle(cx, cy, 250f, Col.alpha(Col.WHITE, 0.05f)); p.circle(cx, cy, 190f, Col.alpha(Col.WHITE, 0.05f))
        val tilt = env.tilt()?.first?.coerceIn(-30f, 30f) ?: 0f
        val look = (tilt / 30f) * 10f + (if (rc == 0) sin(t * 0.6f) * 3f else 0f)
        val bob = sin(t * 1.7f) * 4f
        p.save()
        p.translate(0f, bob)
        p.rotate(sin(t * 0.8f) * 1.6f + tilt * 0.08f, cx, cy + 150f)
        // Omuz ve boyun
        val shirt = SHIRT_C[v(env, "av.kiyaf", 8)]
        p.rect(cx - 70f, cy + 120f, 140f, 90f, dark, 30f)
        p.rect(cx - 210f, cy + 170f, 420f, 420f, shirt, 150f)
        p.rect(cx - 52f, cy + 170f, 104f, 26f, dark, 13f)
        // Arka saç
        if (hair == 2) p.rect(cx - R * fx - 12f, cy - 90f, R * 2 * fx + 24f, 330f, hairC, 110f)
        if (hair == 8) p.rect(cx - R * fx - 14f, cy - 90f, R * 2 * fx + 28f, 230f, hairC, 90f)
        if (hair == 5) for (k in 0 until 5) p.circle(cx + R * fx + 22f + k * 5f, cy - 30f + k * 42f + sin(t * 2.2f + k) * 5f, 34f - k * 3f, hairC)
        if (hair in listOf(1, 2, 3, 5, 8)) ell(p, cx, cy - 30f, R * fx + 14f, R * fy * 0.95f, hairC)
        if (hair == 4) for (k in 0 until 13) { val a = PI.toFloat() * (1.02f + k * 0.0135f * 6.2f / 6.2f) + k * 0.0f; p.circle(cx + cos(PI.toFloat() + k * PI.toFloat() / 12f) * (R * fx + 6f), cy - 10f - sin(k * PI.toFloat() / 12f) * (R * fy * 0.95f), 44f, hairC) }
        if (hair == 3) p.circle(cx, cy - R * fy - 20f, 52f, hairC)
        if (hair == 9) for (k in 0 until 4) p.poly(floatArrayOf(cx - 26f + k * 4f, cy - R * fy + 20f, cx + 26f - k * 4f, cy - R * fy + 20f, cx, cy - R * fy - 70f - k * 16f), hairC)
        if (hair == 6) for (k in 0 until 7) { val x = cx - 120f + k * 40f; p.poly(floatArrayOf(x - 24f, cy - R * fy + 30f, x + 24f, cy - R * fy + 30f, x + (k - 3) * 6f, cy - R * fy - 40f - (if (k % 2 == 0) 26f else 0f)), hairC) }
        // Kulaklar
        p.circle(cx - R * fx - 4f, cy + 6f, 26f, skin); p.circle(cx + R * fx + 4f, cy + 6f, 26f, skin)
        p.circle(cx - R * fx - 4f, cy + 6f, 13f, dark); p.circle(cx + R * fx + 4f, cy + 6f, 13f, dark)
        // Yüz
        if (face == 2) p.rect(cx - R * fx, cy - R * fy, R * 2 * fx, R * fy * 2f, skin, 90f) else ell(p, cx, cy, R * fx, R * fy, skin)
        // Yanaklar
        p.circle(cx - 82f, cy + 46f, 24f, Col.alpha(0xFFFF6B8A.toInt(), 0.32f)); p.circle(cx + 82f, cy + 46f, 24f, Col.alpha(0xFFFF6B8A.toInt(), 0.32f))
        // Sakal
        val beard = v(env, "av.sakal", 4)
        if (beard >= 2) {
            p.save(); p.clip(cx - R * fx - 40f, cy + 22f, R * 2 * fx + 80f, 300f)
            if (face == 2) p.rect(cx - R * fx + 8f, cy - R * fy + 8f, R * 2 * fx - 16f, R * fy * 2f - 16f, hairC, 86f, if (beard == 2) 30f else 50f)
            else { p.save(); p.scale(1f, fy / 1f, cx, cy); p.circle(cx, cy, R * fx - 10f, hairC, if (beard == 2) 30f else 52f); p.restore() }
            p.restore()
            if (beard == 3) ell(p, cx, cy + R * fy - 6f, R * fx * 0.62f, 40f, hairC)
        }
        // Burun
        p.arc(cx, cy + 40f, 16f, 20f, 140f, dark, 5f)
        // Gözler
        val blinkPhase = (t % 3.6f)
        val blink = blinkPhase > 3.42f
        val eyeStyle = v(env, "av.goz", 6)
        val ey = cy - 24f
        for (side in listOf(-1, 1)) {
            val ex = cx + side * 58f
            val wink = rc == 3 && side == 1
            val closed = blink || wink || rc == 1
            val w = if (eyeStyle == 2 || rc == 2) 30f else 24f
            when {
                closed -> p.arc(ex, ey + 8f, 20f, 200f, 140f, 0xFF2A1A12.toInt(), 6f)
                rc == 4 -> p.text("❤", ex, ey, 54f, Col.RED)
                eyeStyle == 1 -> p.arc(ex, ey + 14f, 22f, 200f, 140f, 0xFF2A1A12.toInt(), 6f)
                eyeStyle == 5 -> p.circle(ex + look, ey, 10f, 0xFF1A1A1A.toInt())
                eyeStyle == 4 -> { p.text("★", ex + look * 0.5f, ey, 44f, eyeC); }
                else -> {
                    val ry = if (eyeStyle == 3) 13f else w
                    ell(p, ex, ey, w, ry, Col.WHITE)
                    ell(p, ex, ey, w, ry, 0xFF2A1A12.toInt(), 3f)
                    p.circle(ex + look, ey, if (eyeStyle == 3) 11f else w * 0.62f, eyeC)
                    p.circle(ex + look, ey, if (eyeStyle == 3) 6f else w * 0.3f, 0xFF0A0A0A.toInt())
                    p.circle(ex + look - 5f, ey - 6f, 5f, Col.WHITE)
                    if (eyeStyle == 2) p.circle(ex + look + 7f, ey + 6f, 3f, Col.alpha(Col.WHITE, 0.8f))
                }
            }
        }
        // Kaşlar
        val brow = v(env, "av.kas", 4)
        for (side in listOf(-1, 1)) {
            val ex = cx + side * 58f
            val up = if (rc == 2) -14f else 0f
            val (y1, y2, wd) = when (brow) { 1 -> Triple(ey - 50f + up, ey - 66f + up, 7f); 2 -> Triple(ey - 52f + up, ey - 52f + up, 13f); 3 -> Triple(ey - 42f + up, ey - 64f + up, 8f); else -> Triple(ey - 52f + up, ey - 52f + up, 7f) }
            val xa = ex - 28f * side.toFloat() * 0f - 28f; val xb = ex + 28f
            val ya = if (side < 0) y1 else y2; val yb = if (side < 0) y2 else y1
            p.line(xa, ya, xb, yb, hairD, wd)
        }
        // Ağız
        val mouth = if (rc == 1) 1 else if (rc == 2) 3 else if (rc == 5) 4 else if (rc == 3 || rc == 4) 0 else v(env, "av.agiz", 6)
        val my = cy + 88f
        when (mouth) {
            0 -> p.arc(cx, my - 14f, 40f, 30f, 120f, 0xFF7A2E2E.toInt(), 7f)
            1 -> { p.rect(cx - 44f, my - 14f, 88f, 46f, 0xFF5A1620.toInt(), 22f); p.rect(cx - 36f, my - 12f, 72f, 14f, Col.WHITE, 7f); p.rect(cx - 22f, my + 16f, 44f, 14f, 0xFFE0525F.toInt(), 7f) }
            2 -> p.line(cx - 28f, my, cx + 28f, my, 0xFF7A2E2E.toInt(), 7f)
            3 -> { ell(p, cx, my + 6f, 20f, 26f, 0xFF5A1620.toInt()) }
            4 -> { p.arc(cx, my - 14f, 40f, 30f, 120f, 0xFF7A2E2E.toInt(), 7f); p.rect(cx - 14f, my + 8f, 28f, 40f + sin(t * 9f) * 4f, 0xFFE0525F.toInt(), 14f) }
            else -> { p.line(cx - 28f, my + 4f, cx + 10f, my + 4f, 0xFF7A2E2E.toInt(), 7f); p.arc(cx + 22f, my - 8f, 20f, 300f, 120f, 0xFF7A2E2E.toInt(), 7f) }
        }
        if (beard == 1 || beard >= 2) {
            p.poly(floatArrayOf(cx - 46f, my - 30f, cx, my - 42f, cx + 46f, my - 30f, cx + 30f, my - 14f, cx, my - 26f, cx - 30f, my - 14f), hairC)
        }
        // Saç ön kısmı (kakül)
        when (hair) {
            1, 3, 5 -> p.poly(floatArrayOf(cx - R * fx - 4f, cy - 40f, cx - R * fx + 20f, cy - R * fy + 20f, cx + R * fx - 20f, cy - R * fy + 20f, cx + R * fx + 4f, cy - 40f, cx + 70f, cy - 96f, cx - 20f, cy - 72f, cx - 100f, cy - 100f), hairC)
            2 -> p.poly(floatArrayOf(cx - R * fx - 6f, cy + 20f, cx - R * fx + 10f, cy - R * fy + 20f, cx + R * fx - 10f, cy - R * fy + 20f, cx + R * fx + 6f, cy + 20f, cx + 90f, cy - 86f, cx - 10f, cy - 110f, cx - 70f, cy - 40f), hairC)
            4 -> for (k in 0 until 6) p.circle(cx - 100f + k * 40f, cy - R * fy + 34f, 34f, hairC)
            8 -> p.rect(cx - R * fx + 6f, cy - R * fy + 6f, R * 2 * fx - 12f, 90f, hairC, 30f)
            7 -> { p.circle(cx - R * fx + 10f, cy - 30f, 40f, hairC); p.circle(cx + R * fx - 10f, cy - 30f, 40f, hairC) }
        }
        // Gözlük
        val gl = v(env, "av.gozluk", 4)
        if (gl > 0) {
            for (side in listOf(-1, 1)) {
                val ex = cx + side * 58f
                when (gl) {
                    1 -> p.circle(ex, ey, 40f, 0xFF222222.toInt(), 5f)
                    2 -> p.rect(ex - 40f, ey - 32f, 80f, 64f, 0xFF222222.toInt(), 10f, 5f)
                    else -> p.rect(ex - 42f, ey - 30f, 84f, 58f, 0xEE101010.toInt(), 16f)
                }
            }
            p.line(cx - 18f, ey - 4f, cx + 18f, ey - 4f, 0xFF222222.toInt(), 5f)
            p.line(cx - 98f, ey - 4f, cx - R * fx - 4f, ey - 10f, 0xFF222222.toInt(), 4f); p.line(cx + 98f, ey - 4f, cx + R * fx + 4f, ey - 10f, 0xFF222222.toInt(), 4f)
        }
        // Başlık
        when (v(env, "av.sapka", 5)) {
            1 -> { p.rect(cx - R * fx - 6f, cy - R * fy - 30f, R * 2 * fx + 12f, 120f, 0xFFE0525F.toInt(), 60f); p.rect(cx - R * fx - 10f, cy - R * fy + 50f, R * 2 * fx + 20f, 30f, 0xFFB03A46.toInt(), 15f); p.circle(cx, cy - R * fy - 34f, 22f, Col.WHITE) }
            2 -> { p.rect(cx - R * fx - 50f, cy - R * fy + 40f, R * 2 * fx + 100f, 22f, 0xFF3A3A3A.toInt(), 11f); p.rect(cx - R * fx + 24f, cy - R * fy - 52f, R * 2 * fx - 48f, 100f, 0xFF4A4A4A.toInt(), 30f); p.rect(cx - R * fx + 24f, cy - R * fy + 18f, R * 2 * fx - 48f, 22f, 0xFFE0525F.toInt()) }
            3 -> { val y0 = cy - R * fy + 10f; p.poly(floatArrayOf(cx - 80f, y0, cx - 86f, y0 - 70f, cx - 40f, y0 - 30f, cx, y0 - 84f, cx + 40f, y0 - 30f, cx + 86f, y0 - 70f, cx + 80f, y0), 0xFFFFC93C.toInt()); p.circle(cx, y0 - 20f, 9f, Col.RED); p.circle(cx - 46f, y0 - 12f, 6f, Col.CYAN); p.circle(cx + 46f, y0 - 12f, 6f, Col.CYAN) }
            4 -> { p.arc(cx, cy - 6f, R * fx + 22f, 180f, 180f, 0xFF2C2C2E.toInt(), 16f); p.rect(cx - R * fx - 44f, cy - 40f, 40f, 90f, 0xFF3A3A3C.toInt(), 20f); p.rect(cx + R * fx + 4f, cy - 40f, 40f, 90f, 0xFF3A3A3C.toInt(), 20f) }
        }
        p.restore()
        if (rc == 4) for (k in 0 until 6) { val kk = ((env.uptime() - reactAt) / 1000f + k * 0.2f) % 1.4f; p.text("❤", cx + (k - 2.5f) * 60f, cy - R * fy - 20f - kk * 120f, 34f, Col.alpha(Col.RED, (1f - kk / 1.4f).coerceIn(0f, 1f))) }
    }

    /** Fotoğraftan yapılan avatar: yuvarlak çerçevede nefes alır, renkli halka döner, dokununca tepki verir. */
    private fun drawPhoto(p: Painter, env: Env, t: Float, mode: Int) {
        val cx = inset + (vw - inset) / 2
        val cy = vh * 0.5f
        p.rect(0f, 0f, vw, vh, BACK_C[v(env, "av.arka", 8)])
        val hue = (t * 0.07f) % 1f
        val since = (env.uptime() - reactAt) / 1000f
        val pulse = if (reactAt > 0 && since < 1.2f) sin(since / 1.2f * PI.toFloat()) else 0f
        val breathe = 1f + sin(t * 1.5f) * 0.012f + pulse * 0.06f
        val d = 400f * breathe
        val tilt = env.tilt()?.first?.coerceIn(-30f, 30f) ?: 0f
        val ox = tilt * 0.5f
        for (k in 0 until 5) p.circle(cx + ox * 0.3f, cy, d / 2 + 16f + k * 9f, Col.alpha(hsv((hue + k * 0.03f) % 1f, 0.7f, 1f), 0.10f - k * 0.015f), 7f)
        p.circle(cx + ox * 0.3f, cy, d / 2 + 10f, hsv(hue, 0.75f, 1f), 6f)
        p.save()
        p.translate(ox, sin(t * 1.7f) * 3f)
        p.media(if (mode == 1) "avatar:cizgi" else "avatar:foto", cx - d / 2, cy - d / 2, d, d, true)
        p.restore()
        if (pulse > 0f) for (k in 0 until 6) {
            val kk = (since + k * 0.15f) % 1.4f
            p.text(if (k % 2 == 0) "❤" else "✨", cx + (k - 2.5f) * 62f, cy - d / 2 - 10f - kk * 90f, 34f, Col.alpha(Col.WHITE, (1f - kk / 1.4f).coerceIn(0f, 1f)))
        }
    }

    private fun mixC(a: Int, b: Int, k: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - k) + ((b shr s) and 255) * k).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
