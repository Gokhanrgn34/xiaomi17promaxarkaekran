package com.gokhan.arkaekran.core

import kotlin.math.abs
import kotlin.random.Random

private const val W = Page.W
private const val H = Page.H

private fun best(env: Env, id: String, score: Int): Int {
    val b = env.getInt("$id.rekor", 0)
    if (score > b) env.putInt("$id.rekor", score)
    return maxOf(b, score)
}

private fun banner(p: Painter, title: String, sub: String, color: Int) {
    p.rect(60f, 160f, W - 120, 160f, Col.alpha(Col.BG, 0.88f), 36f)
    p.text(title, W / 2, 215f, 50f, color, bold = true)
    p.text(sub, W / 2, 280f, 28f, Col.WHITE)
}

class Snake(private val random: Random = Random.Default) : Page("yilan", "Yılan", "Oyunlar") {
    private val cols = 20
    private val rows = 14
    private val cell = 32f
    private val body = ArrayDeque<Int>()
    private var dir = Dir.RIGHT
    private var queued = Dir.RIGHT
    private var food = 0
    private var state = 0 // 0 bekliyor, 1 oynuyor, 2 bitti
    private var last = 0L
    override val fps get() = if (state == 1) 30 else 1
    override val usesSwipe get() = true
    override fun leave(env: Env) { if (state == 1) state = 0 }

    private fun start(env: Env) {
        body.clear()
        for (x in 3 downTo 1) body.addLast(7 * cols + x)
        dir = Dir.RIGHT; queued = Dir.RIGHT; state = 1; last = env.uptime(); place()
    }
    private fun place() {
        val free = (0 until cols * rows).filter { it !in body }
        food = if (free.isEmpty()) -1 else free[random.nextInt(free.size)]
    }
    private fun step(env: Env) {
        dir = queued
        var x = body.first() % cols
        var y = body.first() / cols
        when (dir) { Dir.LEFT -> x--; Dir.RIGHT -> x++; Dir.UP -> y--; Dir.DOWN -> y++ }
        val n = y * cols + x
        val eats = n == food
        if (x !in 0 until cols || y !in 0 until rows || (n in body && !(n == body.last() && !eats))) {
            state = 2; env.vibrate(200); return
        }
        body.addFirst(n)
        if (eats) { env.vibrate(25); place() } else body.removeLast()
    }
    override fun draw(p: Painter, env: Env) {
        if (state == 1 && env.uptime() - last >= maxOf(80, 190 - body.size * 3)) { last = env.uptime(); step(env) }
        val score = maxOf(0, body.size - 3)
        val record = best(env, id, score)
        p.text("Skor $score   Rekor $record", W / 2, 16f, 24f, Col.GRAY)
        p.rect(0f, 32f, W, rows * cell, Col.DARK, 12f)
        fun at(i: Int, color: Int) = p.rect((i % cols) * cell + 2, 32 + (i / cols) * cell + 2, cell - 4, cell - 4, color, 8f)
        if (food >= 0 && state != 0) at(food, Col.RED)
        for ((k, i) in body.withIndex()) at(i, if (k == 0) Col.WHITE else Col.GREEN)
        if (state == 0) banner(p, "Yılan", "Başlamak için dokun · kaydırarak yönet", Col.GREEN)
        if (state == 2) banner(p, "Oyun bitti", "Skor $score · tekrar için dokun", Col.RED)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (state != 1) start(env) }
    override fun swipe(dir: Dir, env: Env) {
        val horizontal = dir == Dir.LEFT || dir == Dir.RIGHT
        val now = this.dir == Dir.LEFT || this.dir == Dir.RIGHT
        if (horizontal != now) queued = dir
    }
}

