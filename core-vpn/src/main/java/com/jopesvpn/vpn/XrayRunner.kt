package com.jopesvpn.vpn

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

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
            block()
        } finally {
            if (started) {
                started = false
                runCatching { core.stop() }
            }
        }
    }
}
