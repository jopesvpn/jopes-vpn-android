package com.jopesvpn.network

import com.jopesvpn.vpn.XrayRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class ServerSpeedOutcome(
    val result: SpeedResult? = null,
    val error: String? = null,
)

class ServerSpeedTester(
    private val assetPath: String,
    private val portProvider: () -> Int,
) {
    suspend fun measure(
        outboundJson: String,
        activeProxyPort: Int? = null,
        adBlock: Boolean = false,
        lanBypass: Boolean = true,
        geoReady: Boolean = false,
        ipv6Blocked: Boolean = false,
        downloadSeconds: Double = SpeedTester.DEFAULT_DOWNLOAD_SECONDS,
        uploadSeconds: Double = SpeedTester.DEFAULT_UPLOAD_SECONDS,
        onProgress: suspend (SpeedProgress) -> Unit = {},
    ): ServerSpeedOutcome = withContext(Dispatchers.IO) {
        if (activeProxyPort != null) {
            return@withContext runTester(activeProxyPort, onProgress, downloadSeconds, uploadSeconds)
        }
        val port = portProvider()
        val outcome = XrayRunner.withCore(assetPath, outboundJson, port, adBlock = adBlock, lanBypass = lanBypass, geoReady = geoReady, ipv6Blocked = ipv6Blocked) {
            try {
                Result.success(SpeedTester(proxyPort = port, downloadSeconds = downloadSeconds, uploadSeconds = uploadSeconds).measure(onProgress))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
        when {
            outcome == null -> ServerSpeedOutcome(error = "Не удалось запустить туннель")
            outcome.isSuccess -> ServerSpeedOutcome(result = outcome.getOrNull())
            else -> ServerSpeedOutcome(error = classify(outcome.exceptionOrNull()))
        }
    }

    private suspend fun runTester(
        proxyPort: Int,
        onProgress: suspend (SpeedProgress) -> Unit,
        downloadSeconds: Double = SpeedTester.DEFAULT_DOWNLOAD_SECONDS,
        uploadSeconds: Double = SpeedTester.DEFAULT_UPLOAD_SECONDS,
    ): ServerSpeedOutcome {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                return ServerSpeedOutcome(result = SpeedTester(proxyPort = proxyPort, downloadSeconds = downloadSeconds, uploadSeconds = uploadSeconds).measure(onProgress))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                lastError = error
                if (attempt == 0) kotlinx.coroutines.delay(350L)
            }
        }
        return ServerSpeedOutcome(error = classify(lastError))
    }

    private fun classify(error: Throwable?): String = when (error) {
        is SocketTimeoutException -> "Таймаут соединения"
        is UnknownHostException -> "Сервер не найден"
        is ConnectException -> "Сервер недоступен"
        else -> maskSensitive(error?.message) ?: "Сервер не отвечает"
    }

    companion object {
        private val ipPattern = Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d+)?\\b")
        private val urlPattern = Regex("(?:https?|socks5?)://\\S+", RegexOption.IGNORE_CASE)
        private val uuidPattern = Regex("\\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\b")
        private val hostPortPattern = Regex("\\b[a-zA-Z0-9.-]+:\\d{2,5}\\b")

        fun maskSensitive(message: String?): String? {
            if (message.isNullOrBlank()) return null
            var result = message
            result = urlPattern.replace(result, "[адрес]")
            result = uuidPattern.replace(result, "[id]")
            result = ipPattern.replace(result, "[ip]")
            result = hostPortPattern.replace(result, "[адрес]")
            result = result.replace(Regex("\\s+"), " ").trim()
            return result.takeIf { it.isNotBlank() }?.take(80)
        }
    }
}
