package com.ussdninja

import android.app.Application

class NinjaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)      // record+clean up before any crash reaches the OS
        Store.init(this)
        runCatching { RunnerEngine.init(this) } // never let restoring old state block app startup
    }
}
