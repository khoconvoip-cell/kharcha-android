package com.mdhossain.kharcha

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class KharchaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(this))
        AppCompatDelegate.setDefaultNightMode(Settings.themeMode(this))
    }
}
