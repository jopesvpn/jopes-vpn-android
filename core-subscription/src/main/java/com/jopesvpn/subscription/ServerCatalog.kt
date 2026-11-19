package com.jopesvpn.subscription

data class ServerProfile(
    val name: String,
    val protocol: String,
    val address: String,
    val port: Int,
    val outbound: kotlinx.serialization.json.JsonObject,
)

fun ServerProfile.flagEmoji(): String {
    val codePoints = name.codePoints().toArray()
    if (codePoints.size >= 2 && codePoints[0] in 0x1F1E6..0x1F1FF && codePoints[1] in 0x1F1E6..0x1F1FF) {
        return String(codePoints, 0, 2)
    }
    return "🌐"
}

private fun stripFlags(value: String): String {
    val out = StringBuilder()
    var index = 0
    while (index < value.length) {
        val codePoint = value.codePointAt(index)
        if (codePoint in 0x1F1E6..0x1F1FF) {
            index += Character.charCount(codePoint)
            if (index < value.length) {
                val next = value.codePointAt(index)
                if (next in 0x1F1E6..0x1F1FF) index += Character.charCount(next)
            }
            continue
        }
        out.appendCodePoint(codePoint)
        index += Character.charCount(codePoint)
    }
    return out.toString().replace(Regex("\\s+"), " ").trim()
}

fun ServerProfile.country(): String {
    val body = stripFlags(name)
    return body.substringBefore('·').trim().ifBlank { address }
}

fun ServerProfile.displayName(): String = stripFlags(name).ifBlank { address }

fun ServerProfile.shortName(): String =
    name.substringAfter('·', name).trim().ifBlank { protocol.uppercase() }

fun ServerProfile.protocolLabel(): String {
    val lower = frontProtocol().lowercase()
    return when {
        lower == "hysteria" || lower == "hysteria2" -> "Hysteria2"
        lower == "vless" -> vlessLabel()
        lower == "trojan" -> "Trojan"
        lower == "shadowsocks" -> "Shadowsocks"
        else -> lower.uppercase()
    }
}

private fun ServerProfile.frontProtocol(): String = protocol

private fun ServerProfile.vlessLabel(): String {
    val stream = outbound["streamSettings"]?.let { it as? kotlinx.serialization.json.JsonObject } ?: return "VLESS"
    val network = stream["network"]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: "tcp"
    val security = stream["security"]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content } ?: "none"
    return when {
        network == "xhttp" -> "XHTTP"
        security == "reality" -> "VLESS + REALITY"
        security == "tls" -> "VLESS + TLS"
        else -> "VLESS"
    }
}

class ServerFilter(private val servers: List<ServerProfile>) {
    fun byCountry(query: String): List<ServerProfile> {
        val needle = query.trim()
        if (needle.isEmpty()) return servers
        return servers.filter { it.name.contains(needle, ignoreCase = true) || it.country().contains(needle, ignoreCase = true) }
    }

    fun search(query: String): List<ServerProfile> {
        val needle = query.trim()
        if (needle.isEmpty()) return servers
        return servers.filter {
            it.name.contains(needle, ignoreCase = true) ||
                it.address.contains(needle, ignoreCase = true) ||
                it.protocolLabel().contains(needle, ignoreCase = true)
        }
    }
}
