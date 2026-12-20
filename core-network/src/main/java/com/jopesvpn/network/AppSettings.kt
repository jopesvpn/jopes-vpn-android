package com.jopesvpn.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SplitTunnelMode {
    ALL,
    ONLY_SELECTED,
    EXCLUDE_SELECTED,
}

data class AppPreferences(
    val splitMode: SplitTunnelMode = SplitTunnelMode.ALL,
    val splitPackages: Set<String> = emptySet(),
    val customDns: String = "",
    val autoRefresh: Boolean = true,
)

class AppSettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("jopes_settings", Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(read())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    fun setSplitMode(mode: SplitTunnelMode) {
        prefs.edit().putString(KEY_SPLIT_MODE, mode.name).apply()
        _preferences.value = _preferences.value.copy(splitMode = mode)
    }

    fun setSplitPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_SPLIT_PACKAGES, packages).apply()
        _preferences.value = _preferences.value.copy(splitPackages = packages)
    }

    fun setCustomDns(value: String) {
        val clean = value.trim().take(64)
        prefs.edit().putString(KEY_DNS, clean).apply()
        _preferences.value = _preferences.value.copy(customDns = clean)
    }

    fun setAutoRefresh(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REFRESH, enabled).apply()
        _preferences.value = _preferences.value.copy(autoRefresh = enabled)
    }

    private fun read(): AppPreferences = AppPreferences(
        splitMode = prefs.getString(KEY_SPLIT_MODE, null)
            ?.let { runCatching { SplitTunnelMode.valueOf(it) }.getOrNull() }
            ?: SplitTunnelMode.ALL,
        splitPackages = prefs.getStringSet(KEY_SPLIT_PACKAGES, emptySet()).orEmpty().toSet(),
        customDns = prefs.getString(KEY_DNS, "").orEmpty(),
        autoRefresh = prefs.getBoolean(KEY_AUTO_REFRESH, true),
    )

    private companion object {
        const val KEY_SPLIT_MODE = "split_mode"
        const val KEY_SPLIT_PACKAGES = "split_packages"
        const val KEY_DNS = "custom_dns"
        const val KEY_AUTO_REFRESH = "auto_refresh"
    }
}