class Game2048(private val random: Random = Random.Default) : Page("2048", "2048", "Oyunlar") {
    var grid = IntArray(16)
    private var score = 0
    private val again = Button(480f, 380f, 150f, 80f)
    override val usesSwipe get() = true
    override fun enter(env: Env) { if (grid.all { it == 0 }) reset() }
    private fun reset() { grid = IntArray(16); score = 0; add(); add() }
    private fun add() {
        val free = grid.indices.filter { grid[it] == 0 }
        if (free.isNotEmpty()) grid[free[random.nextInt(free.size)]] = if (random.nextInt(10) == 0) 4 else 2
    }
    private fun stuck(): Boolean = grid.indices.none {
        grid[it] == 0 || (it % 4 < 3 && grid[it] == grid[it + 1]) || (it < 12 && grid[it] == grid[it + 4])
    }
    override fun swipe(dir: Dir, env: Env) {
        var moved = false
        for (line in 0..3) {
            val idx = IntArray(4) {
                when (dir) {
                    Dir.LEFT -> line * 4 + it
                    Dir.RIGHT -> line * 4 + 3 - it
                    Dir.UP -> it * 4 + line
                    Dir.DOWN -> (3 - it) * 4 + line
                }
            }
            val values = idx.map { grid[it] }
            val (merged, gain) = merge(values)
            score += gain
            for (i in 0..3) { if (grid[idx[i]] != merged[i]) moved = true; grid[idx[i]] = merged[i] }
        }
        if (moved) { add(); env.vibrate(10) }
    }
    override fun draw(p: Painter, env: Env) {
        for (i in 0..15) {
            val x = 8f + (i % 4) * 116f
            val y = 8f + (i / 4) * 116f
            val v = grid[i]
            val step = if (v == 0) 0 else Integer.numberOfTrailingZeros(v)
            p.rect(x, y, 108f, 108f, if (v == 0) Col.DARK else Col.ACCENTS[step % 7], 20f)
            if (v > 0) p.text(v.toString(), x + 54, y + 54, if (v < 100) 52f else if (v < 1000) 42f else 32f, Col.BG, bold = true)
        }
        p.text("Skor", 555f, 60f, 28f, Col.GRAY)
        p.text(score.toString(), 555f, 110f, 46f, Col.WHITE, bold = true)
        p.text("Rekor", 555f, 200f, 28f, Col.GRAY)
        p.text(best(env, id, score).toString(), 555f, 250f, 40f, env.accent, bold = true)
        again.draw(p, "Yeni", size = 28f)
        if (stuck()) banner(p, "Oyun bitti", "Yeni oyun için “Yeni”", Col.RED)
    }
    override fun tap(x: Float, y: Float, env: Env) { if (again.hit(x, y)) reset() }

    companion object {
        /** Bir sırayı başa doğru kaydırıp birleştirir; sonuç ve kazanılan puan. */
        fun merge(line: List<Int>): Pair<List<Int>, Int> {
            val v = line.filter { it != 0 }
            val out = ArrayList<Int>()
            var gain = 0
            var i = 0
            while (i < v.size) {
                if (i + 1 < v.size && v[i] == v[i + 1]) { out.add(v[i] * 2); gain += v[i] * 2; i += 2 }
                else { out.add(v[i]); i++ }
            }
            while (out.size < 4) out.add(0)
            return out to gain
        }
    }
}

class TicTacToe : Page("xox", "XOX", "Oyunlar") {
    private var board = IntArray(9)
    private var wins = 0
    private var losses = 0
    private val lines = listOf(
        intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8), intArrayOf(0, 3, 6),
        intArrayOf(1, 4, 7), intArrayOf(2, 5, 8), intArrayOf(0, 4, 8), intArrayOf(2, 4, 6),
    )
    private fun winner() = lines.firstOrNull { board[it[0]] != 0 && board[it[0]] == board[it[1]] && board[it[1]] == board[it[2]] }
        ?.let { board[it[0]] } ?: 0
    private fun over() = winner() != 0 || board.none { it == 0 }
    private fun finishing(who: Int): Int? = (0..8).firstOrNull {
        if (board[it] != 0) false else { board[it] = who; val w = winner() == who; board[it] = 0; w }
    }
    override fun draw(p: Painter, env: Env) {
        val s = 156f
        for (i in 0..8) {
            val x = 6f + (i % 3) * s
            val y = 6f + (i / 3) * s
            p.rect(x, y, s - 8, s - 8, Col.DARK, 20f)
            val c = x + (s - 8) / 2
            val cy = y + (s - 8) / 2
            if (board[i] == 1) {
                p.line(c - 38, cy - 38, c + 38, cy + 38, env.accent, 16f)
                p.line(c + 38, cy - 38, c - 38, cy + 38, env.accent, 16f)
            } else if (board[i] == 2) p.circle(c, cy, 42f, Col.CYAN, 16f)
        }
        p.text("Sen $wins", 555f, 80f, 32f, env.accent, bold = true)
        p.text("Telefon $losses", 555f, 130f, 28f, Col.CYAN)
        if (over()) {
            val t = when (winner()) { 1 -> "Kazandın!"; 2 -> "Kaybettin"; else -> "Berabere" }
            banner(p, t, "Tekrar için dokun", if (winner() == 2) Col.RED else Col.GREEN)
        }
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (over()) { board = IntArray(9); return }
        val col = ((x - 6) / 156f).toInt()
        val row = ((y - 6) / 156f).toInt()
        if (col !in 0..2 || row !in 0..2 || board[row * 3 + col] != 0) return
        board[row * 3 + col] = 1
        if (winner() == 1) { wins++; env.vibrate(150); return }
        if (over()) return
        val move = finishing(2) ?: finishing(1) ?: 4.takeIf { board[4] == 0 }
            ?: (0..8).filter { board[it] == 0 }.random()
        board[move] = 2
        if (winner() == 2) losses++
    }
}

