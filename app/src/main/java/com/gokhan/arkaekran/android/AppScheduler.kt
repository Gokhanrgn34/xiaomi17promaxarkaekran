package com.gokhan.arkaekran.android

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Uygulama başlatma/durdurma zamanlayıcısı. Komutlar Shizuku ile çalışır. */
object AppScheduler {
    private const val KEY = "zaman.kurallar"
    private const val LAST = "zaman.son"
    const val ACTION = "com.gokhan.arkaekran.ZAMAN"

    /** act: 0 başlat, 1 durdur. days: bit 0 = Pazartesi … bit 6 = Pazar. dur: başlattıktan kaç dakika sonra kapatılsın (0 = kapatma). */
    class Rule(val pkg: String, val label: String, val hour: Int, val minute: Int, val act: Int, val days: Int, val dur: Int, val on: Boolean) {
        fun line() = listOf(pkg, label.replace("|", " "), hour, minute, act, days, dur, if (on) 1 else 0).joinToString("|")
        fun describe(): String {
            val names = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
            val d = if (days == 127) "her gün" else (0..6).filter { days and (1 shl it) != 0 }.joinToString(" ") { names[it] }
            val what = if (act == 0) "başlat" + if (dur > 0) ", $dur dk sonra durdur" else "" else "durdur"
            return "%s  %02d:%02d  %s · %s%s".format(label, hour, minute, what, d, if (on) "" else "  (kapalı)")
        }
    }

    fun load(env: com.gokhan.arkaekran.core.Env): List<Rule> = env.get(KEY, "").lines().mapNotNull {
        val p = it.split('|')
        if (p.size < 8) null else runCatching { Rule(p[0], p[1], p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7] == "1") }.getOrNull()
    }

    fun save(env: com.gokhan.arkaekran.core.Env, rules: List<Rule>) = env.put(KEY, rules.joinToString("\n") { it.line() })

    private class Event(val rule: Rule, val minuteOfDay: Int, val act: Int)

    private fun events(rule: Rule): List<Event> {
        if (!rule.on) return emptyList()
        val list = arrayListOf(Event(rule, rule.hour * 60 + rule.minute, rule.act))
        if (rule.act == 0 && rule.dur > 0) list.add(Event(rule, rule.hour * 60 + rule.minute + rule.dur, 1))
        return list
    }

    /** [from]'dan sonraki ilk tetiklenme zamanı. */
    private fun occurrence(e: Event, from: Long, forward: Boolean): Long? {
        val cal = Calendar.getInstance()
        for (dayOffset in (if (forward) 0..8 else 0 downTo -8)) {
            cal.timeInMillis = from
            cal.add(Calendar.DAY_OF_YEAR, dayOffset)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.MINUTE, e.minuteOfDay)
            // Süre sonrası durdurma ertesi güne taşabilir; gün kuralı başlangıç gününe göre
            val startDay = Calendar.getInstance().apply { timeInMillis = cal.timeInMillis; add(Calendar.MINUTE, -(e.minuteOfDay - e.rule.hour * 60 - e.rule.minute)) }
            val dow = (startDay.get(Calendar.DAY_OF_WEEK) + 5) % 7
            if (e.rule.days and (1 shl dow) == 0) continue
            val t = cal.timeInMillis
            if (forward && t > from) return t
            if (!forward && t <= from) return t
        }
        return null
    }

    fun schedule(context: Context, env: com.gokhan.arkaekran.core.Env) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(context, 77, Intent(context, SchedulerReceiver::class.java).setAction(ACTION), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pending)
        val now = System.currentTimeMillis()
        val next = load(env).flatMap { events(it) }.mapNotNull { occurrence(it, now, true) }.minOrNull() ?: return
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
    }

    fun fire(context: Context, env: com.gokhan.arkaekran.core.Env) {
        val now = System.currentTimeMillis()
        val last = env.get(LAST, "0").toLongOrNull() ?: 0L
        // Telefon uykudayken gecikmiş tetiklemeleri de (en çok 15 dk) yakala.
        val from = maxOf(last, now - 15 * 60_000L)
        for (e in load(env).flatMap { events(it) }) {
            val t = occurrence(e, now + 20_000L, false) ?: continue
            if (t > from && t <= now + 20_000L) run(context, e.rule, e.act)
        }
        env.put(LAST, (now + 20_000L).toString())
        schedule(context, env)
    }

    fun run(context: Context, rule: Rule, act: Int) {
        if (act == 0) Rear.command(context, "monkey", "-p", rule.pkg, "-c", "android.intent.category.LAUNCHER", "1")
        else Rear.command(context, "am", "force-stop", rule.pkg)
    }
}

class SchedulerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val pending = goAsync()
        Thread {
            runCatching {
                if (intent.action == AppScheduler.ACTION) AppScheduler.fire(context, app.env) else AppScheduler.schedule(context, app.env)
            }
            pending.finish()
        }.start()
    }
}
