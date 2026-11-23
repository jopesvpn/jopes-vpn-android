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
        val proxyOutbound = JsonObject(outbound + ("tag" to JsonPrimitive("proxy")))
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
