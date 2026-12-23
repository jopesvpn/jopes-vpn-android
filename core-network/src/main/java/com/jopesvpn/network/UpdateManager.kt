package com.jopesvpn.network

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class PendingUpdate(
    val versionName: String,
    val versionCode: Int,
    val url: String,
    val sha256: String,
    val notes: String,
    val mandatory: Boolean,
)

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Running(val progress: Float) : DownloadState
    data class Ready(val file: File) : DownloadState
    data class Failed(val message: String) : DownloadState
}

class UpdateManager(
    private val context: Context,
    baseUrl: String,
) {
    private val appContext = context.applicationContext
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    private val root = baseUrl.trimEnd('/')

    fun currentVersionCode(): Int = runCatching {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).let { info ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toInt()
            else @Suppress("DEPRECATION") info.versionCode
        }
    }.getOrDefault(0)

    fun pendingUpdate(version: MobileWire.VersionDto, currentCode: Int = currentVersionCode()): PendingUpdate? {
        if (version.versionCode <= 0 || version.versionCode <= currentCode) return null
        val url = version.url.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) return null
        return PendingUpdate(
            versionName = version.versionName.ifBlank { version.versionCode.toString() },
            versionCode = version.versionCode,
            url = url,
            sha256 = version.sha256.trim().lowercase(),
            notes = version.notes,
            mandatory = version.minVersionCode > currentCode,
        )
    }

    suspend fun download(
        update: PendingUpdate,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "jopes-vpn-${update.versionCode}.apk")
            val request = Request.Builder().url(update.url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Не удалось скачать обновление (${response.code}).")
                }
                val body = response.body ?: error("Пустой ответ сервера.")
                val total = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        var lastReported = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            copied += read
                            if (total > 0) {
                                val percent = ((copied * 100) / total).toInt()
                                if (percent != lastReported) {
                                    lastReported = percent
                                    onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (update.sha256.isNotEmpty() && actual != update.sha256) {
                    target.delete()
                    error("Файл обновления повреждён. Попробуй ещё раз.")
                }
            }
            onProgress(1f)
            target
        }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appContext.packageManager.canRequestPackageInstalls()

    fun installPermissionsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${appContext.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun verifySha256(file: File, expected: String): Boolean {
        if (expected.isBlank()) return true
        val actual = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull() ?: return false
        return actual == expected.lowercase()
    }

    fun install(file: File, expectedSha256: String = ""): Result<Unit> = runCatching {
        if (expectedSha256.isNotBlank() && !verifySha256(file, expectedSha256)) {
            file.delete()
            error("Файл обновления повреждён. Скачай заново.")
        }
        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
    }
}
