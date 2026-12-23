package com.jopesvpn.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class SavedConnection(
    val outbound: String,
    val serverName: String,
    val dns: String,
    val splitMode: String,
    val splitPackages: Set<String>,
)

class ConnectionStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = runCatching { createPrefs() }.getOrElse {
        appContext.getSharedPreferences(FALLBACK_NAME, Context.MODE_PRIVATE)
    }

    init {
        runCatching { appContext.deleteSharedPreferences(LEGACY_PREFS) }
    }

    private fun createPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun save(connection: SavedConnection) {
        prefs.edit()
            .putString(KEY_OUTBOUND, connection.outbound)
            .putString(KEY_NAME, connection.serverName)
            .putString(KEY_DNS, connection.dns)
            .putString(KEY_SPLIT_MODE, connection.splitMode)
            .putStringSet(KEY_SPLIT_PACKAGES, connection.splitPackages)
            .apply()
    }

    fun load(): SavedConnection? {
        val outbound = prefs.getString(KEY_OUTBOUND, null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString(KEY_NAME, "").orEmpty()
        return SavedConnection(
            outbound = outbound,
            serverName = name,
            dns = prefs.getString(KEY_DNS, "").orEmpty(),
            splitMode = prefs.getString(KEY_SPLIT_MODE, "ALL") ?: "ALL",
            splitPackages = prefs.getStringSet(KEY_SPLIT_PACKAGES, emptySet()).orEmpty().toSet(),
        )
    }

    fun clear() {
        prefs.edit().clear().apply()
        runCatching { appContext.deleteSharedPreferences(LEGACY_PREFS) }
    }

    private companion object {
        const val PREFS_NAME = "jopes_connection_secure"
        const val FALLBACK_NAME = "jopes_connection_fallback"
        const val LEGACY_PREFS = "jopes_connection"
        const val KEY_OUTBOUND = "outbound"
        const val KEY_NAME = "name"
        const val KEY_DNS = "dns"
        const val KEY_SPLIT_MODE = "split_mode"
        const val KEY_SPLIT_PACKAGES = "split_packages"
    }
}
