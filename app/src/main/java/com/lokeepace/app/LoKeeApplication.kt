package com.lokeepace.app

import android.app.Application
import com.lokeepace.app.debug.CrashLogger

class LoKeeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
    }
}
