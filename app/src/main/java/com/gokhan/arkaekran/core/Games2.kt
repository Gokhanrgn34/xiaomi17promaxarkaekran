package com.gokhan.arkaekran.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

private const val W = Page.W
private const val H = Page.H

private fun record(env: Env, id: String, score: Int): Int {
    val best = env.getInt("$id.rekor", 0)
    if (score > best) env.putInt("$id.rekor", score)
    return maxOf(best, score)
}

private fun card(p: Painter, title: String, sub: String, color: Int) {
    p.rect(60f, 160f, W - 120, 160f, Col.alpha(Col.BG, 0.88f), 36f)
    p.text(title, W / 2, 215f, 50f, color, bold = true)
    p.text(sub, W / 2, 280f, 28f, Col.WHITE)
}

/** Ortak zaman adımı: bekliyor (0), oynuyor (1), bitti (2). */
abstract class Arcade(id: String, title: String) : Page(id, title, "Oyunlar") {
    protected var state = 0
    protected var score = 0
    private var last = 0L
    override val fps get() = if (state == 1) 45 else 1
    override fun leave(env: Env) { if (state == 1) state = 0 }
    protected fun begin(env: Env) { score = 0; state = 1; last = env.uptime(); reset() }
    protected abstract fun reset()
    protected abstract fun step(dt: Float, env: Env)
    protected abstract fun paint(p: Painter, env: Env)
    protected open val help: String get() = "Başlamak için dokun"
    protected fun over(env: Env) { state = 2; env.vibrate(220) }
    override fun draw(p: Painter, env: Env) {
        if (state == 1) {
            val dt = ((env.uptime() - last) / 1000f).coerceIn(0f, 0.05f)
            last = env.uptime()
            step(dt, env)
        }
        paint(p, env)
        val best = record(env, id, score)
        if (state == 0) card(p, title, "$help · rekor $best", env.accent)
        if (state == 2) card(p, "Oyun bitti", "Skor $score · rekor $best", Col.RED)
    }
}

class Tetris(private val random: Random = Random.Default) : Arcade("tetris", "Tetris") {
    private val cols = 10
    private val rows = 18
    private var board = IntArray(180)
    private var piece = listOf<Pair<Int, Int>>()
    private var color = 0
    private var px = 4
    private var py = 0
    private var fall = 0f
    override val usesSwipe get() = true
    override val help get() = "Dokun: sol/sağ/çevir · aşağı kaydır"
    private val shapes = listOf(
        listOf(0 to 0, -1 to 0, 1 to 0, 2 to 0), listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), listOf(0 to 0, -1 to 0, 1 to 0, 0 to 1),
        listOf(0 to 0, -1 to 0, 0 to 1, 1 to 1), listOf(0 to 0, 1 to 0, 0 to 1, -1 to 1), listOf(0 to 0, -1 to 0, 1 to 0, 1 to 1),
        listOf(0 to 0, -1 to 0, 1 to 0, -1 to 1),
    )

    override fun reset() { board = IntArray(180); spawn() }
    private fun fits(cells: List<Pair<Int, Int>>, x: Int, y: Int) = cells.all { (dx, dy) ->
        x + dx in 0 until cols && y + dy < rows && (y + dy < 0 || board[(y + dy) * cols + x + dx] == 0)
    }
    private fun spawn() {
        color = random.nextInt(shapes.size); piece = shapes[color]; px = 4; py = 0
    }
    private fun lock(env: Env) {
        for ((dx, dy) in piece) if (py + dy >= 0) board[(py + dy) * cols + px + dx] = color + 1
        val kept = (0 until rows).map { r -> board.copyOfRange(r * cols, r * cols + cols) }.filter { row -> row.any { it == 0 } }
        val cleared = rows - kept.size
        if (cleared > 0) {
            board = IntArray(180)
            for ((i, row) in kept.withIndex()) row.copyInto(board, (cleared + i) * cols)
            score += cleared * cleared * 100
            env.vibrate(60)
        }
        spawn()
        if (!fits(piece, px, py)) over(env)
    }
    private fun down(env: Env) { if (fits(piece, px, py + 1)) py++ else lock(env) }
    override fun step(dt: Float, env: Env) {
        fall += dt
        if (fall >= maxOf(0.12f, 0.6f - score / 6000f)) { fall = 0f; down(env) }
    }
    private fun rotate() {
        if (color == 1) return
        val turned = piece.map { (x, y) -> -y to x }
        for (shift in intArrayOf(0, -1, 1, -2, 2)) if (fits(turned, px + shift, py)) { piece = turned; px += shift; return }
    }
    override fun paint(p: Painter, env: Env) {
        val size = 26f
        val left = (W - cols * size) / 2
        p.rect(left - 4, 2f, cols * size + 8, rows * size + 8, Col.DARK, 10f)
        fun cell(x: Int, y: Int, c: Int) = p.rect(left + x * size + 1, 6 + y * size + 1, size - 2, size - 2, Col.ACCENTS[c % 8], 5f)
        for (i in board.indices) if (board[i] > 0) cell(i % cols, i / cols, board[i] - 1)
        if (state == 1) for ((dx, dy) in piece) if (py + dy >= 0) cell(px + dx, py + dy, color)
        p.text("Skor", 90f, 80f, 28f, Col.GRAY)
        p.text(score.toString(), 90f, 130f, 48f, Col.WHITE, bold = true)
        p.text("◀", 90f, 330f, 80f, Col.GRAY)
        p.text("▶", 550f, 330f, 80f, Col.GRAY)
        p.text("⟳", 550f, 110f, 80f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state != 1) { begin(env); return }
        when {
            x < 190 -> if (fits(piece, px - 1, py)) px--
            x > 450 && y > 220 -> if (fits(piece, px + 1, py)) px++
            else -> rotate()
        }
    }
    override fun swipe(dir: Dir, env: Env) {
        if (state != 1) return
        when (dir) {
            Dir.DOWN -> { while (fits(piece, px, py + 1)) py++; lock(env) }
            Dir.LEFT -> if (fits(piece, px - 1, py)) px--
            Dir.RIGHT -> if (fits(piece, px + 1, py)) px++
            Dir.UP -> rotate()
        }
    }
}

