package com.jopesvpn.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.InetSocketAddress
import java.net.Socket

object XrayRunner {
    private val mutex = Mutex()
    private val core = XrayCore()
    private var started = false

    suspend fun <T> withCore(
        assetPath: String,
        outboundJson: String,
        socksPort: Int,
        block: suspend () -> T,
    ): T? = mutex.withLock {
        val outbound = runCatching {
            Json.parseToJsonElement(outboundJson) as kotlinx.serialization.json.JsonObject
        }.getOrNull() ?: return@withLock null
        val config = XrayConfig.build(outbound, socksPort)
        core.initEnv(assetPath)
        val ok = runCatching {
            core.start(config)
            started = true
            true
        }.getOrDefault(false)
        if (!ok) return@withLock null
        try {
            if (!awaitSocks(socksPort)) return@withLock null
            block()
        } finally {
            if (started) {
                started = false
                runCatching { core.stop() }
                withContext(Dispatchers.IO) { kotlinx.coroutines.delay(120L) }
            }
        }
    }

    private suspend fun awaitSocks(port: Int): Boolean = withContext(Dispatchers.IO) {
        val deadline = System.currentTimeMillis() + 4000L
        while (System.currentTimeMillis() < deadline) {
            val connected = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 200)
                }
                true
            }.getOrDefault(false)
            if (connected) return@withContext true
            kotlinx.coroutines.delay(80L)
        }
        false
    }
}
