package com.gokhan.arkaekran.core

import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private fun fur(c: Int, k: Float): Int {
    val r = ((c shr 16 and 255) * k).toInt().coerceIn(0, 255)
    val g = ((c shr 8 and 255) * k).toInt().coerceIn(0, 255)
    val b = ((c and 255) * k).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
private fun ease(x: Float) = x * x * (3 - 2 * x)

private fun ell(p: Painter, x: Float, y: Float, rx: Float, ry: Float, c: Int, rot: Float = 0f) {
    p.save()
    if (rot != 0f) p.rotate(rot, x, y)
    p.scale(rx / ry, 1f, x, y)
    p.circle(x, y, ry, c)
    p.restore()
}
private fun limb(p: Painter, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, c: Int) {
    p.line(x1, y1, x2, y2, c, w)
}

/** Bir hayvanın anlık durumu. Hedef değerler etkinliğe göre belirlenir, çizimden önce yumuşatılır. */
private class Hayvan(val dog: Boolean, var color: Int) {
    companion object {
        const val HEAD_DY = 0; const val HEAD_DX = 1; const val HEAD_ROT = 2; const val EYE = 3; const val MOUTH = 4
        const val SMILE = 5; const val TONGUE = 6; const val PAW_L = 7; const val PAW_R = 8; const val LIE = 9
        const val JUMP = 10; const val SQUASH = 11; const val TAIL = 12; const val LOOK_X = 13; const val LOOK_Y = 14
        const val EARS = 15; const val SPIN = 16; const val BEG = 17; const val N = 18
        val CAT_ACTS = listOf("Oturuyor", "Uyuyor", "Mama yiyor", "Yumakla oynuyor", "Tüylerini yalıyor", "Esniyor", "Miyavlıyor", "Kuyruğunu kovalıyor", "Zıplıyor", "Etrafa bakıyor")
        val DOG_ACTS = listOf("Oturuyor", "Uyuyor", "Mama yiyor", "Top oynuyor", "Havlıyor", "Kulağını kaşıyor", "Yalvarıyor", "Silkeleniyor", "Dilini çıkarıyor", "Etrafa bakıyor")
    }
    val P = FloatArray(N)
    val T = FloatArray(N)
    var act = 0
    var since = 0L
    var nextAt = 0L
    var happy = 0f
    var blinkAt = 0L
    var blinkUntil = 0L
    var ox = 0f; var tx = 0f; var oz = 0f; var tz = 0f; var walking = false; var phase = 0f; var nextWalk = 0L
    var bubble = ""
    var bubbleUntil = 0L
    val acts get() = if (dog) DOG_ACTS else CAT_ACTS
}

private class Heart(val x: Float, val y: Float, val born: Long, val vx: Float, val c: Int)

/** Kedi ve köpek: günlük işlerini yapar, her dokunuşta farklı bir şey yapar, gülümser. */
class KediKopekPage : Page("kedikopek", "Kedi ve Köpek", "Eğlence") {
    override val alwaysFull get() = true
    override val full get() = true
    override val fps get() = 30
    override val usesSwipe get() = true

    companion object {
        val CAT_COLORS = listOf("Turuncu", "Gri", "Siyah", "Beyaz", "Krem")
        val DOG_COLORS = listOf("Altın", "Kahverengi", "Siyah", "Beyaz", "Kızıl")
        val SCENES = listOf("Otomatik", "Gündüz", "Akşam", "Gece")
        private val CAT_C = intArrayOf(0xFFE8963C.toInt(), 0xFF8E939B.toInt(), 0xFF2A2A30.toInt(), 0xFFF2F0EC.toInt(), 0xFFE9D3A8.toInt())
        private val DOG_C = intArrayOf(0xFFD9A55B.toInt(), 0xFF8A5A3A.toInt(), 0xFF2B2B2F.toInt(), 0xFFEFEBE4.toInt(), 0xFFB5542B.toInt())
    }

    private val rnd = Random(7)
    private val cat = Hayvan(false, CAT_C[0])
    private val dog = Hayvan(true, DOG_C[0])
    private val hearts = ArrayList<Heart>()
    private var started = false
    private var lastT = 0L
    private var ballT = -10_000L
    private var ballFromRight = true
    private var sceneShift = 0

    private fun hourNow(env: Env) = cal(env).get(Calendar.HOUR_OF_DAY)
    private fun scene(env: Env): Int {
        val m = env.getInt("kk.sahne", 0)
        if (m != 0) return m
        val h = hourNow(env)
        return if (h in 7..16) 1 else if (h in 17..19) 2 else 3
    }

    private fun pickAct(pet: Hayvan, env: Env, forceNew: Boolean = false) {
        val now = env.uptime()
        val h = hourNow(env)
        val night = scene(env) == 3
        val weights = FloatArray(10) { 1f }
        weights[0] = 1.5f; weights[9] = 1.2f
        if (night) { weights[1] = 7f; weights[2] = 0.3f }
        else {
            weights[1] = if (h in 13..14) 2f else 0.6f
            if (h in 7..9 || h in 18..19) weights[2] = 3f
        }
        var a: Int
        var tries = 0
        do {
            var r = rnd.nextFloat() * weights.sum()
            a = 0
            while (a < 9 && r > weights[a]) { r -= weights[a]; a++ }
            tries++
        } while (a == pet.act && tries < 8)
        setAct(pet, a, env)
    }

    private fun setAct(pet: Hayvan, a: Int, env: Env) {
        val now = env.uptime()
        pet.act = a
        pet.since = now
        pet.nextAt = now + (if (a == 1) 9000 else 5000) + rnd.nextInt(4000)
        if (a == 6 && !pet.dog) { pet.bubble = "Miyav!"; pet.bubbleUntil = now + 1800 }
        if (a == 4 && pet.dog) { pet.bubble = "Hav hav!"; pet.bubbleUntil = now + 1800 }
        if (pet.dog && a == 3) { ballT = now; ballFromRight = rnd.nextBoolean() }
        if (!pet.dog && a == 3) { ballT = now; ballFromRight = rnd.nextBoolean() }
    }

    private fun spawnHearts(x: Float, y: Float, env: Env, n: Int = 5) {
        val now = env.uptime()
        for (i in 0 until n) hearts.add(Heart(x + (rnd.nextFloat() - 0.5f) * 60, y, now + i * 120L, (rnd.nextFloat() - 0.5f) * 40, if (rnd.nextBoolean()) 0xFFFF5C8A.toInt() else 0xFFFF8FB1.toInt()))
    }

    // Çizim ölçüleri
    private var gy = 0f; private var catX = 0f; private var dogX = 0f; private var k = 1f
    private var showCat = true; private var showDog = true; private var single = false
    private var wander = 0f

    override fun tap(x: Float, y: Float, env: Env) {
        val now = env.uptime()
        val hitCat = showCat && abs(x - catX) < 120 * k && y > gy - 330 * k && y < gy + 20
        val hitDog = showDog && abs(x - dogX) < 120 * k && y > gy - 330 * k && y < gy + 20
        when {
            hitCat -> { reaction(cat, env); spawnHearts(catX, gy - 250 * k, env) }
            hitDog -> { reaction(dog, env); spawnHearts(dogX, gy - 250 * k, env) }
            else -> { // boş yere dokununca ikisi birlikte oyun oynar
                setAct(cat, 3, env); setAct(dog, 3, env)
                cat.happy = 1f; dog.happy = 1f
            }
        }
    }

    private val reactionOrder = HashMap<Boolean, MutableList<Int>>()
    private fun reaction(pet: Hayvan, env: Env) {
        // Her dokunuşta farklı bir etkinlik: sırayı karıştırıp sırayla dağıt.
        val list = reactionOrder.getOrPut(pet.dog) { mutableListOf() }
        if (list.isEmpty()) { list.addAll((0..9).filter { it != 1 }.shuffled(rnd)) }
        var a = list.removeAt(0)
        if (a == pet.act && list.isNotEmpty()) a = list.removeAt(0)
        pet.happy = 1f
        setAct(pet, a, env)
        env.vibrate(15)
    }

    override fun longPress(x: Float, y: Float, env: Env) {
        setAct(cat, 2, env); setAct(dog, 2, env)
        cat.happy = 1f; dog.happy = 1f
        spawnHearts(catX, gy - 250 * k, env, 3); spawnHearts(dogX, gy - 250 * k, env, 3)
    }

    override fun swipe(dir: Dir, env: Env) {
        env.putInt("kk.sahne", (env.getInt("kk.sahne", 0) + 1) % SCENES.size)
    }

    private fun targets(pet: Hayvan, t: Float, env: Env) {
        val T = pet.T
        java.util.Arrays.fill(T, 0f)
        T[Hayvan.EYE] = 1f
        T[Hayvan.SQUASH] = 1f
        T[Hayvan.TAIL] = 1f
        T[Hayvan.SMILE] = 0.25f + pet.happy * 0.75f
        val d = t
        when (pet.act) {
            1 -> { T[Hayvan.LIE] = 1f; T[Hayvan.EYE] = 0f; T[Hayvan.SMILE] = 0.5f; T[Hayvan.TAIL] = 0.15f }
            2 -> { T[Hayvan.HEAD_DY] = 1f; T[Hayvan.EYE] = 0.7f; T[Hayvan.TAIL] = 1.6f; T[Hayvan.SMILE] = 0.8f }
            3 -> { // oyun: gözler topu/yumağı izler
                val ph = sin(d * 2.4f)
                T[Hayvan.LOOK_X] = ph; T[Hayvan.HEAD_ROT] = ph * 0.15f; T[Hayvan.HEAD_DX] = ph * 14f
                T[Hayvan.PAW_R] = if (!pet.dog) max(0f, sin(d * 5f)) else 0f
                T[Hayvan.TAIL] = 2f; T[Hayvan.SMILE] = 1f; T[Hayvan.MOUTH] = if (pet.dog) 0.4f else 0f; T[Hayvan.TONGUE] = if (pet.dog) 0.8f else 0f
            }
            4 -> if (pet.dog) { T[Hayvan.MOUTH] = 0.5f + 0.5f * max(0f, sin(d * 9f)); T[Hayvan.HEAD_DY] = -0.3f * max(0f, sin(d * 9f)); T[Hayvan.TAIL] = 2f; T[Hayvan.SMILE] = 0.5f }
                 else { T[Hayvan.PAW_L] = 1f; T[Hayvan.HEAD_ROT] = -0.35f; T[Hayvan.HEAD_DX] = -22f; T[Hayvan.EYE] = 0.35f; T[Hayvan.TONGUE] = 0.5f + 0.5f * sin(d * 6f); T[Hayvan.SMILE] = 0.7f }
            5 -> if (pet.dog) { T[Hayvan.PAW_L] = 1.2f; T[Hayvan.HEAD_ROT] = 0.3f; T[Hayvan.EYE] = 0.4f; T[Hayvan.SMILE] = 0.9f }
                 else { val ph = ease((sin(d * 1.6f) * 0.5f + 0.5f)); T[Hayvan.MOUTH] = 1f * ph; T[Hayvan.EYE] = 0.05f; T[Hayvan.HEAD_DY] = -0.4f * ph; T[Hayvan.SQUASH] = 1f + 0.12f * ph; T[Hayvan.PAW_L] = 0.6f * ph; T[Hayvan.PAW_R] = 0.6f * ph }
            6 -> if (pet.dog) { T[Hayvan.BEG] = 1f; T[Hayvan.EYE] = 1f; T[Hayvan.SMILE] = 1f; T[Hayvan.HEAD_ROT] = sin(d * 3f) * 0.12f; T[Hayvan.TAIL] = 2f }
                 else { T[Hayvan.MOUTH] = 0.5f + 0.5f * max(0f, sin(d * 7f)); T[Hayvan.HEAD_DY] = -0.25f; T[Hayvan.SMILE] = 0.7f }
            7 -> if (pet.dog) { T[Hayvan.SQUASH] = 1f + 0.06f * sin(d * 40f); T[Hayvan.HEAD_DX] = sin(d * 40f) * 8f; T[Hayvan.EARS] = 1.5f * sin(d * 40f); T[Hayvan.EYE] = 0.4f; T[Hayvan.SMILE] = 0.7f }
                 else { T[Hayvan.SPIN] = 1f; T[Hayvan.TAIL] = 2.5f; T[Hayvan.SMILE] = 0.8f }
            8 -> if (pet.dog) { T[Hayvan.MOUTH] = 0.35f; T[Hayvan.TONGUE] = 1f; T[Hayvan.SMILE] = 1f; T[Hayvan.TAIL] = 2f; T[Hayvan.SQUASH] = 1f + 0.015f * sin(d * 16f) }
                 else { val j = max(0f, sin(d * 3.2f)); T[Hayvan.JUMP] = j; T[Hayvan.SQUASH] = 1f - 0.1f * (1 - j); T[Hayvan.SMILE] = 1f; T[Hayvan.EYE] = 1f }
            9 -> { T[Hayvan.LOOK_X] = sin(d * 0.9f); T[Hayvan.LOOK_Y] = 0.5f * sin(d * 0.7f + 1); T[Hayvan.HEAD_DX] = sin(d * 0.9f) * 16f; T[Hayvan.HEAD_ROT] = sin(d * 0.9f) * 0.12f }
        }
        if (pet.act != 1) T[Hayvan.EARS] += 0.2f * sin(d * 0.8f)
        if (pet.walking && (pet.act == 0 || pet.act == 9 || pet.act == 8)) {
            T[Hayvan.PAW_L] = 0.35f * max(0f, sin(pet.phase)); T[Hayvan.PAW_R] = 0.35f * max(0f, -sin(pet.phase))
            T[Hayvan.HEAD_DX] = (if (pet.tx > pet.ox) 8f else -8f); T[Hayvan.TAIL] = 1.6f; T[Hayvan.SMILE] = 0.7f; T[Hayvan.SQUASH] = 1f + 0.02f * sin(pet.phase * 2)
        }
    }

    override fun draw(p: Painter, env: Env) {
        val now = env.uptime()
        val t = now / 1000f
        if (!started) {
            started = true; lastT = now
            val ci = env.getInt("kk.kedi", 0).mod(CAT_C.size)
            pickAct(cat, env); pickAct(dog, env)
        }
        val dt = min(0.1f, (now - lastT) / 1000f); lastT = now
        cat.color = CAT_C[env.getInt("kk.kedi", 0).mod(CAT_C.size)]
        dog.color = DOG_C[env.getInt("kk.kopek", 0).mod(DOG_C.size)]
        for (pet in listOf(cat, dog)) {
            if (now >= pet.nextAt) pickAct(pet, env)
            val el = (now - pet.since) / 1000f
            targets(pet, el, env)
            val sm = min(1f, dt * 6f)
            for (i in 0 until Hayvan.N) {
                // Hızlı dalgalanan değerler (silkeleme, havlama) gecikmesiz izlenir.
                val fast = (pet.act == 7 && i in intArrayOf(Hayvan.HEAD_DX, Hayvan.EARS, Hayvan.SQUASH)) || (pet.act == 4 && i == Hayvan.MOUTH) || (pet.act == 6 && i == Hayvan.MOUTH)
                pet.P[i] += (pet.T[i] - pet.P[i]) * (if (fast) min(1f, dt * 30f) else sm)
            }
            pet.happy = max(0f, pet.happy - dt * 0.08f)
            if (now > pet.blinkAt) { pet.blinkUntil = now + 140; pet.blinkAt = now + 2200 + rnd.nextInt(3000) }
        }

        val area = vw - inset
        val mode = env.getInt("kk.hayvan", 0).mod(3)
        showCat = mode != 1; showDog = mode != 0; single = mode != 2
        k = min(area / 640f, vh / 560f) * (if (single) 1.38f else 1.0f)
        gy = vh * (if (single) 0.9f else 0.86f)
        wander = if (single) area * 0.2f else area * 0.07f
        // kendi kendine dolaşma: ara sıra yeni bir yere yürür (yakına gelip uzaklaşır)
        for (pet in listOf(cat, dog)) {
            if (pet.act == 1) pet.walking = false
            if (!pet.walking && now > pet.nextWalk) {
                pet.nextWalk = now + 6000 + rnd.nextInt(7000)
                if (pet.act != 1 && (pet.act == 0 || pet.act == 9 || pet.act == 8) && rnd.nextInt(3) != 0) { pet.tx = (rnd.nextFloat() * 2 - 1) * wander; pet.tz = rnd.nextFloat() * 2 - 1; pet.walking = true }
            }
            if (pet.walking) {
                val d = pet.tx - pet.ox
                val sp = area * 0.12f * dt
                if (abs(d) < sp * 1.2f && abs(pet.tz - pet.oz) < 0.04f) pet.walking = false
                pet.ox += (if (abs(d) < sp) d else sp * if (d > 0) 1 else -1)
                pet.oz += (pet.tz - pet.oz) * min(1f, dt * 0.8f)
                pet.phase += dt * 7f
            } else pet.oz += (0f - pet.oz) * 0f
        }
        catX = if (single) inset + area * 0.5f else inset + area * 0.28f
        dogX = if (single) inset + area * 0.5f else inset + area * 0.74f
        catX += cat.ox; dogX += dog.ox
        val sc = scene(env)
        drawRoom(p, env, sc, t)

        // top / yumak
        drawToys(p, env, now, t)
        if (showCat) drawCat(p, cat, catX, gy + cat.oz * 26 * k, k * (1 + cat.oz * 0.12f), now, t, sc)
        if (showDog) drawDog(p, dog, dogX, gy + dog.oz * 26 * k, k * (1 + dog.oz * 0.12f), now, t, sc)

        // baloncuklar
        for (pet in listOf(cat, dog)) if (now < pet.bubbleUntil && (if (pet.dog) showDog else showCat)) {
            val bx = if (pet.dog) dogX else catX
            val a = min(1f, (pet.bubbleUntil - now) / 300f)
            val w = p.textWidth(pet.bubble, 30f * k, true) + 40 * k
            p.rect(bx - w / 2 + 40 * k, max(8f, gy - 400 * k), w, 54 * k, Col.alpha(Col.WHITE, 0.95f * a), 26f * k)
            p.poly(floatArrayOf(bx + 20 * k, gy - 348 * k, bx + 50 * k, gy - 348 * k, bx + 10 * k, gy - 320 * k), Col.alpha(Col.WHITE, 0.95f * a))
            p.text(pet.bubble, bx + 40 * k, gy - 373 * k, 30f * k, Col.alpha(0xFF2A2A30.toInt(), a), bold = true)
        }
        // kalpler
        val it = hearts.iterator()
        while (it.hasNext()) {
            val h = it.next()
            val age = (now - h.born) / 1000f
            if (age < 0) continue
            if (age > 2.2f) { it.remove(); continue }
            val a = if (age < 0.2f) age / 0.2f else max(0f, 1 - (age - 1.4f) / 0.8f)
            heart(p, h.x + h.vx * age + sin(age * 4) * 8, h.y - age * 90 * k, 16f * k * (1 + 0.2f * sin(age * 8)), Col.alpha(h.c, a.coerceIn(0f, 1f)))
        }
        // etkinlik adı (kısa süre)
        for ((i, pet) in listOf(cat, dog).withIndex()) {
            if (!(if (i == 0) showCat else showDog)) continue
            val age = (now - pet.since) / 1000f
            if (age < 2.2f && age > 0f) {
                val a = (1 - age / 2.2f).coerceIn(0f, 1f)
                p.text(pet.acts[pet.act], if (i == 0) catX else dogX, gy + 38 * k, 24f * k, Col.alpha(Col.WHITE, a * 0.9f))
            }
        }
    }

    private fun heart(p: Painter, x: Float, y: Float, s: Float, c: Int) {
        p.circle(x - s * 0.5f, y - s * 0.3f, s * 0.6f, c)
        p.circle(x + s * 0.5f, y - s * 0.3f, s * 0.6f, c)
        p.poly(floatArrayOf(x - s * 1.05f, y - s * 0.05f, x + s * 1.05f, y - s * 0.05f, x, y + s * 1.2f), c)
    }

    // ─── Oda ───
    private fun drawRoom(p: Painter, env: Env, sc: Int, t: Float) {
        val wall = when (sc) { 1 -> 0xFFF3E5CF.toInt(); 2 -> 0xFFEBC9A4.toInt(); else -> 0xFF232A45.toInt() }
        val wall2 = when (sc) { 1 -> 0xFFEBD8BC.toInt(); 2 -> 0xFFD9A982.toInt(); else -> 0xFF1B2138.toInt() }
        val floor = when (sc) { 1 -> 0xFFC99A66.toInt(); 2 -> 0xFFA97646.toInt(); else -> 0xFF3A3040.toInt() }
        p.rect(0f, 0f, vw, gy - 40 * k, wall)
        p.rect(0f, (gy - 40 * k) * 0.55f, vw, (gy - 40 * k) * 0.45f, wall2)
        p.rect(0f, gy - 60 * k, vw, 20 * k, fur(wall2, 0.9f))
        p.rect(0f, gy - 40 * k, vw, vh - gy + 40 * k, floor)
        for (i in 0 until 9) p.line(0f, gy - 40 * k + i * i * 2.2f * k + 12 * k, vw, gy - 40 * k + i * i * 2.2f * k + 12 * k, Col.alpha(Col.BG, 0.1f), 2f)
        // pencere
        val wx = inset + (vw - inset) * 0.5f; val wy = vh * 0.2f; val ww = 170 * k; val wh = 150 * k
        val sky = when (sc) { 1 -> 0xFF8FD3FF.toInt(); 2 -> 0xFFFFA86B.toInt(); else -> 0xFF0B1030.toInt() }
        p.rect(wx - ww / 2 - 8 * k, wy - 8 * k, ww + 16 * k, wh + 16 * k, 0xFFFFFFFF.toInt(), 10f * k)
        p.rect(wx - ww / 2, wy, ww, wh, sky, 6f * k)
        when (sc) {
            1 -> { p.circle(wx + 40 * k, wy + 40 * k, 24 * k, 0xFFFFE066.toInt()); p.circle(wx + 40 * k, wy + 40 * k, 38 * k, Col.alpha(0xFFFFE066.toInt(), 0.25f)); val cx = (wx - ww / 2 + ((t * 6) % (ww + 80)) - 40); ell(p, cx, wy + 90 * k, 34 * k, 12 * k, Col.alpha(Col.WHITE, 0.9f)); ell(p, cx + 20 * k, wy + 82 * k, 22 * k, 12 * k, Col.alpha(Col.WHITE, 0.9f)) }
            2 -> { p.circle(wx - 20 * k, wy + 110 * k, 32 * k, 0xFFFFD27A.toInt()); p.rect(wx - ww / 2, wy + 118 * k, ww, 32 * k, 0xFF7A4A3A.toInt()) }
            else -> { p.circle(wx + 30 * k, wy + 42 * k, 20 * k, 0xFFFFF3C4.toInt()); p.circle(wx + 38 * k, wy + 36 * k, 18 * k, sky); for (i in 0 until 14) { val tw = (sin(t * 2 + i * 1.7f) + 1) / 2; p.circle(wx - ww / 2 + 10 * k + ((i * 53) % (ww - 20 * k).toInt()), wy + 10 * k + ((i * 37) % (wh - 20 * k).toInt()), (1f + tw) * k, Col.alpha(Col.WHITE, 0.4f + tw * 0.6f)) } }
        }
        p.line(wx, wy, wx, wy + wh, Col.WHITE, 6f * k); p.line(wx - ww / 2, wy + wh / 2, wx + ww / 2, wy + wh / 2, Col.WHITE, 6f * k)
        // güneş ışığı yeri
        if (sc != 3) ell(p, wx + 20 * k, gy + 12 * k, 130 * k, 20 * k, Col.alpha(0xFFFFF0B0.toInt(), 0.22f))
        else p.rect(0f, 0f, vw, vh, Col.alpha(0xFF0A0A30.toInt(), 0.12f))
        // halı
        ell(p, wx, gy + 18 * k, (vw - inset) * 0.46f, 30 * k, fur(0xFF8E5A8E.toInt(), if (sc == 3) 0.55f else 1f))
        ell(p, wx, gy + 18 * k, (vw - inset) * 0.4f, 23 * k, fur(0xFFB886B8.toInt(), if (sc == 3) 0.55f else 1f))
    }

    private fun drawToys(p: Painter, env: Env, now: Long, t: Float) {
        // mama kapları
        for (side in 0..1) {
            if (!(if (side == 0) showCat else showDog)) continue
            val x = if (side == 0) (catX - cat.ox) + (if (single) 190 else 130) * k else (dogX - dog.ox) - (if (single) -190 else 140) * k
            val pet = if (side == 0) cat else dog
            val bc = if (side == 0) 0xFF5AA9E6.toInt() else 0xFFE6685A.toInt()
            ell(p, x, gy + 6 * k, 46 * k, 11 * k, Col.alpha(Col.BG, 0.25f))
            p.poly(floatArrayOf(x - 40 * k, gy - 22 * k, x + 40 * k, gy - 22 * k, x + 30 * k, gy + 6 * k, x - 30 * k, gy + 6 * k), bc)
            ell(p, x, gy - 22 * k, 40 * k, 9 * k, fur(bc, 0.75f))
            val full = if (pet.act == 2) max(0.1f, 1 - (now - pet.since) / 8000f) else 1f
            ell(p, x, gy - 23 * k, 33 * k, 6 * k, if (side == 0) 0xFFB5733A.toInt() else 0xFF9A5B33.toInt())
            if (full > 0.3f) for (i in 0 until 7) p.circle(x - 24 * k + i * 8 * k, gy - 26 * k - (i % 2) * 3 * k, 5 * k, 0xFFC98C4E.toInt())
        }
        // top / yumak (oyun etkinliği sırasında)
        val ageB = (now - ballT) / 1000f
        if ((cat.act == 3 || dog.act == 3) && ageB < 9f) {
            val mid = if (single) (if (showCat) catX else dogX) - (if (showCat) cat.ox else dog.ox) else (catX + dogX) / 2
            val x = mid + sin(t * 2.4f) * (if (single) 110f * k else (dogX - catX) * 0.34f)
            val bounce = abs(sin(t * 4.8f)) * 70 * k
            ell(p, x, gy + 8 * k, 20 * k, 5 * k, Col.alpha(Col.BG, 0.25f))
            p.circle(x, gy - 18 * k - bounce, 20 * k, 0xFFE63946.toInt())
            p.arc(x, gy - 18 * k - bounce, 20 * k, 200f, 110f, Col.WHITE, 4f * k)
            p.circle(x - 6 * k, gy - 25 * k - bounce, 5 * k, Col.alpha(Col.WHITE, 0.5f))
        }
    }

    // ─── Kedi ───
    private fun drawCat(p: Painter, c: Hayvan, x: Float, y0: Float, k: Float, now: Long, t: Float, sc: Int) {
        val P = c.P
        val base = c.color
        val belly = fur(base, 1.2f).let { if ((base shr 16 and 255) < 80) fur(base, 1.8f) else it }
        val dark = fur(base, 0.72f)
        val lie = P[Hayvan.LIE]
        val spin = P[Hayvan.SPIN]
        val jump = P[Hayvan.JUMP] * 70 * k
        val breath = sin(t * 2.1f) * 0.012f
        val y = y0 - jump - (if (c.walking) abs(sin(c.phase)) * 6 * k else 0f)
        ell(p, x, y0 + 4 * k, (95 - jump / k * 0.4f) * k, 14 * k, Col.alpha(Col.BG, 0.28f))
        if (lie > 0.5f) { drawCatSleep(p, c, x, y, k, t, base, belly, dark); return }
        p.save()
        if (spin > 0.2f) p.scale(cos(t * 9f) , 1f, x, y)
        // kuyruk
        val wag = sin(t * (2.2f + P[Hayvan.TAIL] * 2f)) * (0.35f + 0.2f * P[Hayvan.TAIL])
        var px = x + 52 * k; var py = y - 30 * k
        for (i in 0 until 14) {
            val f = i / 13f
            val a = -0.4f - f * 1.5f + wag * f
            val nx = px + cos(a) * 14 * k + 3 * k * f
            val ny = py + sin(a) * 14 * k - 3 * k
            limb(p, px, py, nx, ny, (26 - f * 9) * k, if (i > 11) dark else base)
            px = nx; py = ny
        }
        // arka bacaklar + gövde
        val sq = P[Hayvan.SQUASH] + breath
        ell(p, x, y - 80 * k, 68 * k, 82 * k * sq, base)
        ell(p, x + 36 * k, y - 70 * k, 28 * k, 56 * k, Col.alpha(0xFF000000.toInt(), 0.12f))
        ell(p, x, y - 70 * k, 38 * k, 58 * k * sq, belly)
        ell(p, x - 26 * k, y - 112 * k, 28 * k, 42 * k, Col.alpha(Col.WHITE, 0.12f))
        ell(p, x - 46 * k, y - 28 * k, 34 * k, 28 * k, base); ell(p, x + 46 * k, y - 28 * k, 34 * k, 28 * k, base)
        ell(p, x - 50 * k, y - 8 * k, 26 * k, 11 * k, belly); ell(p, x + 50 * k, y - 8 * k, 26 * k, 11 * k, belly)
        // çizgiler
        if ((base shr 16 and 255) > 150 && (base shr 8 and 255) < 170) for (i in -1..1) p.line(x + i * 22 * k, y - 140 * k, x + i * 30 * k, y - 112 * k, dark, 5f * k)
        // ön patiler
        val pl = P[Hayvan.PAW_L]; val pr = P[Hayvan.PAW_R]
        val eatDown = P[Hayvan.HEAD_DY].coerceAtLeast(0f)
        limb(p, x - 22 * k, y - 100 * k, x - 24 * k - pl * 6 * k, y - 18 * k - pl * 84 * k, 24 * k, base)
        ell(p, x - 24 * k - pl * 6 * k, y - 14 * k - pl * 86 * k, 17 * k, 12 * k, belly)
        limb(p, x + 22 * k, y - 100 * k, x + 24 * k + pr * 10 * k, y - 18 * k - pr * 54 * k, 24 * k, base)
        ell(p, x + 24 * k + pr * 10 * k, y - 14 * k - pr * 56 * k, 17 * k, 12 * k, belly)
        // baş
        val hx = x + P[Hayvan.HEAD_DX] * k
        val hy = y - 178 * k + P[Hayvan.HEAD_DY] * 62 * k + sin(t * 2.1f) * 1.5f * k
        val rot = P[Hayvan.HEAD_ROT] * 57.3f
        p.save(); p.rotate(rot, hx, hy + 30 * k)
        // kulaklar
        val ew = P[Hayvan.EARS] * 6f
        p.poly(floatArrayOf(hx - 58 * k, hy - 20 * k, hx - 50 * k, hy - 84 * k + ew, hx - 12 * k, hy - 52 * k), base)
        p.poly(floatArrayOf(hx + 58 * k, hy - 20 * k, hx + 50 * k, hy - 84 * k - ew, hx + 12 * k, hy - 52 * k), base)
        p.poly(floatArrayOf(hx - 50 * k, hy - 30 * k, hx - 46 * k, hy - 68 * k + ew, hx - 22 * k, hy - 50 * k), 0xFFF29BB0.toInt())
        p.poly(floatArrayOf(hx + 50 * k, hy - 30 * k, hx + 46 * k, hy - 68 * k - ew, hx + 22 * k, hy - 50 * k), 0xFFF29BB0.toInt())
        ell(p, hx, hy, 66 * k, 58 * k, base)
        ell(p, hx + 28 * k, hy + 20 * k, 34 * k, 28 * k, Col.alpha(0xFF000000.toInt(), 0.11f))
        ell(p, hx - 22 * k, hy - 22 * k, 30 * k, 20 * k, Col.alpha(Col.WHITE, 0.14f))
        ell(p, hx - 44 * k, hy + 22 * k, 24 * k, 18 * k, base); ell(p, hx + 44 * k, hy + 22 * k, 24 * k, 18 * k, base)
        ell(p, hx, hy + 22 * k, 30 * k, 22 * k, belly)
        // yüz
        face(p, c, hx, hy, k, now, false, base, belly)
        p.restore()
        p.restore()
        // yumak (oyun)
        if (c.act == 3) {
            val yx = x - 120 * k + sin(t * 2.4f) * 30 * k
            ell(p, yx, y0 + 6 * k, 20 * k, 5 * k, Col.alpha(Col.BG, 0.25f))
            p.circle(yx, y0 - 20 * k, 22 * k, 0xFFEE6A9A.toInt())
            for (i in -1..1) p.arc(yx, y0 - 20 * k, 22 * k, 20f + i * 50f + t * 80f, 90f, 0xFFFFA9C6.toInt(), 3f * k)
            p.line(yx + 14 * k, y0 - 8 * k, yx + 80 * k, y0 + 2 * k, 0xFFEE6A9A.toInt(), 3f * k)
        }
    }

    private fun drawCatSleep(p: Painter, c: Hayvan, x: Float, y: Float, k: Float, t: Float, base: Int, belly: Int, dark: Int) {
        val b = sin(t * 1.3f) * 0.025f
        ell(p, x, y - 40 * k, (112 + 112 * b) * k, (46 + 46 * b) * k, base)
        ell(p, x - 20 * k, y - 28 * k, 70 * k, 20 * k, belly)
        // kuyruk dolanmış
        for (i in 0 until 10) { val a = PI.toFloat() * (0.15f + i * 0.09f); p.circle(x + cos(a) * 92 * k - 10 * k, y - 18 * k + sin(a) * 26 * k, (11 - i * 0.2f) * k, if (i > 7) dark else base) }
        // baş patilerin üstünde
        val hx = x - 66 * k; val hy = y - 58 * k
        p.poly(floatArrayOf(hx - 48 * k, hy - 18 * k, hx - 40 * k, hy - 64 * k, hx - 6 * k, hy - 40 * k), base)
        p.poly(floatArrayOf(hx + 40 * k, hy - 20 * k, hx + 38 * k, hy - 64 * k, hx + 4 * k, hy - 40 * k), base)
        ell(p, hx, hy, 52 * k, 44 * k, base)
        ell(p, hx - 28 * k, hy + 30 * k, 26 * k, 12 * k, belly); ell(p, hx + 22 * k, hy + 32 * k, 26 * k, 12 * k, belly)
        p.arc(hx - 18 * k, hy - 2 * k, 11 * k, 20f, 140f, 0xFF2A2A30.toInt(), 4f * k)
        p.arc(hx + 18 * k, hy - 2 * k, 11 * k, 20f, 140f, 0xFF2A2A30.toInt(), 4f * k)
        p.poly(floatArrayOf(hx - 6 * k, hy + 10 * k, hx + 6 * k, hy + 10 * k, hx, hy + 17 * k), 0xFFF28BA3.toInt())
        ell(p, hx - 36 * k, hy + 12 * k, 11 * k, 6 * k, Col.alpha(0xFFFF8FB1.toInt(), 0.5f)); ell(p, hx + 36 * k, hy + 12 * k, 11 * k, 6 * k, Col.alpha(0xFFFF8FB1.toInt(), 0.5f))
        zzz(p, hx + 60 * k, hy - 40 * k, k, t)
    }

    private fun zzz(p: Painter, x: Float, y: Float, k: Float, t: Float) {
        for (i in 0 until 3) {
            val f = ((t * 0.4f + i / 3f) % 1f)
            p.text("z", x + f * 40 * k, y - f * 80 * k, (18 + i * 8) * k, Col.alpha(Col.WHITE, sin(f * PI.toFloat())), bold = true)
        }
    }

    // ortak yüz çizimi
    private fun face(p: Painter, c: Hayvan, hx: Float, hy: Float, k: Float, now: Long, dog: Boolean, base: Int, belly: Int) {
        val P = c.P
        val blink = now < c.blinkUntil
        val eye = if (blink) 0f else P[Hayvan.EYE]
        val smile = P[Hayvan.SMILE]
        val ex = 26 * k; val ey = hy - 4 * k
        val lx = P[Hayvan.LOOK_X] * 5 * k; val ly = P[Hayvan.LOOK_Y] * 4 * k
        val iris = if (dog) 0xFF3B2A1E.toInt() else 0xFF7BD66B.toInt()
        for (s in intArrayOf(-1, 1)) {
            val x = hx + s * ex
            if (eye < 0.15f || (smile > 0.9f && c.happy > 0.6f && !blink && c.act != 3 && false)) {
                p.arc(x, ey + 4 * k, 11 * k, 200f, 140f, 0xFF2A2A30.toInt(), 4f * k)
            } else if (c.happy > 0.75f && smile > 0.95f && (c.act == 8 || c.act == 6 && dog)) {
                p.arc(x, ey + 8 * k, 11 * k, 200f, 140f, 0xFF2A2A30.toInt(), 4.5f * k)   // ^ ^ mutlu gözler
            } else {
                val h = 17 * k * eye.coerceIn(0.2f, 1f)
                if (dog) { ell(p, x, ey, 11 * k, h, 0xFF22160F.toInt()); ell(p, x + lx * 0.6f, ey + ly, 4 * k, 4 * k * eye, Col.WHITE); p.circle(x - 3 * k + lx * 0.6f, ey - 5 * k * eye, 3.4f * k, Col.WHITE) }
                else {
                    ell(p, x, ey, 14 * k, h, iris); ell(p, x + lx, ey + ly, 5 * k, h * 0.85f, 0xFF15121A.toInt())
                    p.circle(x - 4 * k + lx, ey - 6 * k * eye, 3.6f * k, Col.WHITE)
                }
            }
        }
        // yanaklar (gülümseme)
        val bl = (0.15f + smile * 0.5f).coerceAtMost(0.7f)
        ell(p, hx - 46 * k, hy + 14 * k, 12 * k, 7 * k, Col.alpha(0xFFFF6F91.toInt(), bl)); ell(p, hx + 46 * k, hy + 14 * k, 12 * k, 7 * k, Col.alpha(0xFFFF6F91.toInt(), bl))
        val my = hy + 26 * k
        if (dog) {
            ell(p, hx, hy + 18 * k, 34 * k, 24 * k, belly)
            ell(p, hx, hy + 8 * k, 14 * k, 10 * k, 0xFF1B1B20.toInt())
            p.circle(hx - 4 * k, hy + 5 * k, 3 * k, Col.alpha(Col.WHITE, 0.6f))
        } else {
            p.poly(floatArrayOf(hx - 8 * k, hy + 12 * k, hx + 8 * k, hy + 12 * k, hx, hy + 22 * k), 0xFFF28BA3.toInt())
            for (s in intArrayOf(-1, 1)) for (i in -1..1) p.line(hx + s * 30 * k, hy + 20 * k + i * 6 * k, hx + s * (72 + 6 * (1 - abs(i))) * k, hy + 14 * k + i * 11 * k, Col.alpha(Col.WHITE, 0.85f), 2f * k)
        }
        val open = P[Hayvan.MOUTH]
        val ny = if (dog) hy + 17 * k else hy + 22 * k
        if (open > 0.1f) {
            val oh = (8 + open * 26) * k
            p.circle(hx, ny + oh * 0.55f, oh * 0.8f * (if (dog) 1.1f else 0.9f), 0xFF5A1E2B.toInt())
            ell(p, hx, ny + oh * 0.95f, 12 * k, oh * 0.36f, 0xFFF2778F.toInt())
        } else {
            val w = (12 + smile * 8) * k
            val dep = (4 + smile * 10) * k
            p.arc(hx - w * 0.55f, ny + 2 * k, w * 0.6f, 20f, 140f, 0xFF3A2A2A.toInt(), 3.4f * k)
            p.arc(hx + w * 0.55f, ny + 2 * k, w * 0.6f, 20f, 140f, 0xFF3A2A2A.toInt(), 3.4f * k)
            if (smile > 0.6f) p.arc(hx, ny - 2 * k, w * 1.5f + dep, 35f, 110f, Col.alpha(0xFF3A2A2A.toInt(), (smile - 0.6f) * 2f), 3f * k)
            val tg = P[Hayvan.TONGUE]
            if (tg > 0.05f) { ell(p, hx + 4 * k, ny + (14 + tg * 4) * k, 8 * k, (8 + 8 * tg) * k, 0xFFF2778F.toInt()); p.line(hx + 4 * k, ny + 8 * k, hx + 4 * k, ny + (20 + tg * 6) * k, Col.alpha(0xFFB04060.toInt(), 0.8f), 1.6f * k) }
        }
    }

    // ─── Köpek ───
    private fun drawDog(p: Painter, d: Hayvan, x: Float, y0: Float, k: Float, now: Long, t: Float, sc: Int) {
        val P = d.P
        val base = d.color
        val belly = fur(base, 1.18f).let { if ((base shr 16 and 255) < 80) fur(base, 2f) else it }
        val dark = fur(base, 0.62f)
        val beg = P[Hayvan.BEG]
        val y = y0 - (if (d.walking) abs(sin(d.phase)) * 6 * k else 0f)
        ell(p, x, y0 + 4 * k, 110 * k, 15 * k, Col.alpha(Col.BG, 0.28f))
        if (P[Hayvan.LIE] > 0.5f) { drawDogSleep(p, d, x, y, k, t, base, belly, dark); return }
        val sq = P[Hayvan.SQUASH] + sin(t * 2f) * 0.012f
        val shake = if (d.act == 7) P[Hayvan.HEAD_DX] * 0.5f * k else 0f
        p.save(); p.translate(shake, 0f)
        // kuyruk (sallanır)
        val wag = sin(t * (6f + P[Hayvan.TAIL] * 3f)) * (0.25f + 0.2f * P[Hayvan.TAIL])
        var px = x + 54 * k; var py = y - 40 * k
        for (i in 0 until 9) { val f = i / 8f; val a = -0.6f - f * 0.6f + wag; val nx = px + cos(a) * 16 * k; val ny = py + sin(a) * 16 * k; limb(p, px, py, nx, ny, (28 - f * 10) * k, base); px = nx; py = ny }
        // gövde
        val lift = beg * 40 * k
        ell(p, x, y - 90 * k - lift * 0.3f, 76 * k, 92 * k * sq, base)
        ell(p, x + 40 * k, y - 80 * k - lift * 0.3f, 28 * k, 58 * k, Col.alpha(0xFF000000.toInt(), 0.12f))
        ell(p, x - 28 * k, y - 126 * k - lift * 0.3f, 30 * k, 44 * k, Col.alpha(Col.WHITE, 0.12f))
        ell(p, x, y - 76 * k - lift * 0.3f, 44 * k, 64 * k * sq, belly)
        ell(p, x - 56 * k, y - 30 * k, 38 * k, 30 * k, base); ell(p, x + 56 * k, y - 30 * k, 38 * k, 30 * k, base)
        ell(p, x - 62 * k, y - 8 * k, 30 * k, 11 * k, belly); ell(p, x + 62 * k, y - 8 * k, 30 * k, 11 * k, belly)
        // ön bacaklar
        val pl = P[Hayvan.PAW_L]
        val lx = x - 24 * k; val rx = x + 26 * k
        if (beg > 0.3f) {
            val bob = sin(t * 7f) * 6 * k
            limb(p, lx, y - 120 * k, lx - 14 * k, y - 160 * k + bob, 26 * k, base); ell(p, lx - 14 * k, y - 160 * k + bob, 17 * k, 13 * k, belly)
            limb(p, rx, y - 120 * k, rx + 14 * k, y - 160 * k - bob, 26 * k, base); ell(p, rx + 14 * k, y - 160 * k - bob, 17 * k, 13 * k, belly)
        } else {
            limb(p, lx, y - 110 * k, lx, y - 16 * k - pl * 50 * k, 26 * k, base); ell(p, lx, y - 12 * k - pl * 50 * k, 20 * k, 12 * k, belly)
            val prr = P[Hayvan.PAW_R]
            limb(p, rx, y - 110 * k, rx, y - 16 * k - prr * 50 * k, 26 * k, base); ell(p, rx, y - 12 * k - prr * 50 * k, 20 * k, 12 * k, belly)
        }
        // baş
        val eatDown = P[Hayvan.HEAD_DY]
        val hx = x + P[Hayvan.HEAD_DX] * k
        val hy = y - 186 * k + eatDown * 70 * k - beg * 30 * k - lift * 0.4f + sin(t * 2f) * 1.5f * k
        p.save(); p.rotate(P[Hayvan.HEAD_ROT] * 57.3f, hx, hy + 30 * k)
        ell(p, hx, hy, 70 * k, 62 * k, base)
        ell(p, hx + 30 * k, hy + 22 * k, 36 * k, 28 * k, Col.alpha(0xFF000000.toInt(), 0.11f))
        ell(p, hx - 24 * k, hy - 24 * k, 32 * k, 22 * k, Col.alpha(Col.WHITE, 0.14f))
        // kulaklar
        val ew = P[Hayvan.EARS] * 10f
        ell(p, hx - 64 * k, hy + 6 * k, 22 * k, 46 * k, dark, 14f + ew * 4 + sin(t * 1.5f) * 2)
        ell(p, hx + 64 * k, hy + 6 * k, 22 * k, 46 * k, dark, -14f - ew * 4 - sin(t * 1.5f + 1) * 2)
        ell(p, hx, hy - 8 * k, 28 * k, 22 * k, belly)  // alın lekesi
        face(p, d, hx, hy, k, now, true, base, belly)
        p.restore()
        // kulak kaşıma
        if (d.act == 5) { val sc2 = sin(t * 14f) * 8 * k; limb(p, x + 44 * k, y - 60 * k, hx + 50 * k + sc2, hy + 40 * k, 20 * k, base); ell(p, hx + 52 * k + sc2, hy + 42 * k, 15 * k, 11 * k, belly) }
        p.restore()
    }

    private fun drawDogSleep(p: Painter, d: Hayvan, x: Float, y: Float, k: Float, t: Float, base: Int, belly: Int, dark: Int) {
        val b = sin(t * 1.3f) * 0.03f
        ell(p, x + 10 * k, y - 44 * k, (125 + 125 * b) * k, (52 + 52 * b) * k, base)
        ell(p, x + 30 * k, y - 28 * k, 80 * k, 20 * k, belly)
        ell(p, x + 96 * k, y - 28 * k, 38 * k, 26 * k, base)
        for (i in 0 until 6) p.circle(x + 130 * k + i * 12 * k, y - 36 * k - i * 3 * k + sin(t * 1f) * 2 * k, (11 - i) * k, base)
        val hx = x - 86 * k; val hy = y - 52 * k
        ell(p, hx - 16 * k, hy + 14 * k, 30 * k, 16 * k, belly); ell(p, hx + 24 * k, hy + 28 * k, 38 * k, 14 * k, belly)
        ell(p, hx, hy, 56 * k, 48 * k, base)
        ell(p, hx - 50 * k, hy + 8 * k, 18 * k, 36 * k, dark, 20f); ell(p, hx + 50 * k, hy + 8 * k, 18 * k, 36 * k, dark, -20f)
        ell(p, hx - 6 * k, hy + 14 * k, 30 * k, 20 * k, belly)
        ell(p, hx - 8 * k, hy + 6 * k, 12 * k, 8 * k, 0xFF1B1B20.toInt())
        p.arc(hx - 22 * k, hy - 8 * k, 10 * k, 20f, 140f, 0xFF2A2A30.toInt(), 4f * k)
        p.arc(hx + 18 * k, hy - 8 * k, 10 * k, 20f, 140f, 0xFF2A2A30.toInt(), 4f * k)
        zzz(p, hx + 50 * k, hy - 40 * k, k, t)
    }
}
