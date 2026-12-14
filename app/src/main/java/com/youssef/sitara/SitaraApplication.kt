package com.youssef.sitara

import android.app.Application
import android.content.Context
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.util.CrashLog
import com.youssef.sitara.util.LocaleHelper

/**
 * The app's process entry point. It applies the saved language before any resource is read
 * and installs the crash log, and that is all: there is no background work, no notification
 * channel and no scheduled job in this app, on purpose.
 */
class SitaraApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }

    /** Built on first use, so a cold start touches neither the network nor the disk. */
    val container: AppContainer by lazy { AppContainer(this) }
}
