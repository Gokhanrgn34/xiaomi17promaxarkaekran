package com.gokhan.arkaekran.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Su samurları: gerçek görsel (3 boyutlu çizim) nefes alır, kafa sallar, dokununca zıplar. Görselin kendisi hareket eder. */
class OtterPage : Page("susamuru", "Su Samurları", "Eğlence") {
    override val alwaysFull get() = true
    override val full get() = true
    override val fps get() = 30

    private val cols = 40
    private val rows = 24
    private val grid = FloatArray((cols + 1) * (rows + 1) * 2)
    private var bounceA = -10_000L
    private var bounceB = -10_000L
    private var nextAuto = 0L
    private val hearts = ArrayList<FloatArray>() // x, y, doğum(ms)
    private val rnd = kotlin.random.Random(11)

    // otter merkezleri (görsel oranı, 0..1)
    private val ax = 0.50f; private val ay = 0.52f
    private val bx = 0.82f; private val by = 0.55f

    override fun tap(x: Float, y: Float, env: Env) {
        val now = env.uptime()
        val u = (x / vw).coerceIn(0f, 1f)
        val a = u < 0.66f
        if (a) bounceA = now else bounceB = now
        if (u > 0.4f && rnd.nextInt(3) == 0) { bounceA = now; bounceB = now + 150 }
        env.vibrate(12)
        for (i in 0 until 4) hearts.add(floatArrayOf(x + (rnd.nextFloat() - 0.5f) * 80, y - 60, (now + i * 130).toFloat()))
    }

    override fun draw(p: Painter, env: Env) {
        val now = env.uptime()
        val t = now / 1000f
        if (now > nextAuto) {
            nextAuto = now + 4500 + rnd.nextInt(5000)
            if (rnd.nextBoolean()) bounceA = now else bounceB = now
        }
        val sc = max(vw / 1280f, vh / (1280f / 1.638f)) * 1.07f
        val U = 1280f * sc; val V = (1280f / 1.638f) * sc
        val aspect = 1.638f
        fun bump(since: Long): Float { val a = (now - since) / 1000f; return if (a < 0 || a > 1.4f) 0f else sin(a / 1.4f * PI.toFloat()) * exp(-a * 1.2f) * 2f }
        val bA = bump(bounceA); val bB = bump(bounceB)
        val breath = sin(t * 1.9f) * 0.5f + 0.5f
        val breath2 = sin(t * 1.9f + 1.3f) * 0.5f + 0.5f
        for (j in 0..rows) for (i in 0..cols) {
            val u = i / cols.toFloat(); val v = j / rows.toFloat()
            var dx = 0f; var dy = 0f
            fun g(d: Float, r: Float): Float { val q = d / r; return exp(-q * q) }
            fun dist(cu: Float, cv: Float, ry: Float = 1f): Float { val a = (u - cu) * aspect; val c = (v - cv) / ry; return sqrt(a * a + c * c) }
            fun swell(cu: Float, cv: Float, r: Float, amt: Float, ry: Float = 1f) { val f = g(dist(cu, cv, ry), r) * amt; dx += (u - cu) * aspect * f; dy += (v - cv) * f }
            fun twist(cu: Float, cv: Float, r: Float, ang: Float) { val a = ang * g(dist(cu, cv), r); val px = (u - cu) * aspect; val py = v - cv; dx += px * cos(a) - py * sin(a) - px; dy += px * sin(a) + py * cos(a) - py }
            fun lift(cu: Float, cv: Float, r: Float, amt: Float) { dy -= g(dist(cu, cv), r) * amt }
            // nefes: göğüs şişer, omuzlar kalkar
            swell(ax, 0.78f, 0.2f, 0.018f * breath + bA * 0.03f, 1.4f)
            swell(bx, 0.8f, 0.2f, 0.018f * breath2 + bB * 0.03f, 1.4f)
            // kafa hafif sallanır, merak eder
            twist(ax, 0.4f, 0.17f, sin(t * 0.9f) * 0.05f + bA * 0.05f)
            twist(bx, 0.36f, 0.17f, sin(t * 0.8f + 1f) * -0.05f - bB * 0.05f)
            lift(ax, 0.42f, 0.2f, 0.006f * sin(t * 1.9f) + bA * 0.04f)
            lift(bx, 0.38f, 0.2f, 0.006f * sin(t * 1.9f + 1.3f) + bB * 0.04f)
            // patiler yüzde titrer
            dy += sin(t * 9f + u * 20f) * 0.0025f * (g(dist(ax + 0.04f, 0.5f), 0.1f) + g(dist(bx, 0.5f), 0.12f))
            dx += sin(t * 7.5f + v * 18f) * 0.0018f * (g(dist(ax + 0.04f, 0.5f), 0.1f) + g(dist(bx, 0.5f), 0.12f))
            // zıplama: bütün gövde yukarı
            dy -= (g(dist(ax, 0.65f, 1.6f), 0.25f) * bA + g(dist(bx, 0.65f, 1.6f), 0.25f) * bB) * 0.025f
            val px = ((u + dx / aspect - 0.5f) * U) + vw / 2
            val py = ((v + dy - 0.5f) * V) + vh / 2
            val o = (j * (cols + 1) + i) * 2
            grid[o] = px; grid[o + 1] = py
        }
        if (!p.warp("art:20", cols, rows, grid)) p.media("art:20", 0f, 0f, vw, vh, true)
        val it = hearts.iterator()
        while (it.hasNext()) {
            val h = it.next()
            val age = (now - h[2]) / 1000f
            if (age < 0) continue
            if (age > 2f) { it.remove(); continue }
            val a = (if (age < 0.2f) age / 0.2f else max(0f, 1 - (age - 1.2f) / 0.8f)).coerceIn(0f, 1f)
            val x = h[0] + sin(age * 4) * 10; val y = h[1] - age * 110
            val s = 16f * (1 + 0.2f * sin(age * 8)); val c = Col.alpha(0xFFFF5C8A.toInt(), a)
            p.circle(x - s * 0.5f, y - s * 0.3f, s * 0.6f, c); p.circle(x + s * 0.5f, y - s * 0.3f, s * 0.6f, c)
            p.poly(floatArrayOf(x - s * 1.05f, y - s * 0.05f, x + s * 1.05f, y - s * 0.05f, x, y + s * 1.2f), c)
        }
    }
}