class Memory : Page("hafiza", "Hafıza Kartları", "Oyunlar") {
    private var cards = IntArray(0)
    private var open = ArrayList<Int>()
    private var done = HashSet<Int>()
    private var moves = 0
    private var closeAt = 0L
    override val fps get() = if (closeAt > 0) 10 else 1
    private val symbols = listOf("★", "♥", "♣", "♦", "♠", "●", "▲", "■")
    override fun enter(env: Env) { if (cards.isEmpty()) reset() }
    private fun reset() { cards = (0..15).map { it / 2 }.shuffled().toIntArray(); open.clear(); done.clear(); moves = 0; closeAt = 0 }
    override fun draw(p: Painter, env: Env) {
        if (closeAt > 0 && env.uptime() >= closeAt) { open.clear(); closeAt = 0 }
        for (i in cards.indices) {
            val x = 8f + (i % 4) * 126f
            val y = 6f + (i / 4) * 118f
            val shown = i in open || i in done
            p.rect(x, y, 118f, 110f, if (shown) Col.DARK else env.accent, 20f)
            if (shown) p.text(symbols[cards[i]], x + 59, y + 55, 62f, Col.ACCENTS[(cards[i] + 1) % 8])
        }
        p.text("Hamle", 575f, 80f, 28f, Col.GRAY)
        p.text(moves.toString(), 575f, 135f, 52f, Col.WHITE, bold = true)
        if (cards.isNotEmpty() && done.size == cards.size) banner(p, "Tebrikler!", "$moves hamlede · tekrar için dokun", Col.GREEN)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (done.size == cards.size) { reset(); return }
        if (closeAt > 0) { open.clear(); closeAt = 0 }
        val col = ((x - 8) / 126f).toInt()
        val row = ((y - 6) / 118f).toInt()
        if (x < 8 || col !in 0..3 || row !in 0..3) return
        val i = row * 4 + col
        if (i in done || i in open) return
        open.add(i)
        if (open.size == 2) {
            moves++
            if (cards[open[0]] == cards[open[1]]) { done.addAll(open); open.clear(); env.vibrate(60) }
            else closeAt = env.uptime() + 800
        }
    }
}

class Flappy(private val random: Random = Random.Default) : Page("kus", "Zıplayan Top", "Oyunlar") {
    private var state = 0
    private var y = 240f
    private var v = 0f
    private val pipes = ArrayList<FloatArray>() // x, boşluk ortası, geçildi
    private var score = 0
    private var last = 0L
    override val fps get() = if (state == 1) 60 else 1
    override fun leave(env: Env) { state = 0 }
    private fun step(dt: Float) {
        v += 1500f * dt; y += v * dt
        for (pipe in pipes) pipe[0] -= 220f * dt
        pipes.removeAll { it[0] < -90 }
        if (pipes.isEmpty() || pipes.last()[0] < W - 280) pipes.add(floatArrayOf(W, 130f + random.nextFloat() * 220f, 0f))
        for (pipe in pipes) {
            if (pipe[2] == 0f && pipe[0] + 80 < 150) { pipe[2] = 1f; score++ }
            if (pipe[0] < 170 && pipe[0] + 80 > 130 && abs(y - pipe[1]) > 85) state = 2
        }
        if (y < 0 || y > H) state = 2
    }
    override fun draw(p: Painter, env: Env) {
        if (state == 1) {
            step(((env.uptime() - last) / 1000f).coerceAtMost(0.05f)); last = env.uptime()
            if (state == 2) env.vibrate(200)
        }
        for (pipe in pipes) {
            p.rect(pipe[0], 0f, 80f, pipe[1] - 105, Col.GREEN, 10f)
            p.rect(pipe[0], pipe[1] + 105, 80f, H - pipe[1] - 105, Col.GREEN, 10f)
        }
        p.circle(150f, y, 20f, env.accent)
        p.text(score.toString(), W / 2, 50f, 60f, Col.WHITE, bold = true)
        val record = best(env, id, score)
        if (state == 0) banner(p, "Zıplayan Top", "Dokunarak zıpla · rekor $record", env.accent)
        if (state == 2) banner(p, "Oyun bitti", "Skor $score · rekor $record", Col.RED)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state != 1) { state = 1; this.y = 240f; v = -450f; score = 0; pipes.clear(); last = env.uptime() } else v = -450f
    }
}

