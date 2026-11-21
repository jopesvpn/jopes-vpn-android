package com.jopesvpn.network

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppPreferences(
    val splitTunnel: Boolean = false,
    val customDns: String = "",
    val autoRefresh: Boolean = true,
)

class AppSettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("jopes_settings", Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(read())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    fun setSplitTunnel(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPLIT, enabled).apply()
        _preferences.value = _preferences.value.copy(splitTunnel = enabled)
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
        splitTunnel = prefs.getBoolean(KEY_SPLIT, false),
        customDns = prefs.getString(KEY_DNS, "").orEmpty(),
        autoRefresh = prefs.getBoolean(KEY_AUTO_REFRESH, true),
    )

    private companion object {
        const val KEY_SPLIT = "split_tunnel"
        const val KEY_DNS = "custom_dns"
        const val KEY_AUTO_REFRESH = "auto_refresh"
    }
}
