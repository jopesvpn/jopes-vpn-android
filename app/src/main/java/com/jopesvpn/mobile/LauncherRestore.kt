package com.jopesvpn.mobile

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object LauncherRestore {
    const val MAIN_ACTIVITY = "com.jopesvpn.mobile.MainActivity"
    val LEGACY_ALIASES = listOf(
        "com.jopesvpn.mobile.NotesAlias",
        "com.jopesvpn.mobile.CalculatorAlias",
    )

    data class ComponentState(val component: String, val enabled: Boolean)

    fun targetStates(packageName: String): List<ComponentState> =
        listOf(ComponentState("$packageName.MainActivity", true)) +
            LEGACY_ALIASES.map { alias ->
                ComponentState(alias.replace("com.jopesvpn.mobile", packageName), false)
            }

    fun restore(context: Context) {
        val pm = context.packageManager
        val pkg = context.packageName
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("jopes_launcher", Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_DONE_VERSION, 0) == BuildConfig.VERSION_CODE) return
        val main = ComponentName(app, MAIN_ACTIVITY)
        val mainState = runCatching { pm.getComponentEnabledSetting(main) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        if (mainState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            mainState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
            mainState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED
        ) {
            runCatching {
                pm.setComponentEnabledSetting(
                    main,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        LEGACY_ALIASES.forEach { alias ->
            val relative = alias.substringAfter("com.jopesvpn.mobile.")
            val component = ComponentName(pkg, "$pkg.$relative")
            val state = runCatching { pm.getComponentEnabledSetting(component) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                runCatching {
                    pm.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        }
        runCatching { prefs.edit().putInt(KEY_DONE_VERSION, BuildConfig.VERSION_CODE).apply() }
    }

    private const val KEY_DONE_VERSION = "restore_version"
}
