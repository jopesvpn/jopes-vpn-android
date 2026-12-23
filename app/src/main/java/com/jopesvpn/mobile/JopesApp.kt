package com.jopesvpn.mobile

import android.app.Application
import com.jopesvpn.mobile.di.AppContainer

class JopesApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        LauncherRestore.restore(this)
    }
}
