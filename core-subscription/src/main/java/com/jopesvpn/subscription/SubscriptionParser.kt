package com.jopesvpn.subscription

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

class SubscriptionException(message: String) : Exception(message)

data class SubscriptionParseResult(
    val profiles: List<ServerProfile>,
    val skipped: Int,
)

class SubscriptionParser {
    fun parse(payload: String): List<ServerProfile> = parseDetailed(payload).profiles

    fun parseDetailed(payload: String): SubscriptionParseResult {
        val trimmed = payload.trim()
        if (trimmed.isEmpty()) throw SubscriptionException("Пустая подписка.")
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val profiles = parseXrayJson(trimmed)
            if (profiles.isEmpty()) throw SubscriptionException("В подписке нет серверов.")
            return SubscriptionParseResult(profiles, 0)
        }
        val decoded = decodeBase64(trimmed) ?: trimmed
        val decodedTrimmed = decoded.trim()
        if (decodedTrimmed.startsWith("[") || decodedTrimmed.startsWith("{")) {
            val profiles = parseXrayJson(decodedTrimmed)
            if (profiles.isEmpty()) throw SubscriptionException("В подписке нет серверов.")
            return SubscriptionParseResult(profiles, 0)
        }
        val profiles = mutableListOf<ServerProfile>()
        var skipped = 0
        decoded.lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .forEach { line ->
                runCatching { parseUri(line) }
                    .onSuccess { profiles += it }
                    .onFailure { skipped += 1 }
            }
        if (profiles.isEmpty()) throw SubscriptionException("В подписке нет серверов.")
        return SubscriptionParseResult(profiles, skipped)
    }

    private fun decodeBase64(value: String): String? {
        val compact = value.filterNot(Char::isWhitespace)
        return runCatching {
            val bytes = runCatching { Base64.getUrlDecoder().decode(compact) }
                .recoverCatching { Base64.getDecoder().decode(compact) }
                .getOrThrow()
            val text = String(bytes, Charsets.UTF_8)
            text.takeIf { it.contains("://") || it.trimStart().startsWith("{") || it.trimStart().startsWith("[") }
        }.getOrNull()
    }

    private fun parseUri(uri: String): ServerProfile = when (val scheme = schemeOf(uri)) {
        "vless" -> parseVless(uri)
        "trojan" -> parseTrojan(uri)
        "hysteria2", "hy2" -> parseHysteria2(uri)
        "ss" -> parseShadowsocks(uri)
        else -> throw SubscriptionException("Неподдерживаемый протокол: $scheme")
    }

    private fun schemeOf(uri: String): String = uri.substringBefore("://", "").lowercase()

    private fun parseVless(uri: String): ServerProfile {
        val parsed = URI(uri)
        val id = parsed.userInfo ?: throw SubscriptionException("VLESS без UUID.")
        val host = parsed.host ?: throw SubscriptionException("VLESS без адреса.")
        val port = parsed.port.takeIf { it > 0 } ?: throw SubscriptionException("VLESS без порта.")
        val query = queryMap(parsed.rawQuery)
        val network = query["type"] ?: "tcp"
        val security = query["security"] ?: "none"

        val stream = buildJsonObject {
            put("network", network)
            put("security", security)
            when (security) {
                "reality" -> put("realitySettings", buildJsonObject {
                    put("serverName", query["sni"].orEmpty())
                    put("fingerprint", query["fp"] ?: "chrome")
                    put("publicKey", query["pbk"].orEmpty())
                    put("shortId", query["sid"].orEmpty())
                })
                "tls" -> put("tlsSettings", tlsSettings(query, host))
            }
            when (network) {
                "xhttp" -> put("xhttpSettings", buildJsonObject {
                    put("path", query["path"] ?: "/")
                    put("host", query["host"] ?: host)
                    put("mode", query["mode"] ?: "auto")
                    query["extra"]?.let { raw ->
                        runCatching { xtraJson(raw) }.getOrNull()?.let { extra ->
                            put("extra", extra)
                        }
                    }
                })
                "tcp" -> put("tcpSettings", buildJsonObject {
                    put("header", buildJsonObject { put("type", "none") })
                })
            }
        }

        val user = buildJsonObject {
            put("id", id)
            put("encryption", "none")
            query["flow"]?.takeIf(String::isNotBlank)?.let { put("flow", it) }
        }
        val outbound = buildJsonObject {
            put("protocol", "vless")
            put("settings", buildJsonObject {
                put("vnext", buildJsonArray {
                    add(buildJsonObject {
                        put("address", host)
                        put("port", port)
                        put("users", buildJsonArray { add(user) })
                    })
                })
            })
            put("streamSettings", stream)
        }
        return ServerProfile(fragmentName(parsed), "vless", host, port, outbound)
    }

    private fun parseTrojan(uri: String): ServerProfile {
        val parsed = URI(uri)
        val password = parsed.userInfo ?: throw SubscriptionException("Trojan без пароля.")
        val host = parsed.host ?: throw SubscriptionException("Trojan без адреса.")
        val port = parsed.port.takeIf { it > 0 } ?: throw SubscriptionException("Trojan без порта.")
        val query = queryMap(parsed.rawQuery)
        val outbound = buildJsonObject {
            put("protocol", "trojan")
            put("settings", buildJsonObject {
                put("servers", buildJsonArray {
                    add(buildJsonObject {
                        put("address", host)
                        put("port", port)
                        put("password", password)
                    })
                })
            })
            put("streamSettings", buildJsonObject {
                put("network", "tcp")
                put("security", "tls")
                put("tlsSettings", tlsSettings(query, host))
            })
        }
        return ServerProfile(fragmentName(parsed), "trojan", host, port, outbound)
    }

    private fun parseHysteria2(uri: String): ServerProfile {
        val parsed = URI(uri)
        val password = parsed.userInfo ?: throw SubscriptionException("Hysteria2 без пароля.")
        val host = parsed.host ?: throw SubscriptionException("Hysteria2 без адреса.")
        val port = parsed.port.takeIf { it > 0 } ?: throw SubscriptionException("Hysteria2 без порта.")
        val query = queryMap(parsed.rawQuery)
        val sni = query["sni"] ?: host
        val obfsPassword = query["obfs-password"]

        val stream = buildJsonObject {
            put("network", "hysteria")
            put("security", "tls")
            if (query["obfs"] == "salamander" && !obfsPassword.isNullOrEmpty()) {
                put("finalmask", buildJsonObject {
                    put("udp", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "salamander")
                            put("settings", buildJsonObject { put("password", obfsPassword) })
                        })
                    })
                })
            }
            put("tlsSettings", tlsSettings(query, sni))
            put("hysteriaSettings", buildJsonObject {
                put("version", 2)
                put("auth", password)
                put("masquerade", buildJsonObject {
                    put("type", "proxy")
                    put("rewriteHost", true)
                    put("url", "https://$sni")
                })
            })
        }
        val outbound = buildJsonObject {
            put("protocol", "hysteria")
            put("settings", buildJsonObject {
                put("address", host)
                put("port", port)
                put("version", 2)
            })
            put("streamSettings", stream)
        }
        return ServerProfile(fragmentName(parsed), "hysteria2", host, port, outbound)
    }

    private fun parseShadowsocks(uri: String): ServerProfile {
        val parsed = URI(uri)
        val userInfo = parsed.userInfo ?: throw SubscriptionException("Shadowsocks без пароля.")
        val decoded = runCatching {
            String(Base64.getDecoder().decode(userInfo), Charsets.UTF_8)
        }.getOrNull()?.takeIf { ':' in it }
            ?: decode(userInfo).takeIf { ':' in it }
            ?: throw SubscriptionException("Shadowsocks: неверный формат.")
        val method = decoded.substringBefore(':')
        val password = decoded.substringAfter(':')
        val host = parsed.host ?: throw SubscriptionException("Shadowsocks без адреса.")
        val port = parsed.port.takeIf { it > 0 } ?: throw SubscriptionException("Shadowsocks без порта.")
        val outbound = buildJsonObject {
            put("protocol", "shadowsocks")
            put("settings", buildJsonObject {
                put("servers", buildJsonArray {
                    add(buildJsonObject {
                        put("address", host)
                        put("port", port)
                        put("method", method)
                        put("password", password)
                    })
                })
            })
        }
        return ServerProfile(fragmentName(parsed), "shadowsocks", host, port, outbound)
    }

    private fun xtraJson(raw: String): kotlinx.serialization.json.JsonElement {
        val element = Json.parseToJsonElement(raw)
        if (element !is JsonObject) throw IllegalArgumentException("extra")
        return element
    }

    private fun tlsSettings(query: Map<String, String>, fallbackHost: String): JsonObject =
        buildJsonObject {
            put("serverName", query["sni"] ?: fallbackHost)
            query["fp"]?.let { put("fingerprint", it) }
            query["alpn"]?.let { value ->
                put("alpn", buildJsonArray {
                    value.split(',').map(String::trim).filter(String::isNotEmpty).forEach { add(JsonPrimitive(it)) }
                })
            }
        }

    private fun parseXrayJson(payload: String): List<ServerProfile> {
        val root = runCatching { Json.parseToJsonElement(payload) }
            .getOrElse { throw SubscriptionException("Некорректный JSON подписки.") }
        val configs = when (root) {
            is JsonArray -> root.filterIsInstance<JsonObject>()
            is JsonObject -> listOf(root)
            else -> emptyList()
        }
        val profiles = mutableListOf<ServerProfile>()
        for (config in configs) {
            val outbounds = (config["outbounds"] as? JsonArray).orEmpty()
            for (element in outbounds) {
                val outbound = element as? JsonObject ?: continue
                val protocol = outbound["protocol"]?.jsonPrimitive?.contentOrNull() ?: continue
                val endpoint = endpointOf(outbound, protocol) ?: continue
                val name = outbound["tag"]?.jsonPrimitive?.contentOrNull()
                    ?: "${protocol} ${endpoint.first}:${endpoint.second}"
                profiles += ServerProfile(name, protocol, endpoint.first, endpoint.second, outbound)
            }
        }
        if (profiles.isEmpty()) throw SubscriptionException("В JSON-подписке нет серверов.")
        return profiles
    }

    private fun endpointOf(outbound: JsonObject, protocol: String): Pair<String, Int>? {
        val settings = outbound["settings"] as? JsonObject ?: return null
        if (protocol == "vless") {
            val server = settings["vnext"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
            return addressPort(server)
        }
        val server = settings["servers"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        return addressPort(server)
    }

    private fun addressPort(server: JsonObject): Pair<String, Int>? {
        val address = server["address"]?.jsonPrimitive?.contentOrNull() ?: return null
        val port = server["port"]?.jsonPrimitive?.intOrNull ?: return null
        if (port !in 1..65535) return null
        return address to port
    }

    private fun JsonPrimitive.contentOrNull(): String? =
        if (this is JsonPrimitive && !isString) null else content.takeIf(String::isNotBlank)

    private fun queryMap(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrEmpty()) return emptyMap()
        return rawQuery.split('&')
            .filter(String::isNotEmpty)
            .associate { pair ->
                decode(pair.substringBefore('=')) to decode(pair.substringAfter('=', ""))
            }
    }

    private fun fragmentName(uri: URI): String {
        val fallback = "${uri.host}:${uri.port}"
        return uri.rawFragment?.let(::decode)?.takeIf(String::isNotBlank) ?: fallback
    }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
}
