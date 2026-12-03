package com.jopesvpn.network

import android.content.Context
import android.os.Build
import java.security.MessageDigest
import java.util.UUID

class DeviceIdentity(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext
        .getSharedPreferences("jopes_device", Context.MODE_PRIVATE)

    val hwid: String = prefs.getString(KEY_HWID, null) ?: createHwid().also {
        prefs.edit().putString(KEY_HWID, it).apply()
    }

    fun remnawaveHeaders(): Map<String, String> = mapOf(
        "X-HWID" to hwid,
        "X-Device-OS" to "Android",
        "X-Device-Model" to "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(128),
        "X-Ver-OS" to Build.VERSION.RELEASE.take(32),
        "User-Agent" to "JopesVPN/${appVersion(appContext)} (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})",
    )

    private fun createHwid(): String {
        val seed = "${Build.BOARD}|${Build.BRAND}|${Build.DEVICE}|${Build.MODEL}|${Build.ID}|${UUID.randomUUID()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun appVersion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    }.getOrDefault("0.0.0")

    private companion object {
        const val KEY_HWID = "hwid"
    }
}
