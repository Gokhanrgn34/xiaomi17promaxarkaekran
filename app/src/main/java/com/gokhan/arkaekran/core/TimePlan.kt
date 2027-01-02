package com.gokhan.arkaekran.core

import java.util.Calendar

/** Saat aralığı çizelgesi. Kayıt: satır başına "SS:DD-SS:DD|günMaskesi" (bit 0 = Pazartesi … bit 6 = Pazar). Boşsa her zaman etkin. */
object TimePlan {
    class Range(val start: Int, val end: Int, val days: Int) {
        fun line() = "%02d:%02d-%02d:%02d|%d".format(start / 60, start % 60, end / 60, end % 60, days)
        fun describe(): String {
            val names = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
            val d = if (days == 127) "her gün" else (0..6).filter { days and (1 shl it) != 0 }.joinToString(" ") { names[it] }
            return "%02d:%02d – %02d:%02d  ·  %s".format(start / 60, start % 60, end / 60, end % 60, d)
        }
    }

    fun parse(text: String): List<Range> = text.lines().mapNotNull {
        val m = Regex("""(\d\d):(\d\d)-(\d\d):(\d\d)\|(\d+)""").matchEntire(it.trim()) ?: return@mapNotNull null
        val g = m.groupValues.drop(1).map { v -> v.toInt() }
        Range(g[0] * 60 + g[1], g[2] * 60 + g[3], g[4])
    }

    fun load(env: Env, key: String) = parse(env.get(key, ""))
    fun save(env: Env, key: String, list: List<Range>) = env.put(key, list.joinToString("\n") { it.line() })

    fun contains(r: Range, minute: Int, dow: Int): Boolean {
        if (r.start == r.end) return r.days and (1 shl dow) != 0
        return if (r.start < r.end) minute in r.start until r.end && r.days and (1 shl dow) != 0
        else (minute >= r.start && r.days and (1 shl dow) != 0) || (minute < r.end && r.days and (1 shl ((dow + 6) % 7)) != 0)
    }

    /** Hiç aralık yoksa true; varsa şu an birinin içindeyse true. */
    fun active(env: Env, key: String): Boolean {
        val list = load(env, key)
        if (list.isEmpty()) return true
        val c = Calendar.getInstance().apply { timeInMillis = env.now() }
        val minute = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
        return list.any { contains(it, minute, dow) }
    }
}

const val PLAN_SCREEN = "cizelge.ekran"
const val PLAN_LENS = "cizelge.suslu"

fun lensEnabled(env: Env) = env.get("lens.acik", "1") != "0" && TimePlan.active(env, PLAN_LENS)
