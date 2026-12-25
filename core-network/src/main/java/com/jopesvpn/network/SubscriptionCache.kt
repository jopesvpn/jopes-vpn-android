package com.jopesvpn.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class CachedSubscription(
    val subscription: MobileWire.SubscriptionDto,
    val payload: String,
    val savedAt: Long,
)

class SubscriptionCache(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = runCatching { createPrefs() }.getOrElse {
        appContext.getSharedPreferences(FALLBACK_NAME, Context.MODE_PRIVATE)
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

    fun save(subscription: MobileWire.SubscriptionDto, payload: String, savedAt: Long = System.currentTimeMillis()) {
        val encoded = runCatching {
            MobileWire.json.encodeToString(MobileWire.SubscriptionDto.serializer(), subscription)
        }.getOrNull() ?: return
        prefs.edit()
            .putString(KEY_SUBSCRIPTION, encoded)
            .putString(KEY_PAYLOAD, payload)
            .putLong(KEY_SAVED_AT, savedAt)
            .apply()
    }

    fun load(): CachedSubscription? {
        val encoded = prefs.getString(KEY_SUBSCRIPTION, null) ?: return null
        val payload = prefs.getString(KEY_PAYLOAD, null)?.takeIf { it.isNotBlank() } ?: return null
        val subscription = runCatching {
            MobileWire.json.decodeFromString(MobileWire.SubscriptionDto.serializer(), encoded)
        }.getOrNull() ?: return null
        return CachedSubscription(subscription, payload, prefs.getLong(KEY_SAVED_AT, 0L))
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "jopes_subscription_cache"
        const val FALLBACK_NAME = "jopes_subscription_cache_fallback"
        const val KEY_SUBSCRIPTION = "subscription"
        const val KEY_PAYLOAD = "payload"
        const val KEY_SAVED_AT = "saved_at"
    }
}