class Breakout : Page("tugla", "Tuğla Kırma", "Oyunlar") {
    private var state = 0
    private var bx = 320f
    private var by = 400f
    private var vx = 220f
    private var vy = -300f
    private var paddle = 320f
    private val bricks = BooleanArray(40) { true }
    private var last = 0L
    override val fps get() = if (state == 1) 60 else 1
    override val usesSwipe get() = true
    override fun leave(env: Env) { if (state == 1) state = 0 }
    private fun serve(env: Env) {
        if (state == 2 || bricks.none { it }) bricks.fill(true)
        bx = paddle; by = 420f; vx = 220f; vy = -300f; state = 1; last = env.uptime()
    }
    private fun step(dt: Float, env: Env) {
        bx += vx * dt; by += vy * dt
        if (bx < 12) { bx = 12f; vx = abs(vx) }
        if (bx > W - 12) { bx = W - 12; vx = -abs(vx) }
        if (by < 12) { by = 12f; vy = abs(vy) }
        if (vy > 0 && by in 430f..450f && abs(bx - paddle) < 80) { vy = -abs(vy); vx = (bx - paddle) * 5f }
        val col = (bx / 80).toInt()
        val row = ((by - 40) / 34).toInt()
        if (by >= 40 && col in 0..7 && row in 0..4 && bricks[row * 8 + col]) {
            bricks[row * 8 + col] = false; vy = -vy; env.vibrate(8)
        }
        if (bricks.none { it }) state = 3
        if (by > H) { state = 2; env.vibrate(200) }
    }
    override fun draw(p: Painter, env: Env) {
        if (state == 1) { step(((env.uptime() - last) / 1000f).coerceAtMost(0.04f), env); last = env.uptime() }
        for (i in bricks.indices) if (bricks[i]) p.rect((i % 8) * 80f + 3, 40f + (i / 8) * 34f + 3, 74f, 28f, Col.ACCENTS[i / 8], 7f)
        p.rect(paddle - 70, 442f, 140f, 18f, Col.WHITE, 9f)
        p.circle(bx, by, 11f, env.accent)
        if (state == 0) banner(p, "Tuğla Kırma", "Dokun: başlat / raketi taşı", env.accent)
        if (state == 2) banner(p, "Oyun bitti", "Tekrar için dokun", Col.RED)
        if (state == 3) banner(p, "Kazandın!", "Tekrar için dokun", Col.GREEN)
    }
    override fun tap(x: Float, y: Float, env: Env) { paddle = x.coerceIn(70f, W - 70); if (state != 1) serve(env) }
    override fun swipe(dir: Dir, env: Env) {
        if (dir == Dir.LEFT) paddle = maxOf(70f, paddle - 140) else if (dir == Dir.RIGHT) paddle = minOf(W - 70, paddle + 140)
    }
}

