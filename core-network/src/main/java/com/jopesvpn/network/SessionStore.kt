package com.jopesvpn.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SessionStore(context: Context) {
    private val fallbackPrefs: SharedPreferences = context.applicationContext.getSharedPreferences(FALLBACK_NAME, Context.MODE_PRIVATE)
    private val prefs: SharedPreferences = runCatching { createPrefs(context) }.getOrElse { fallbackPrefs }

    private fun createPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    val token: String?
        get() = prefs.getString(KEY_TOKEN, null)

    val telegramId: Long?
        get() = prefs.getLong(KEY_TELEGRAM_ID, 0L).takeIf { it > 0L }

    val displayName: String?
        get() = prefs.getString(KEY_NAME, null)

    val username: String?
        get() = prefs.getString(KEY_USERNAME, null)

    fun save(token: String, telegramId: Long, name: String?, username: String?) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_TELEGRAM_ID, telegramId)
            .putString(KEY_NAME, name)
            .putString(KEY_USERNAME, username)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "jopes_session"
        const val FALLBACK_NAME = "jopes_session_fallback"
        const val KEY_TOKEN = "token"
        const val KEY_TELEGRAM_ID = "telegram_id"
        const val KEY_NAME = "name"
        const val KEY_USERNAME = "username"
    }
}
