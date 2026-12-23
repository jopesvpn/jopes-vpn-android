package com.jopesvpn.subscription

data class ServerProfile(
    val name: String,
    val protocol: String,
    val address: String,
    val port: Int,
    val outbound: kotlinx.serialization.json.JsonObject,
) {
    val id: String
        get() = Integer.toHexString("$protocol|$name|$address|$port".hashCode())
}

fun ServerProfile.uniqueDisplayName(occurrence: Int, total: Int = occurrence): String {
    val base = country()
    return if (total > 1) "$base #$occurrence" else base
}

fun ServerProfile.roleBadge(): String {
    val lower = protocol.lowercase()
    return when {
        lower == "hysteria" || lower == "hysteria2" || lower == "hy2" -> "Быстрый / LTE"
        lower == "trojan" -> "Резервный TLS"
        lower == "shadowsocks" -> "Лёгкий / Батарея"
        lower == "vless" -> {
            val stream = outbound["streamSettings"] as? kotlinx.serialization.json.JsonObject
            val network = (stream?.get("network") as? kotlinx.serialization.json.JsonPrimitive)?.content
            when (network) {
                "xhttp" -> "Жёсткий DPI"
                else -> "Макс. обход"
            }
        }
        else -> protocolLabel()
    }
}

fun ServerProfile.bridgeTitle(): String {
    val names = mapOf("RU" to "Россия", "SE" to "Швеция", "DE" to "Германия", "NL" to "Нидерланды", "FI" to "Финляндия", "PL" to "Польша", "TR" to "Турция", "US" to "США", "GB" to "Великобритания", "FR" to "Франция")
    val codes = countryCodes().map { names[it] ?: it }
    return if (codes.size >= 2) "${codes[0]} → ${codes[1]}" else country()
}

fun ServerProfile.isBridge(): Boolean {
    val lower = name.lowercase()
    return lower.contains("мост") || lower.contains("bridge")
}

fun ServerProfile.countryCodes(): List<String> {
    val codePoints = name.codePoints().toArray()
    val codes = mutableListOf<String>()
    var i = 0
    while (i + 1 < codePoints.size) {
        if (codePoints[i] in 0x1F1E6..0x1F1FF && codePoints[i + 1] in 0x1F1E6..0x1F1FF) {
            val a = (codePoints[i] - 0x1F1E6 + 'A'.code).toChar()
            val b = (codePoints[i + 1] - 0x1F1E6 + 'A'.code).toChar()
            codes += "$a$b"
            i += 2
        } else {
            i += 1
        }
    }
    return codes.distinct()
}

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
    name.substringAfter('·', name).trim().replace("⚡", "").trim().ifBlank { protocol.uppercase() }


fun ServerProfile.isUdpProtocol(): Boolean {
    val lower = protocol.lowercase()
    if (lower == "hysteria" || lower == "hysteria2" || lower == "hy2") return true
    val stream = outbound["streamSettings"] as? kotlinx.serialization.json.JsonObject ?: return false
    val network = (stream["network"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.lowercase()
    return network == "hysteria" || network == "quic"
}

fun ServerProfile.pingPorts(): List<Int> =
    if (isUdpProtocol()) listOf(443, 2443, 80).filter { it != port } else listOf(port)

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
                it.country().contains(needle, ignoreCase = true) ||
                it.protocolLabel().contains(needle, ignoreCase = true) ||
                it.roleBadge().contains(needle, ignoreCase = true)
        }
    }
}

fun ServerProfile.countryCode(): String? {
    val codePoints = name.codePoints().toArray()
    if (codePoints.size >= 2 && codePoints[0] in 0x1F1E6..0x1F1FF && codePoints[1] in 0x1F1E6..0x1F1FF) {
        val first = codePoints[0] - 0x1F1E6 + 'A'.code
        val second = codePoints[1] - 0x1F1E6 + 'A'.code
        return "${first.toChar()}${second.toChar()}"
    }
    val lower = country().lowercase()
    return when {
        lower.contains("швец") || lower.contains("swed") -> "SE"
        lower.contains("росс") || lower.contains("russ") -> "RU"
        lower.contains("герм") || lower.contains("germ") -> "DE"
        lower.contains("нидер") || lower.contains("nether") -> "NL"
        lower.contains("финл") || lower.contains("finl") -> "FI"
        lower.contains("великобрит") || lower.contains("london") || lower.contains("британ") -> "GB"
        lower.contains("сша") || lower.contains("usa") || lower.contains("америк") -> "US"
        lower.contains("франц") || lower.contains("france") -> "FR"
        lower.contains("польш") || lower.contains("poland") -> "PL"
        lower.contains("турц") || lower.contains("turkey") -> "TR"
        lower.contains("казах") || lower.contains("kazakh") -> "KZ"
        lower.contains("сингапур") || lower.contains("singapore") -> "SG"
        lower.contains("япон") || lower.contains("japan") -> "JP"
        lower.contains("коре") || lower.contains("korea") -> "KR"
        lower.contains("швейцар") || lower.contains("switz") -> "CH"
        lower.contains("австр") || lower.contains("austria") -> "AT"
        lower.contains("чех") || lower.contains("czech") -> "CZ"
        lower.contains("эстон") || lower.contains("estonia") -> "EE"
        lower.contains("латв") || lower.contains("latvia") -> "LV"
        lower.contains("литв") || lower.contains("lithuan") -> "LT"
        lower.contains("румын") || lower.contains("romania") -> "RO"
        lower.contains("болгар") || lower.contains("bulgar") -> "BG"
        lower.contains("серби") || lower.contains("serbia") -> "RS"
        lower.contains("армян") || lower.contains("armenia") -> "AM"
        lower.contains("грузи") || lower.contains("georgia") -> "GE"
        else -> null
    }
}
