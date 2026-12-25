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

enum class ThemeMode {
    SYSTEM,
    DARK,
    AMOLED,
    LIGHT,
}

enum class AppLanguage {
    SYSTEM,
    RU,
    EN,
}

enum class AppIconMode {
    DEFAULT,
    NOTES,
    CALCULATOR,
}

enum class DnsPreset(val title: String, val value: String) {
    AUTO("Авто", ""),
    CLOUDFLARE_DOH("Cloudflare DoH", "https://cloudflare-dns.com/dns-query"),
    ADGUARD("AdBlock DNS (AdGuard)", "94.140.14.14,94.140.15.15"),
    GOOGLE_DOH("Google DoH", "https://dns.google/dns-query"),
    QUAD9("Quad9", "9.9.9.9,149.112.112.112"),
    CUSTOM("Свой", ""),
}

data class AppPreferences(
    val splitMode: SplitTunnelMode = SplitTunnelMode.ALL,
    val splitPackages: Set<String> = emptySet(),
    val customDns: String = "",
    val dnsPreset: DnsPreset = DnsPreset.AUTO,
    val autoRefresh: Boolean = true,
    val refreshIntervalHours: Int = 6,
    val lastSubscriptionUpdatedAt: Long = 0L,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val adBlock: Boolean = false,
    val lanBypass: Boolean = true,
    val ipv6Protection: Boolean = true,
    val autoConnectOnBoot: Boolean = false,
    val notificationSpeed: Boolean = true,
    val appIcon: AppIconMode = AppIconMode.DEFAULT,
    val favorites: Set<String> = emptySet(),
    val lastSessionSeconds: Long = 0L,
    val lastServerName: String = "",
    val showIp: Boolean = false,
    val pingIntervalMs: Long = 2500L,
    val speedMode: String = "fast",
    val lastGoodServerId: String = "",
    val lastGoodServerName: String = "",
    val lastConnectedAt: Long = 0L,
)

class AppSettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("jopes_settings", Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(read())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    private fun update(transform: (AppPreferences) -> AppPreferences) {
        _preferences.value = transform(_preferences.value)
    }

    fun setSplitMode(mode: SplitTunnelMode) {
        prefs.edit().putString(KEY_SPLIT_MODE, mode.name).apply()
        update { it.copy(splitMode = mode) }
    }

    fun setSplitPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_SPLIT_PACKAGES, packages).apply()
        update { it.copy(splitPackages = packages) }
    }

    fun setCustomDns(value: String, preset: DnsPreset) {
        val clean = value.trim().take(128)
        prefs.edit().putString(KEY_DNS, clean).putString(KEY_DNS_PRESET, preset.name).apply()
        update { it.copy(customDns = clean, dnsPreset = preset) }
    }

    fun setAutoRefresh(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REFRESH, enabled).apply()
        update { it.copy(autoRefresh = enabled) }
    }

    fun setRefreshInterval(hours: Int) {
        val safe = hours.coerceIn(1, 24)
        prefs.edit().putInt(KEY_REFRESH_INTERVAL, safe).apply()
        update { it.copy(refreshIntervalHours = safe) }
    }

    fun setLastSubscriptionUpdatedAt(millis: Long) {
        prefs.edit().putLong(KEY_LAST_SUB_UPDATE, millis).apply()
        update { it.copy(lastSubscriptionUpdatedAt = millis) }
    }

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        update { it.copy(theme = mode) }
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.name).apply()
        update { it.copy(language = language) }
    }

    fun setAdBlock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AD_BLOCK, enabled).apply()
        update { it.copy(adBlock = enabled) }
    }

    fun setLanBypass(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LAN_BYPASS, enabled).apply()
        update { it.copy(lanBypass = enabled) }
    }

    fun setIpv6Protection(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IPV6_PROTECTION, enabled).apply()
        update { it.copy(ipv6Protection = enabled) }
    }

    fun setAutoConnectOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BOOT_AUTOCONNECT, enabled).apply()
        update { it.copy(autoConnectOnBoot = enabled) }
    }

    fun setNotificationSpeed(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF_SPEED, enabled).apply()
        update { it.copy(notificationSpeed = enabled) }
    }

    fun setAppIcon(mode: AppIconMode) {
        prefs.edit().putString(KEY_APP_ICON, mode.name).apply()
        update { it.copy(appIcon = mode) }
    }

    fun toggleFavorite(id: String) {
        val next = if (id in _preferences.value.favorites) _preferences.value.favorites - id else _preferences.value.favorites + id
        prefs.edit().putStringSet(KEY_FAVORITES, next).apply()
        update { it.copy(favorites = next) }
    }

    fun setShowIp(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_IP, enabled).apply()
        update { it.copy(showIp = enabled) }
    }

    fun setPingInterval(ms: Long) {
        val safe = ms.coerceIn(1000L, 15000L)
        prefs.edit().putLong(KEY_PING_INTERVAL, safe).apply()
        update { it.copy(pingIntervalMs = safe) }
    }

    fun setSpeedMode(mode: String) {
        val safe = if (mode == "accurate") "accurate" else "fast"
        prefs.edit().putString(KEY_SPEED_MODE, safe).apply()
        update { it.copy(speedMode = safe) }
    }

    fun setLastSession(seconds: Long, serverName: String) {
        prefs.edit().putLong(KEY_LAST_SESSION, seconds).putString(KEY_LAST_SERVER, serverName).apply()
        update { it.copy(lastSessionSeconds = seconds, lastServerName = serverName) }
    }

    fun setLastGoodServer(id: String, name: String) {
        prefs.edit().putString(KEY_LAST_GOOD_ID, id).putString(KEY_LAST_GOOD_NAME, name).apply()
        update { it.copy(lastGoodServerId = id, lastGoodServerName = name) }
    }

    fun setLastConnectedAt(millis: Long) {
        prefs.edit().putLong(KEY_LAST_CONNECTED_AT, millis).apply()
        update { it.copy(lastConnectedAt = millis) }
    }

    private fun read(): AppPreferences = AppPreferences(
        splitMode = prefs.getString(KEY_SPLIT_MODE, null)
            ?.let { runCatching { SplitTunnelMode.valueOf(it) }.getOrNull() }
            ?: SplitTunnelMode.ALL,
        splitPackages = prefs.getStringSet(KEY_SPLIT_PACKAGES, emptySet()).orEmpty().toSet(),
        customDns = prefs.getString(KEY_DNS, "").orEmpty(),
        dnsPreset = prefs.getString(KEY_DNS_PRESET, null)
            ?.let { runCatching { DnsPreset.valueOf(it) }.getOrNull() }
            ?: DnsPreset.AUTO,
        autoRefresh = prefs.getBoolean(KEY_AUTO_REFRESH, true),
        refreshIntervalHours = prefs.getInt(KEY_REFRESH_INTERVAL, 6).coerceIn(1, 24),
        lastSubscriptionUpdatedAt = prefs.getLong(KEY_LAST_SUB_UPDATE, 0L),
        theme = prefs.getString(KEY_THEME, null)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM,
        language = prefs.getString(KEY_LANGUAGE, null)
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM,
        adBlock = prefs.getBoolean(KEY_AD_BLOCK, false),
        lanBypass = prefs.getBoolean(KEY_LAN_BYPASS, true),
        ipv6Protection = prefs.getBoolean(KEY_IPV6_PROTECTION, true),
        autoConnectOnBoot = prefs.getBoolean(KEY_BOOT_AUTOCONNECT, false),
        notificationSpeed = prefs.getBoolean(KEY_NOTIF_SPEED, true),
        appIcon = prefs.getString(KEY_APP_ICON, null)
            ?.let { runCatching { AppIconMode.valueOf(it) }.getOrNull() }
            ?: AppIconMode.DEFAULT,
        favorites = prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet(),
        lastSessionSeconds = prefs.getLong(KEY_LAST_SESSION, 0L),
        lastServerName = prefs.getString(KEY_LAST_SERVER, "").orEmpty(),
        showIp = prefs.getBoolean(KEY_SHOW_IP, false),
        pingIntervalMs = prefs.getLong(KEY_PING_INTERVAL, 2500L),
        speedMode = prefs.getString(KEY_SPEED_MODE, "fast") ?: "fast",
        lastGoodServerId = prefs.getString(KEY_LAST_GOOD_ID, "").orEmpty(),
        lastGoodServerName = prefs.getString(KEY_LAST_GOOD_NAME, "").orEmpty(),
        lastConnectedAt = prefs.getLong(KEY_LAST_CONNECTED_AT, 0L),
    )

    private companion object {
        const val KEY_SPLIT_MODE = "split_mode"
        const val KEY_SPLIT_PACKAGES = "split_packages"
        const val KEY_DNS = "custom_dns"
        const val KEY_DNS_PRESET = "dns_preset"
        const val KEY_AUTO_REFRESH = "auto_refresh"
        const val KEY_REFRESH_INTERVAL = "refresh_interval"
        const val KEY_LAST_SUB_UPDATE = "last_sub_update"
        const val KEY_THEME = "theme"
        const val KEY_LANGUAGE = "language"
        const val KEY_AD_BLOCK = "ad_block"
        const val KEY_LAN_BYPASS = "lan_bypass"
        const val KEY_IPV6_PROTECTION = "ipv6_protection"
        const val KEY_BOOT_AUTOCONNECT = "boot_autoconnect"
        const val KEY_NOTIF_SPEED = "notif_speed"
        const val KEY_APP_ICON = "app_icon"
        const val KEY_FAVORITES = "favorites"
        const val KEY_LAST_SESSION = "last_session"
        const val KEY_LAST_SERVER = "last_server"
        const val KEY_SHOW_IP = "show_ip"
        const val KEY_PING_INTERVAL = "ping_interval"
        const val KEY_SPEED_MODE = "speed_mode"
        const val KEY_LAST_GOOD_ID = "last_good_server_id"
        const val KEY_LAST_GOOD_NAME = "last_good_server_name"
        const val KEY_LAST_CONNECTED_AT = "last_connected_at"
    }
}
