package com.jopesvpn.vpn

import android.content.Context
import java.io.File

object XrayAssets {
    data class Result(val dir: String, val geoReady: Boolean)

    @Volatile
    private var cached: Result? = null

    fun ensure(context: Context): Result {
        cached?.let { if (File(it.dir, "geoip.dat").exists() == it.geoReady) return it }
        val dir = File(context.filesDir, "xray").apply { mkdirs() }
        val geoip = File(dir, "geoip.dat")
        val geosite = File(dir, "geosite.dat")
        var ready = geoip.exists() && geosite.exists() && geoip.length() > 1024 && geosite.length() > 1024
        if (!ready) {
            ready = runCatching {
                copyAsset(context, "geoip.dat", geoip)
                copyAsset(context, "geosite.dat", geosite)
                geoip.length() > 1024 && geosite.length() > 1024
            }.getOrDefault(false)
        }
        val result = Result(dir.absolutePath, ready)
        cached = result
        return result
    }

    private fun copyAsset(context: Context, name: String, target: File) {
        if (target.exists() && target.length() > 1024) return
        context.assets.open(name).use { input ->
            val tmp = File(target.parentFile, "$name.tmp")
            tmp.outputStream().use { output -> input.copyTo(output) }
            if (!tmp.renameTo(target)) {
                target.outputStream().use { output -> tmp.inputStream().use { it.copyTo(output) } }
                tmp.delete()
            }
        }
    }
}