class Pong : Arcade("pong", "Pong") {
    private var bx = 320f
    private var by = 240f
    private var vx = 300f
    private var vy = 180f
    private var mine = 240f
    private var theirs = 240f
    override val help get() = "Dokunarak raketini taşı"
    override fun reset() { bx = 320f; by = 240f; vx = -300f; vy = 170f; mine = 240f; theirs = 240f }
    override fun step(dt: Float, env: Env) {
        bx += vx * dt; by += vy * dt
        if (by < 12) vy = abs(vy)
        if (by > H - 12) vy = -abs(vy)
        theirs += (by - theirs).coerceIn(-190 * dt, 190 * dt)
        if (vx < 0 && bx < 44 && bx > 20 && abs(by - mine) < 70) { vx = -vx * 1.06f; vy = (by - mine) * 5; score++; env.vibrate(15) }
        if (vx > 0 && bx > W - 44 && bx < W - 20 && abs(by - theirs) < 70) { vx = -vx; vy += (by - theirs) * 2 }
        if (bx < -10) over(env)
        if (bx > W + 10) { score += 5; bx = 320f; vx = -300f }
    }
    override fun paint(p: Painter, env: Env) {
        for (i in 0 until 12) p.rect(W / 2 - 3, i * 42f + 8, 6f, 24f, Col.DARK)
        p.rect(18f, mine - 60, 18f, 120f, env.accent, 9f)
        p.rect(W - 36, theirs - 60, 18f, 120f, Col.WHITE, 9f)
        p.circle(bx, by, 13f, Col.WHITE)
        p.text(score.toString(), W / 2 - 60, 40f, 44f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (state != 1) begin(env) else mine = y.coerceIn(60f, H - 60) }
}

class WhackAMole(private val random: Random = Random.Default) : Arcade("kostebek", "Köstebek Vur") {
    private var mole = 4
    private var moveIn = 0f
    private var time = 30f
    override fun reset() { time = 30f; mole = 4; moveIn = 1f }
    override fun step(dt: Float, env: Env) {
        time -= dt; moveIn -= dt
        if (moveIn <= 0) { mole = (mole + 1 + random.nextInt(8)) % 9; moveIn = maxOf(0.45f, 1.1f - score * 0.02f) }
        if (time <= 0) over(env)
    }
    override fun paint(p: Painter, env: Env) {
        for (i in 0 until 9) {
            val x = 170f + (i % 3) * 150f
            val y = 90f + (i / 3) * 150f
            p.circle(x, y + 20, 64f, 0xFF3E2A1A.toInt())
            if (i == mole && state == 1) {
                p.circle(x, y, 52f, 0xFF8D5524.toInt())
                p.circle(x - 18, y - 12, 8f, Col.BG); p.circle(x + 18, y - 12, 8f, Col.BG)
                p.circle(x, y + 12, 13f, Col.PINK)
            }
        }
        p.text("Skor $score", 14f, 30f, 28f, Col.WHITE, Align.LEFT)
        p.text("${maxOf(0, time.toInt())} sn", W - 14, 30f, 28f, env.accent, Align.RIGHT)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state != 1) { begin(env); return }
        if (hypot(x - (170f + (mole % 3) * 150f), y - (90f + (mole / 3) * 150f)) < 72) { score++; moveIn = 0f; env.vibrate(30) }
    }
}

