package com.jopesvpn.vpn

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

class XrayCore {
    private var controller: libv2ray.CoreController? = null

    private val callback = object : libv2ray.CoreCallbackHandler {
        override fun startup(): Long = 0L
        override fun shutdown(): Long = 0L
        override fun onEmitStatus(code: Long, message: String?): Long = 0L
    }

    val version: String
        get() = runCatching { libv2ray.Libv2ray.checkVersionX() }.getOrDefault("")

    fun initEnv(assetPath: String) {
        runCatching { libv2ray.Libv2ray.initCoreEnv(assetPath, "") }
    }

    @Synchronized
    fun start(configJson: String) {
        if (controller?.isRunning == true) return
        val core = libv2ray.Libv2ray.newCoreController(callback)
        core.startLoop(configJson, -1)
        controller = core
    }

    @Synchronized
    fun stop() {
        runCatching { controller?.stopLoop() }
        controller = null
    }

    val isRunning: Boolean
        @Synchronized get() = controller?.isRunning == true

    companion object {
        private val json = Json { prettyPrint = false }

        fun encodeOutbound(outbound: JsonObject): String =
            json.encodeToString(JsonObject.serializer(), outbound)
    }
}
