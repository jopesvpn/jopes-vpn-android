package com.jopesvpn.vpn

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

object XrayConfig {
    private val json = Json { prettyPrint = false }

    fun build(
        outbound: JsonObject,
        socksPort: Int,
        socksListen: String = "127.0.0.1",
        dns: List<String> = listOf("1.1.1.1", "1.0.0.1"),
    ): String {
        val stream = (outbound["streamSettings"] as? JsonObject) ?: JsonObject(emptyMap())
        val tunedStream = JsonObject(
            stream + ("sockopt" to buildJsonObject {
                put("tcpFastOpen", true)
                put("tcpNoDelay", true)
                put("tcpKeepAlive", true)
            })
        )
        val proxyOutbound = JsonObject(
            outbound + mapOf(
                "tag" to JsonPrimitive("proxy"),
                "streamSettings" to tunedStream,
            )
        )
        val config = buildJsonObject {
            put("log", buildJsonObject { put("loglevel", "error") })
            putJsonObject("dns") {
                put("queryStrategy", "UseIP")
                putJsonArray("servers") { dns.forEach { add(JsonPrimitive(it)) } }
            }
            putJsonArray("inbounds") {
                add(buildJsonObject {
                    put("tag", "socks-in")
                    put("listen", socksListen)
                    put("port", socksPort)
                    put("protocol", "socks")
                    putJsonObject("settings") { put("udp", true) }
                })
            }
            putJsonArray("outbounds") {
                add(proxyOutbound)
            }
        }
        return json.encodeToString(JsonObject.serializer(), config)
    }
}