class CarRace(private val random: Random = Random.Default) : Arcade("araba", "Araba Yarışı") {
    private var lane = 1
    private val cars = ArrayList<FloatArray>() // şerit, y
    private var road = 0f
    private var passed = 0
    override val usesSwipe get() = true
    override val help get() = "Sola/sağa dokun veya kaydır"
    override fun reset() { lane = 1; cars.clear(); passed = 0 }
    override fun step(dt: Float, env: Env) {
        val speed = 260f + passed * 8
        road = (road + speed * dt) % 80
        for (c in cars) c[1] += speed * dt
        passed += cars.count { it[1] > H + 60 }
        cars.removeAll { it[1] > H + 60 }
        score = passed
        if (cars.isEmpty() || cars.last()[1] > 210) cars.add(floatArrayOf(random.nextInt(3).toFloat(), -80f))
        if (cars.any { it[0].toInt() == lane && abs(it[1] - 400) < 92 }) over(env)
    }
    private fun car(p: Painter, x: Float, y: Float, color: Int) {
        p.rect(x - 34, y - 48, 68f, 96f, color, 18f)
        p.rect(x - 24, y - 22, 48f, 28f, Col.alpha(Col.BG, 0.7f), 8f)
        for (s in intArrayOf(-1, 1)) for (e in intArrayOf(-1, 1)) p.rect(x + s * 38 - 7, y + e * 28 - 15, 14f, 30f, Col.GRAY, 5f)
    }
    override fun paint(p: Painter, env: Env) {
        p.rect(140f, 0f, 360f, H, Col.DARK)
        for (l in 1..2) for (i in -1..6) p.rect(140f + l * 120 - 4, i * 80 + road, 8f, 44f, Col.GRAY)
        for (c in cars) car(p, 200f + c[0] * 120, c[1], Col.RED)
        car(p, 200f + lane * 120f, 400f, env.accent)
        p.text(score.toString(), 70f, 60f, 48f, Col.WHITE, bold = true)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state != 1) begin(env) else lane = (lane + if (x < W / 2) -1 else 1).coerceIn(0, 2)
    }
    override fun swipe(dir: Dir, env: Env) {
        if (dir == Dir.LEFT) lane = maxOf(0, lane - 1) else if (dir == Dir.RIGHT) lane = minOf(2, lane + 1)
    }
}

/** Telefonu eğerek topu çıkışa götür. */
class Maze(private val random: Random = Random.Default) : Arcade("labirent", "Eğim Labirenti") {
    private val cols = 8
    private val rows = 6
    private val cell = 80f
    private var right = BooleanArray(48) // sağında duvar
    private var below = BooleanArray(48)
    private var x = 40f
    private var y = 40f
    private var vx = 0f
    private var vy = 0f
    override val needs get() = setOf(Need.TILT)
    override val help get() = "Telefonu eğerek yeşile ulaş"
    override fun reset() { build(); x = 40f; y = 40f; vx = 0f; vy = 0f }

    /** Derinlik öncelikli kazı: her hücreye tek yoldan ulaşılır. */
    private fun build() {
        right = BooleanArray(48) { true }; below = BooleanArray(48) { true }
        val seen = BooleanArray(48)
        val stack = ArrayList<Int>()
        stack.add(0); seen[0] = true
        while (stack.isNotEmpty()) {
            val c = stack.last()
            val next = listOfNotNull(
                (c - 1).takeIf { c % cols > 0 }, (c + 1).takeIf { c % cols < cols - 1 },
                (c - cols).takeIf { it >= 0 }, (c + cols).takeIf { it < 48 },
            ).filter { !seen[it] }
            if (next.isEmpty()) { stack.removeAt(stack.size - 1); continue }
            val n = next[random.nextInt(next.size)]
            when (n - c) { 1 -> right[c] = false; -1 -> right[n] = false; cols -> below[c] = false; else -> below[n] = false }
            seen[n] = true; stack.add(n)
        }
    }

