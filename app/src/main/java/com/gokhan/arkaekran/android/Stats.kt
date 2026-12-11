package com.gokhan.arkaekran.android

import com.gokhan.arkaekran.core.Env
import com.gokhan.arkaekran.core.Usage
import com.gokhan.arkaekran.core.getInt
import com.gokhan.arkaekran.core.putInt
import java.util.TimeZone

/** Arka ekranın açık kaldığı süre ve o sırada pilde düşen yüzde. */
object Stats {
    private fun day(env: Env) = (env.now() + TimeZone.getDefault().getOffset(env.now())) / 86_400_000L
    private var lastLevel = -1

    fun session(env: Env) {
        env.putInt("ist.acilis", env.getInt("ist.acilis", 0) + 1)
        lastLevel = -1
    }

    fun tick(env: Env, seconds: Int) {
        val d = day(env)
        env.putInt("ist.g.$d", env.getInt("ist.g.$d", 0) + seconds)
        env.putInt("ist.toplam", env.getInt("ist.toplam", 0) + seconds)
        val b = env.battery()
        if (!b.charging && lastLevel > b.level) env.putInt("ist.pil", env.getInt("ist.pil", 0) + lastLevel - b.level)
        lastLevel = if (b.charging) -1 else b.level
    }

    fun read(env: Env): Usage {
        val d = day(env)
        val days = (6 downTo 0).map { env.getInt("ist.g.${d - it}", 0) / 60 }
        return Usage(days.last(), env.getInt("ist.toplam", 0) / 60, env.getInt("ist.acilis", 0), env.getInt("ist.pil", 0), days)
    }

    fun clear(env: Env) {
        val d = day(env)
        for (i in 0..6) env.putInt("ist.g.${d - i}", 0)
        env.putInt("ist.toplam", 0)
        env.putInt("ist.acilis", 0)
        env.putInt("ist.pil", 0)
    }
}
