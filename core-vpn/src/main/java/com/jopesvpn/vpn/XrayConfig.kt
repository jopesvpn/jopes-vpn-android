package com.jopesvpn.vpn

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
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
        adBlock: Boolean = false,
        lanBypass: Boolean = true,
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
            putJsonObject("sniffing") {
                put("enabled", true)
                put("destOverride", buildJsonArray {
                    add(JsonPrimitive("http"))
                    add(JsonPrimitive("tls"))
                    add(JsonPrimitive("quic"))
                })
                put("routeOnly", true)
            }
            putJsonObject("routing") {
                put("domainStrategy", "IPIfNonMatch")
                putJsonArray("rules") {
                    if (adBlock) {
                        add(buildJsonObject {
                            put("type", "field")
                            putJsonArray("domain") { add(JsonPrimitive("geosite:category-ads-all")) }
                            put("outboundTag", "block")
                        })
                    }
                    if (lanBypass) {
                        add(buildJsonObject {
                            put("type", "field")
                            putJsonArray("ip") {
                                add(JsonPrimitive("geoip:private"))
                                add(JsonPrimitive("127.0.0.0/8"))
                                add(JsonPrimitive("10.0.0.0/8"))
                                add(JsonPrimitive("172.16.0.0/12"))
                                add(JsonPrimitive("192.168.0.0/16"))
                                add(JsonPrimitive("169.254.0.0/16"))
                            }
                            put("outboundTag", "direct")
                        })
                    }
                }
            }
            putJsonArray("inbounds") {
                add(buildJsonObject {
                    put("tag", "socks-in")
                    put("listen", socksListen)
                    put("port", socksPort)
                    put("protocol", "socks")
                    putJsonObject("settings") { put("udp", true) }
                    putJsonObject("sniffing") {
                        put("enabled", true)
                        put("destOverride", buildJsonArray {
                            add(JsonPrimitive("http"))
                            add(JsonPrimitive("tls"))
                            add(JsonPrimitive("quic"))
                        })
                        put("routeOnly", true)
                    }
                })
            }
            putJsonArray("outbounds") {
                add(proxyOutbound)
                add(buildJsonObject {
                    put("tag", "direct")
                    put("protocol", "freedom")
                    put("settings", buildJsonObject { put("domainStrategy", "AsIs") })
                })
                add(buildJsonObject {
                    put("tag", "block")
                    put("protocol", "blackhole")
                    put("settings", buildJsonObject {})
                })
            }
        }
        return json.encodeToString(JsonObject.serializer(), config)
    }
}
