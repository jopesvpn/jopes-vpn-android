package com.jopesvpn.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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
        adBlock: Boolean = false,
        lanBypass: Boolean = true,
        geoReady: Boolean = false,
        ipv6Blocked: Boolean = false,
        block: suspend () -> T,
    ): T? = mutex.withLock {
        val outbound = runCatching {
            Json.parseToJsonElement(outboundJson) as JsonObject
        }.getOrNull() ?: return@withLock null
        val config = XrayConfig.build(outbound, socksPort, adBlock = adBlock, lanBypass = lanBypass, geoReady = geoReady, ipv6Blocked = ipv6Blocked)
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
                withContext(Dispatchers.IO) { delay(120L) }
            }
        }
    }

    suspend fun <T> withCoreConfig(
        assetPath: String,
        configJson: String,
        socksPort: Int,
        block: suspend () -> T,
    ): T? = mutex.withLock {
        core.initEnv(assetPath)
        val ok = runCatching {
            core.start(configJson)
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
                withContext(Dispatchers.IO) { delay(120L) }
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
            delay(80L)
        }
        false
    }
}
