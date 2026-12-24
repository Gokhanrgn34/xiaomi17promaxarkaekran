package com.gokhan.arkaekran.core

import kotlin.math.abs
import kotlin.math.sin

/** Ayarlardaki küçük önizlemeler için: gerçek ayarlara dokunmadan bazı değerleri değiştirir. */
class DemoEnv(private val base: Env, private val over: Map<String, String>) : Env by base {
    override fun get(key: String, def: String): String = over[key] ?: base.get(key, def)
    override fun put(key: String, value: String) {}
    override fun action(command: String) {}
    override fun callAction(action: String) {}
    override fun vibrate(ms: Long) {}
    override fun mediaCommand(cmd: String) {}
    override fun torch(on: Boolean) {}
    override fun reply(key: String, text: String) = false
    override fun battery(): Battery = base.battery().let { it.copy(charging = true, level = if (it.level < 8) 64 else it.level, watts = it.watts ?: 18f, minutesToFull = it.minutesToFull ?: 42) }
    override fun call(): Call = Call("demo", "Gökhan Ergün", "WhatsApp", false)
    override fun media(): Media = Media("Şarkı adı", "Sanatçı", true)
    override fun spectrum(): FloatArray {
        val t = base.uptime() / 1000f
        return FloatArray(64) { i -> (abs(sin(t * (2.5f + (i % 7) * 0.6f) + i)) * (0.4f + 0.5f * abs(sin(t * 3.1f))) * (1f - i / 90f)).coerceIn(0f, 1f) }
    }
}
