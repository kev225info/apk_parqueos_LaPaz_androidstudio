package com.kevcruz.parqueoslapaz

import android.app.Application
import com.kevcruz.parqueoslapaz.utils.SessionManager

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionManager.init(this)
    }
}
