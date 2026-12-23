package com.jopesvpn.network

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.util.UUID

class DeviceIdentity(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: android.content.SharedPreferences = runCatching { createPrefs() }.getOrElse {
        appContext.getSharedPreferences(FALLBACK_NAME, Context.MODE_PRIVATE)
    }

    private fun createPrefs(): android.content.SharedPreferences {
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

    val hwid: String = prefs.getString(KEY_HWID, null) ?: migrateLegacy() ?: createHwid().also {
        prefs.edit().putString(KEY_HWID, it).apply()
    }

    private fun migrateLegacy(): String? {
        val legacy = appContext.getSharedPreferences(LEGACY_PREFS, android.content.Context.MODE_PRIVATE)
        val old = legacy.getString(KEY_HWID, null)?.takeIf { it.isNotBlank() } ?: return null
        prefs.edit().putString(KEY_HWID, old).apply()
        legacy.edit().remove(KEY_HWID).apply()
        return old
    }

    fun remnawaveHeaders(): Map<String, String> = mapOf(
        "X-HWID" to hwid,
        "X-Device-OS" to "Android",
        "X-Device-Model" to "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(128),
        "X-Ver-OS" to Build.VERSION.RELEASE.take(32),
        "User-Agent" to "JopesVPN/${appVersion(appContext)} (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})",
    )

    private fun createHwid(): String {
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim().orEmpty()
        val usable = androidId.length >= 8 && androidId != LEGACY_EMULATOR_ID && androidId.all { it.isLetterOrDigit() }
        val seed = if (usable) {
            "jopes-hwid-v2:$androidId:${Build.MANUFACTURER}:${Build.MODEL}"
        } else {
            "jopes-hwid-v2:${Build.BOARD}|${Build.BRAND}|${Build.DEVICE}|${Build.MODEL}|${Build.ID}|${UUID.randomUUID()}"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    }.getOrDefault("0.0.0")

    private companion object {
        const val PREFS_NAME = "jopes_device_secure"
        const val FALLBACK_NAME = "jopes_device_fallback"
        const val LEGACY_PREFS = "jopes_device"
        const val KEY_HWID = "hwid"
        const val LEGACY_EMULATOR_ID = "9774d56d682e549c"
    }
}