class Reaction : Page("refleks", "Refleks Testi", "Oyunlar") {
    private var state = 0
    private var greenAt = 0L
    private var result = 0L
    override val fps get() = if (state == 1) 60 else 1
    override fun leave(env: Env) { state = 0 }
    override fun draw(p: Painter, env: Env) {
        val green = state == 1 && env.uptime() >= greenAt
        p.rect(0f, 0f, W, H, when { green -> Col.GREEN; state == 1 -> Col.RED; else -> Col.DARK }, 40f)
        val title = when { green -> "ŞİMDİ!"; state == 1 -> "Bekle…"; state == 2 -> "$result ms"; state == 3 -> "Erken!"; else -> "Refleks" }
        p.text(title, W / 2, 200f, 100f, if (green) Col.BG else Col.WHITE, bold = true)
        val record = env.getInt("refleks.enIyi", 0)
        p.text(if (state == 1) "Yeşil olunca dokun" else "Başlamak için dokun", W / 2, 310f, 32f, if (green) Col.BG else Col.WHITE)
        if (record > 0) p.text("En iyi $record ms", W / 2, 420f, 30f, Col.GRAY)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state == 1) {
            if (env.uptime() < greenAt) state = 3 else {
                result = env.uptime() - greenAt; state = 2
                val b = env.getInt("refleks.enIyi", 0)
                if (b == 0 || result < b) env.putInt("refleks.enIyi", result.toInt())
            }
        } else { state = 1; greenAt = env.uptime() + 1500 + Random.nextLong(3000) }
    }
}

class Mines(private val random: Random = Random.Default) : Page("mayin", "Mayın Tarlası", "Oyunlar") {
    private val cols = 8
    private val rows = 6
    private var mine = BooleanArray(48)
    private var open = BooleanArray(48)
    private var flag = BooleanArray(48)
    private var placed = false
    private var lost = false
    private fun reset() { mine = BooleanArray(48); open = BooleanArray(48); flag = BooleanArray(48); placed = false; lost = false }
    private fun around(i: Int) = buildList {
        for (dy in -1..1) for (dx in -1..1) {
            val x = i % cols + dx
            val y = i / cols + dy
            if ((dx != 0 || dy != 0) && x in 0 until cols && y in 0 until rows) add(y * cols + x)
        }
    }
    private fun won() = placed && (0 until 48).all { open[it] || mine[it] }
    private fun reveal(i: Int) {
        if (open[i] || flag[i]) return
        open[i] = true
        if (!mine[i] && around(i).none { mine[it] }) around(i).forEach(::reveal)
    }
    private fun cellAt(x: Float, y: Float): Int? {
        val c = (x / 80).toInt()
        val r = (y / 80).toInt()
        return if (c in 0 until cols && r in 0 until rows) r * cols + c else null
    }
    override fun draw(p: Painter, env: Env) {
        for (i in 0 until 48) {
            val x = (i % cols) * 80f
            val y = (i / cols) * 80f
            p.rect(x + 3, y + 3, 74f, 74f, if (open[i]) Col.DARK else 0xFF48484A.toInt(), 12f)
            if (open[i] && mine[i]) p.circle(x + 40, y + 40, 20f, Col.RED)
            else if (open[i]) {
                val n = around(i).count { mine[it] }
                if (n > 0) p.text(n.toString(), x + 40, y + 40, 40f, Col.ACCENTS[n % 8], bold = true)
            } else if (flag[i]) p.poly(floatArrayOf(x + 28, y + 20, x + 58, y + 34, x + 28, y + 50), env.accent)
        }
        if (!placed) banner(p, "Mayın Tarlası", "Dokun: aç · basılı tut: bayrak", env.accent)
        if (lost) banner(p, "Patladın!", "Tekrar için dokun", Col.RED)
        else if (won()) banner(p, "Kazandın!", "Tekrar için dokun", Col.GREEN)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (lost || won()) { reset(); return }
        val i = cellAt(x, y) ?: return
        if (flag[i]) return
        if (!placed) {
            val safe = around(i) + i
            (0 until 48).filter { it !in safe }.shuffled(random).take(8).forEach { mine[it] = true }
            placed = true
        }
        if (mine[i]) { lost = true; for (m in 0 until 48) if (mine[m]) open[m] = true; env.vibrate(300) } else reveal(i)
    }
    override fun longPress(x: Float, y: Float, env: Env) {
        val i = cellAt(x, y) ?: return
        if (!open[i] && !lost) { flag[i] = !flag[i]; env.vibrate(30) }
    }
}

