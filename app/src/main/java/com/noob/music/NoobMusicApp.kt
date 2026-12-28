package com.noob.music

import android.app.Application

class NoobMusicApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }
}
