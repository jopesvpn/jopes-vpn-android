package com.jopesvpn.network

import com.jopesvpn.vpn.XrayRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ServerSpeedTester(
    private val assetPath: String,
    private val portProvider: () -> Int,
) {
    suspend fun measure(
        outboundJson: String,
        onProgress: suspend (SpeedProgress) -> Unit = {},
    ): SpeedResult? = withContext(Dispatchers.IO) {
        val port = portProvider()
        XrayRunner.withCore(assetPath, outboundJson, port) {
            SpeedTester(proxyPort = port).measure(onProgress)
        }
    }
}
