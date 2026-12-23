package com.jopesvpn.subscription

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ServerCatalogTest {
    private val parser = SubscriptionParser()

    private val swedenVless =
        "vless://11111111-2222-3333-4444-555555555555@203.0.113.10:2443" +
            "?encryption=none&flow=xtls-rprx-vision&type=tcp&security=reality" +
            "&sni=example.com&fp=chrome&pbk=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "&sid=0123456789abcdef#%F0%9F%87%B8%F0%9F%87%AA%20%D0%A8%D0%B2%D0%B5%D1%86%D0%B8%D1%8F%20%C2%B7%20VLESS%20Reality"

    private val russiaHysteria2 =
        "hysteria2://11111111-2222-3333-4444-555555555555@198.51.100.20:4443/" +
            "?obfs=salamander&obfs-password=secret&sni=sub.example.test#%F0%9F%87%B7%F0%9F%87%BA%20%D0%A0%D0%BE%D1%81%D1%81%D0%B8%D1%8F%20%C2%B7%20Hysteria%202"

    private val bridge =
        "vless://11111111-2222-3333-4444-555555555555@sub.example.test:443" +
            "?encryption=none&type=xhttp&path=%2Fconnect%2Fabc&host=sub.example.test&mode=stream-one" +
            "&security=tls&sni=sub.example.test&fp=chrome&alpn=h2#%F0%9F%87%B7%F0%9F%87%BA%20%D0%9C%D0%BE%D1%81%D1%82"

    private val servers: List<ServerProfile> = parser.parse(
        Base64.getEncoder().encodeToString(
            listOf(swedenVless, russiaHysteria2, bridge).joinToString("\n").toByteArray()
        )
    )

    @Test
    fun stripsFlagEmojiFromDisplayName() {
        assertEquals("Россия · Мост в Швецию", ServerProfile("🇷🇺 🇸🇪 Россия · Мост в Швецию", "vless", "h", 1, kotlinx.serialization.json.JsonObject(emptyMap())).displayName())
        assertEquals("Россия", ServerProfile("🇷🇺 🇸🇪 Россия · Мост в Швецию", "vless", "h", 1, kotlinx.serialization.json.JsonObject(emptyMap())).country())
    }

    @Test
    fun mapsCountriesFromFlags() {
        assertEquals("🇸🇪", servers[0].flagEmoji())
        assertEquals("🇷🇺", servers[1].flagEmoji())
        assertEquals("🇷🇺", servers[2].flagEmoji())
    }

    @Test
    fun extractsCityAndTitle() {
        assertEquals("Швеция", servers[0].country())
        assertEquals("VLESS Reality", servers[0].shortName())
        assertEquals("Hysteria 2", servers[1].shortName())
    }

    @Test
    fun detectsProtocolLabels() {
        assertEquals("VLESS + REALITY", servers[0].protocolLabel())
        assertEquals("Hysteria2", servers[1].protocolLabel())
        assertEquals("XHTTP", servers[2].protocolLabel())
    }

    @Test
    fun hysteriaUsesTcpFallbackForPing() {
        assertEquals(listOf(443, 2443, 80), servers[1].pingPorts())
        assertEquals(listOf(2443), servers[0].pingPorts())
    }

    @Test
    fun duplicateNamesGetUniqueOccurrence() {
        val a = ServerProfile("🇸🇪 Швеция · XHTTP", "vless", "203.0.113.10", 443, kotlinx.serialization.json.JsonObject(emptyMap()))
        val b = ServerProfile("🇸🇪 Швеция · XHTTP 2", "vless", "203.0.113.11", 443, kotlinx.serialization.json.JsonObject(emptyMap()))
        assertEquals("Швеция", a.uniqueDisplayName(1))
        assertEquals("Швеция #2", b.uniqueDisplayName(2))
        assertTrue(a.id != b.id)
    }

    @Test
    fun filtersByQueryAndCountry() {
        val filter = ServerFilter(servers)
        assertEquals(listOf("🇸🇪 Швеция · VLESS Reality"), filter.byCountry("Швеция").map { it.name })
        assertEquals(1, filter.search("мост").size)
        assertTrue(filter.search("нет-такого").isEmpty())
    }
}
