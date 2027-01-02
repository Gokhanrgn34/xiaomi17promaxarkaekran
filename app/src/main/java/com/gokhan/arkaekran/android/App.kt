package com.gokhan.arkaekran.android

import android.app.Application
import com.gokhan.arkaekran.core.Deck
import com.gokhan.arkaekran.core.allPages

class App : Application() {
    /** Sayfalar uygulama boyunca yaşar; ekran yeniden kurulsa da oyun ve sayaçlar kaybolmaz. */
    val deck by lazy { Deck(allPages()) }
    val env by lazy { AndroidEnv(this) }

    override fun onCreate() {
        super.onCreate()
        runCatching { AppScheduler.schedule(this, env) }
    }
}
