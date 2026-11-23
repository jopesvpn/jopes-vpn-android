package com.jopesvpn.vpn

import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray

class XrayCore {
    private var controller: CoreController? = null

    private val callback = object : CoreCallbackHandler {
        override fun startup(): Long = 0L
        override fun shutdown(): Long = 0L
        override fun onEmitStatus(code: Long, message: String?): Long = 0L
    }

    val version: String
        get() = runCatching { Libv2ray.checkVersionX() }.getOrDefault("")

    fun initEnv(assetPath: String) {
        runCatching { Libv2ray.initCoreEnv(assetPath, "") }
    }

    @Synchronized
    fun start(configJson: String) {
        if (controller?.isRunning == true) return
        val core = Libv2ray.newCoreController(callback)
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
}
