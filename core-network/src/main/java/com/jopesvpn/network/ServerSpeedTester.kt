package com.jopesvpn.network

import com.jopesvpn.vpn.XrayRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.ConnectException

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
        onProgress: suspend (SpeedProgress) -> Unit = {},
    ): ServerSpeedOutcome = withContext(Dispatchers.IO) {
        if (activeProxyPort != null) {
            return@withContext runTester(activeProxyPort, onProgress)
        }
        val port = portProvider()
        val outcome = XrayRunner.withCore(assetPath, outboundJson, port) {
            try {
                Result.success(SpeedTester(proxyPort = port).measure(onProgress))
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
    ): ServerSpeedOutcome {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                return ServerSpeedOutcome(result = SpeedTester(proxyPort = proxyPort).measure(onProgress))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                lastError = error
                if (attempt == 0) kotlinx.coroutines.delay(350L)
            }
        }
        return ServerSpeedOutcome(error = classify(lastError))
    }

    suspend fun measureThroughLocalProxy(
        proxyPort: Int,
        onProgress: suspend (SpeedProgress) -> Unit = {},
    ): ServerSpeedOutcome = withContext(Dispatchers.IO) {
        runTester(proxyPort, onProgress)
    }

    private fun classify(error: Throwable?): String = when (error) {
        is SocketTimeoutException -> "Таймаут соединения"
        is UnknownHostException -> "Сервер не найден"
        is ConnectException -> "Сервер недоступен"
        else -> error?.message?.takeIf { it.isNotBlank() }?.take(60) ?: "Сервер не отвечает"
    }
}