    override fun step(dt: Float, env: Env) {
        val tilt = env.tilt() ?: return
        // Terazide kabarcık yükseğe kaçar; top ise aşağı yuvarlanır.
        vx = (vx - tilt.first * 28 * dt) * 0.97f
        vy = (vy - tilt.second * 28 * dt) * 0.97f
        val r = 18f
        repeat(4) {
            val col = (x / cell).toInt().coerceIn(0, cols - 1)
            val row = (y / cell).toInt().coerceIn(0, rows - 1)
            val i = row * cols + col
            var nx = x + vx.coerceIn(-300f, 300f) * dt / 4
            var ny = y + vy.coerceIn(-300f, 300f) * dt / 4
            if (nx + r > (col + 1) * cell && (right[i] || col == cols - 1)) { nx = (col + 1) * cell - r; vx = 0f }
            if (nx - r < col * cell && (col == 0 || right[i - 1])) { nx = col * cell + r; vx = 0f }
            if (ny + r > (row + 1) * cell && (below[i] || row == rows - 1)) { ny = (row + 1) * cell - r; vy = 0f }
            if (ny - r < row * cell && (row == 0 || below[i - cols])) { ny = row * cell + r; vy = 0f }
            x = nx; y = ny
        }
        if (x > (cols - 1) * cell && y > (rows - 1) * cell) { score++; env.vibrate(150); reset() }
    }

    override fun paint(p: Painter, env: Env) {
        p.rect((cols - 1) * cell + 12, (rows - 1) * cell + 12, 56f, 56f, Col.GREEN, 14f)
        for (i in 0 until 48) {
            val cx = (i % cols) * cell
            val cy = (i / cols) * cell
            if (right[i] && i % cols < cols - 1) p.line(cx + cell, cy, cx + cell, cy + cell, Col.WHITE, 6f)
            if (below[i] && i / cols < rows - 1) p.line(cx, cy + cell, cx + cell, cy + cell, Col.WHITE, 6f)
        }
        p.rect(2f, 2f, W - 4, H - 4, Col.WHITE, 8f, 4f)
        if (state == 1) p.circle(x, y, 18f, env.accent)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (state != 1) begin(env) }
}

class SpaceShooter(private val random: Random = Random.Default) : Arcade("uzay", "Uzay Savaşı") {
    private var ship = 320f
    private var target = 320f
    private var cooldown = 0f
    private val shots = ArrayList<FloatArray>()
    private val rocks = ArrayList<FloatArray>() // x, y, yarıçap
    override val help get() = "Dokun: gemiyi götür (otomatik ateş)"
    override fun reset() { ship = 320f; target = 320f; shots.clear(); rocks.clear() }
    override fun step(dt: Float, env: Env) {
        ship += (target - ship).coerceIn(-520 * dt, 520 * dt)
        cooldown -= dt
        if (cooldown <= 0) { shots.add(floatArrayOf(ship, 420f)); cooldown = 0.28f }
        for (s in shots) s[1] -= 560 * dt
        shots.removeAll { it[1] < -10 }
        for (r in rocks) r[1] += (90 + score * 2) * dt
        if (random.nextFloat() < dt * (1.1f + score * 0.02f)) rocks.add(floatArrayOf(40 + random.nextFloat() * 560, -30f, 20 + random.nextFloat() * 24))
        val dead = HashSet<FloatArray>()
        for (r in rocks) for (s in shots) if (r !in dead && hypot(r[0] - s[0], r[1] - s[1]) < r[2] + 8) { dead.add(r); s[1] = -100f; score++ }
        rocks.removeAll(dead)
        if (rocks.any { it[1] > H || hypot(it[0] - ship, it[1] - 440) < it[2] + 24 }) over(env)
    }
    override fun paint(p: Painter, env: Env) {
        for (i in 0 until 40) p.circle(noise(i) * W, (noise(i, 1) * H + env.uptime() / 25f) % H, 2f, Col.GRAY)
        for (s in shots) p.rect(s[0] - 3, s[1] - 12, 6f, 24f, Col.YELLOW, 3f)
        for (r in rocks) p.circle(r[0], r[1], r[2], 0xFF8D6E63.toInt())
        p.poly(floatArrayOf(ship, 412f, ship + 34, 466f, ship, 452f, ship - 34, 466f), env.accent)
        p.text(score.toString(), 20f, 36f, 40f, Col.WHITE, Align.LEFT, bold = true)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (state != 1) begin(env) else target = x.coerceIn(34f, W - 34) }
}

