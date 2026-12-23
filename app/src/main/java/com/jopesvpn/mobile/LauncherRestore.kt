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
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(context, MAIN_ACTIVITY),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        LEGACY_ALIASES.forEach { alias ->
            val relative = alias.substringAfter("com.jopesvpn.mobile.")
            runCatching {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$pkg.$relative"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
