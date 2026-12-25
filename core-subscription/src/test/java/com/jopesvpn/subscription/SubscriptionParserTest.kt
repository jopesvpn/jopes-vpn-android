package com.jopesvpn.subscription

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SubscriptionParserTest {
    private val parser = SubscriptionParser()

    private val vlessReality =
        "vless://11111111-2222-3333-4444-555555555555@203.0.113.10:2443" +
            "?encryption=none&flow=xtls-rprx-vision&type=tcp&security=reality" +
            "&sni=example.com&fp=chrome&pbk=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA" +
            "&sid=0123456789abcdef#%F0%9F%87%B8%F0%9F%87%AA%20%D0%A8%D0%B2%D0%B5%D1%86%D0%B8%D1%8F"

    private val hysteria2 =
        "hysteria2://11111111-2222-3333-4444-555555555555@203.0.113.10:4443/" +
            "?obfs=salamander&obfs-password=secret&sni=connect.example.test#Sweden%20Hysteria%202"

    private val trojan =
        "trojan://password@203.0.113.10:10443?type=tcp&security=tls" +
            "&sni=connect.example.test&fp=chrome&alpn=http%2F1.1#Sweden%20Trojan"

    private val shadowsocks =
        "ss://${Base64.getEncoder().encodeToString("aes-256-gcm:pass".toByteArray())}" +
            "@203.0.113.10:13053#Sweden%20Shadowsocks"

    @Test
    fun parsesBase64ListOfAllSupportedProtocols() {
        val payload = Base64.getEncoder().encodeToString(
            listOf(vlessReality, hysteria2, trojan, shadowsocks).joinToString("\n").toByteArray()
        )
        val servers = parser.parse(payload)
        assertEquals(4, servers.size)
        assertEquals(listOf("vless", "hysteria2", "trojan", "shadowsocks"), servers.map { it.protocol })
        assertEquals("🇸🇪 Швеция", servers.first().name)
    }

    @Test
    fun vlessRealityCarriesVisionFlowAndRealitySettings() {
        val outbound = parser.parse(vlessReality).single().outbound.toString()
        assertTrue(outbound.contains("\"flow\":\"xtls-rprx-vision\""))
        assertTrue(outbound.contains("\"publicKey\":\"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\""))
        assertTrue(outbound.contains("\"shortId\":\"0123456789abcdef\""))
        assertTrue(outbound.contains("\"serverName\":\"example.com\""))
    }

    @Test
    fun hysteria2CarriesSalamanderFinalmask() {
        val outbound = parser.parse(hysteria2).single().outbound.toString()
        assertTrue(outbound.contains("\"type\":\"salamander\""))
        assertTrue(outbound.contains("\"password\":\"secret\""))
        assertTrue(outbound.contains("\"network\":\"hysteria\""))
        assertTrue(outbound.contains("\"auth\":\"11111111-2222-3333-4444-555555555555\""))
    }

    @Test
    fun shadowsocksDecodesCredentials() {
        val outbound = parser.parse(shadowsocks).single().outbound.toString()
        assertTrue(outbound.contains("\"method\":\"aes-256-gcm\""))
        assertTrue(outbound.contains("\"password\":\"pass\""))
    }

    @Test
    fun rejectsAllUnsupportedProtocols() {
        try {
            parser.parse("wireguard://x@example.test:1")
            throw AssertionError("expected failure")
        } catch (expected: SubscriptionException) {
            assertTrue(expected.message!!.contains("нет серверов"))
        }
    }

    @Test
    fun skipsBrokenLineAndKeepsValidServers() {
        val payload = Base64.getEncoder().encodeToString(
            listOf("wireguard://x@example.test:1", vlessReality, "broken-line", shadowsocks).joinToString("\n").toByteArray()
        )
        val result = parser.parseDetailed(payload)
        assertEquals(2, result.profiles.size)
        assertEquals(2, result.skipped)
    }

    @Test
    fun parsesBase64EncodedXrayJson() {
        val json = """{"outbounds":[{"protocol":"vless","tag":"Sweden","settings":{"vnext":[{"address":"203.0.113.10","port":2443,"users":[{"id":"11111111-2222-3333-4444-555555555555","encryption":"none"}]}]},"streamSettings":{"network":"tcp","security":"reality"}}]}"""
        val payload = Base64.getEncoder().encodeToString(json.toByteArray())
        val servers = parser.parse(payload)
        assertEquals(1, servers.size)
        assertEquals("vless", servers.single().protocol)
        assertEquals("Sweden", servers.single().name)
    }
}