class SlidingPuzzle : Page("yapboz", "15 Yapboz", "Oyunlar") {
    private var tiles = IntArray(16) { (it + 1) % 16 }
    private var moves = 0
    private var mixed = false
    private val again = Button(490f, 380f, 140f, 80f)
    override fun enter(env: Env) { if (!mixed) shuffle() }
    /** Çözülmüş halden geçerli hamlelerle karıştırır; böylece her zaman çözülebilir. */
    private fun shuffle() {
        tiles = IntArray(16) { (it + 1) % 16 }
        var previous = -1
        repeat(250) {
            val gap = tiles.indexOf(0)
            val options = (0..15).filter { it != previous && adjacent(it, gap) }
            val pick = options.random()
            tiles[gap] = tiles[pick]; tiles[pick] = 0; previous = gap
        }
        moves = 0; mixed = true
    }
    private fun adjacent(a: Int, b: Int) = abs(a % 4 - b % 4) + abs(a / 4 - b / 4) == 1
    private fun solved() = (0..14).all { tiles[it] == it + 1 }
    override fun draw(p: Painter, env: Env) {
        for (i in 0..15) {
            val v = tiles[i]
            if (v == 0) continue
            val x = 8f + (i % 4) * 118f
            val y = 6f + (i / 4) * 118f
            p.rect(x, y, 110f, 110f, if (v == i + 1) env.accent else Col.DARK, 18f)
            p.text(v.toString(), x + 55, y + 55, 48f, if (v == i + 1) Col.BG else Col.WHITE, bold = true)
        }
        p.text("Hamle", 560f, 80f, 28f, Col.GRAY)
        p.text(moves.toString(), 560f, 135f, 52f, Col.WHITE, bold = true)
        again.draw(p, "Karıştır", size = 26f)
        if (mixed && solved()) banner(p, "Çözdün!", "$moves hamle", Col.GREEN)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (again.hit(x, y)) { shuffle(); return }
        val c = ((x - 8) / 118).toInt()
        val r = ((y - 6) / 118).toInt()
        if (c !in 0..3 || r !in 0..3 || solved()) return
        val i = r * 4 + c
        val gap = tiles.indexOf(0)
        if (adjacent(i, gap)) { tiles[gap] = tiles[i]; tiles[i] = 0; moves++; env.vibrate(10) }
    }
}

class Simon : Page("simon", "Renk Hafızası", "Oyunlar") {
    private val seq = ArrayList<Int>()
    private var input = 0
    private var showFrom = 0L
    private var state = 0 // 0 bekliyor, 1 gösteriyor, 2 sıra oyuncuda, 3 bitti
    private var flash = -1
    private var flashUntil = 0L
    override val fps get() = if (state == 1 || state == 2) 30 else 1
    override fun leave(env: Env) { state = 0 }
    private val colors = intArrayOf(Col.GREEN, Col.RED, Col.YELLOW, Col.BLUE)
    private fun nextRound(env: Env) { seq.add(Random.nextInt(4)); input = 0; state = 1; showFrom = env.uptime() + 600 }
    override fun draw(p: Painter, env: Env) {
        var lit = if (env.uptime() < flashUntil) flash else -1
        if (state == 1) {
            val t = env.uptime() - showFrom
            if (t >= 0) {
                val i = (t / 600).toInt()
                if (i >= seq.size) state = 2 else if (t % 600 < 400) lit = seq[i]
            }
        }
        for (i in 0..3) {
            val x = (i % 2) * 322f
            val y = (i / 2) * 242f
            p.rect(x, y, 318f, 238f, Col.alpha(colors[i], if (lit == i) 1f else 0.3f), 40f)
        }
        p.circle(W / 2, H / 2, 70f, Col.BG)
        p.text(if (state == 0) "▶" else maxOf(0, seq.size - 1).toString(), W / 2, H / 2, 52f, Col.WHITE, bold = true)
        if (state == 3) banner(p, "Yanlış!", "Skor ${maxOf(0, seq.size - 1)} · dokun", Col.RED)
    }
    override fun tap(x: Float, y: Float, env: Env) {
        if (state == 0 || state == 3) { seq.clear(); nextRound(env); return }
        if (state != 2) return
        val i = (if (x > W / 2) 1 else 0) + (if (y > H / 2) 2 else 0)
        flash = i; flashUntil = env.uptime() + 200; env.vibrate(15)
        if (seq[input] != i) { state = 3; env.vibrate(300); return }
        if (++input == seq.size) nextRound(env)
    }
}
