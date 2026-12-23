package com.jopesvpn.mobile

import android.app.Application
import com.jopesvpn.mobile.di.AppContainer

class JopesApp : Application() {
    lateinit var container: AppContainer
        private set

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val file = java.io.File(filesDir, "last_crash.txt")
                file.writeText(
                    "${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.US).format(java.util.Date())}\n" +
                        error.javaClass.name + ": " + error.message + "\n" +
                        error.stackTrace.take(12).joinToString("\n") { "  at $it" }
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        LauncherRestore.restore(this)
        installCrashLogger()
    }
}
