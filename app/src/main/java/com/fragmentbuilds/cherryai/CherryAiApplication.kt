package com.fragmentbuilds.cherryai

import android.app.Application
import com.fragmentbuilds.cherryai.notifications.NotificationChannels

class CherryAiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
    }
}
