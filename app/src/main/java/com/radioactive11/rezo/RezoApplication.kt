package com.radioactive11.rezo

import android.app.Application

// Android makes this before any screen or the music service: it starts Clerk (sign-in) and makes
// the app's shared objects (AppGraph).
class RezoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}