class MathQuiz(private val random: Random = Random.Default) : Arcade("matematik", "Hızlı Matematik") {
    private var question = ""
    private var options = listOf<Int>()
    private var answer = 0
    private var time = 0f
    private fun button(i: Int) = Button(20f + (i % 2) * 310f, 250f + (i / 2) * 110f, 290f, 100f)
    override fun reset() = ask()
    private fun ask() {
        val max = 10 + score * 2
        var a = 2 + random.nextInt(max)
        val b = 2 + random.nextInt(max)
        question = when (random.nextInt(3)) {
            0 -> { answer = a + b; "$a + $b" }
            1 -> { if (a < b) a = b + random.nextInt(9); answer = a - b; "$a − $b" }
            else -> { val x = 2 + random.nextInt(9); val y = 2 + random.nextInt(9); answer = x * y; "$x × $y" }
        }
        val set = linkedSetOf(answer)
        while (set.size < 4) set.add(maxOf(0, answer + random.nextInt(11) - 5))
        options = set.shuffled(random)
        time = maxOf(3f, 8f - score * 0.15f)
    }
    override fun step(dt: Float, env: Env) { time -= dt; if (time <= 0) over(env) }
    override fun paint(p: Painter, env: Env) {
        if (state != 1) return
        p.rect(20f, 12f, maxOf(0f, 600 * time / 8), 14f, env.accent, 7f)
        p.text(question, W / 2, 130f, 120f, Col.WHITE, bold = true)
        p.text("Skor $score", W / 2, 215f, 28f, Col.GRAY)
        for ((i, o) in options.withIndex()) button(i).draw(p, o.toString(), size = 52f)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state != 1) { begin(env); return }
        val i = (0..3).firstOrNull { button(it).hit(x, y) } ?: return
        if (options[i] == answer) { score++; env.vibrate(25); ask() } else over(env)
    }
}

class ConnectFour : Page("dortlu", "Dördü Bağla", "Oyunlar") {
    private var board = IntArray(42)
    private var winner = 0
    private fun drop(col: Int, who: Int): Int {
        for (r in 5 downTo 0) if (board[r * 7 + col] == 0) { board[r * 7 + col] = who; return r * 7 + col }
        return -1
    }
    private fun wins(i: Int): Boolean {
        val who = board[i]
        for ((dx, dy) in listOf(1 to 0, 0 to 1, 1 to 1, 1 to -1)) {
            var n = 1
            for (s in intArrayOf(1, -1)) {
                var x = i % 7 + dx * s
                var y = i / 7 + dy * s
                while (x in 0..6 && y in 0..5 && board[y * 7 + x] == who) { n++; x += dx * s; y += dy * s }
            }
            if (n >= 4) return true
        }
        return false
    }
    private fun finds(who: Int): Int? = (0..6).firstOrNull { c ->
        val i = drop(c, who)
        if (i < 0) false else { val w = wins(i); board[i] = 0; w }
    }
    override fun draw(p: Painter, env: Env) {
        p.rect(0f, 0f, 560f, 480f, Col.BLUE, 30f)
        for (i in 0 until 42) p.circle(40f + (i % 7) * 80, 40f + (i / 7) * 80, 32f, when (board[i]) { 1 -> Col.RED; 2 -> Col.YELLOW; else -> Col.BG })
        p.text("Sen", 600f, 60f, 28f, Col.RED, bold = true)
        if (winner != 0) card(p, if (winner == 1) "Kazandın!" else if (winner == 2) "Kaybettin" else "Berabere", "Tekrar için dokun", env.accent)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (winner != 0) { board = IntArray(42); winner = 0; return }
        val col = (x / 80).toInt()
        if (col !in 0..6) return
        val mine = drop(col, 1)
        if (mine < 0) return
        if (wins(mine)) { winner = 1; env.vibrate(150); return }
        val free = (0..6).filter { board[it] == 0 }
        if (free.isEmpty()) { winner = 3; return }
        val pick = finds(2) ?: finds(1) ?: free.minByOrNull { abs(it - 3) + Random.nextInt(3) }!!
        val theirs = drop(pick, 2)
        if (wins(theirs)) winner = 2 else if (board.none { it == 0 }) winner = 3
    }
}
