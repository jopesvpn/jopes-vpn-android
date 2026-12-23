package com.jopesvpn.vpn

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XrayConfigTest {
    private val json = Json { prettyPrint = false }
    private val allowedTop = setOf("log", "dns", "routing", "inbounds", "outbounds")

    private fun outbound(protocol: String): JsonObject = json.parseToJsonElement(
        when (protocol) {
            "vless-reality" -> """{"protocol":"vless","settings":{"vnext":[{"address":"203.0.113.10","port":2443,"users":[{"id":"11111111-2222-3333-4444-555555555555","encryption":"none","flow":"xtls-rprx-vision"}]}]},"streamSettings":{"network":"tcp","security":"reality","realitySettings":{"serverName":"example.com","fingerprint":"chrome","publicKey":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","shortId":"0123456789abcdef"}}}"""
            "vless-xhttp" -> """{"protocol":"vless","settings":{"vnext":[{"address":"203.0.113.10","port":443,"users":[{"id":"11111111-2222-3333-4444-555555555555","encryption":"none"}]}]},"streamSettings":{"network":"xhttp","security":"tls","tlsSettings":{"serverName":"example.com"},"xhttpSettings":{"path":"/connect","host":"example.com","mode":"auto"}}}"""
            "hysteria2" -> """{"protocol":"hysteria","settings":{"address":"203.0.113.10","port":4443,"version":2},"streamSettings":{"network":"hysteria","security":"tls","tlsSettings":{"serverName":"example.com"},"hysteriaSettings":{"version":2,"auth":"11111111-2222-3333-4444-555555555555"}}}"""
            "trojan" -> """{"protocol":"trojan","settings":{"servers":[{"address":"203.0.113.10","port":443,"password":"secret"}]},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com"}}}"""
            else -> """{"protocol":"shadowsocks","settings":{"servers":[{"address":"203.0.113.10","port":13053,"method":"aes-256-gcm","password":"secret"}]}}"""
        }
    ).jsonObject

    private fun validate(configText: String) {
        val root = json.parseToJsonElement(configText).jsonObject
        assertTrue("unknown top-level keys: ${root.keys - allowedTop}", root.keys.all { it in allowedTop })
        assertFalse("sniffing must not be top-level", root.containsKey("sniffing"))
        val dns = root["dns"]!!.jsonObject
        assertTrue(dns["queryStrategy"]!!.jsonPrimitive.content in setOf("UseIP", "UseIPv4"))
        val routing = root["routing"]!!.jsonObject
        val rules = routing["rules"] as JsonArray
        assertTrue(routing["domainStrategy"]!!.jsonPrimitive.content in setOf("AsIs", "IPIfNonMatch"))
        val outbounds = (root["outbounds"] as JsonArray).map { it.jsonObject }
        val tags = outbounds.map { it["tag"]!!.jsonPrimitive.content }.toSet()
        assertEquals(setOf("proxy", "direct", "block"), tags)
        for (rule in rules) {
            val obj = rule.jsonObject
            val tag = obj["outboundTag"]!!.jsonPrimitive.content
            assertTrue("rule references missing outbound $tag", tag in tags)
            val domain = obj["domain"]
            val ip = obj["ip"]
            assertTrue(domain != null || ip != null)
        }
        val inbound = root["inbounds"]!!.jsonArray.single().jsonObject
        assertEquals("socks", inbound["protocol"]!!.jsonPrimitive.content)
        assertTrue(inbound["settings"]!!.jsonObject["udp"]!!.jsonPrimitive.content == "true")
        for (o in outbounds) {
            val proto = o["protocol"]!!.jsonPrimitive.content
            assertTrue(proto in setOf("vless", "hysteria", "trojan", "shadowsocks", "freedom", "blackhole"))
        }
    }

    @Test
    fun allProtocolsAndOptionCombinationsProduceValidConfig() {
        val dnsVariants = listOf(
            listOf("1.1.1.1", "1.0.0.1"),
            listOf("https://cloudflare-dns.com/dns-query"),
            listOf("94.140.14.14", "94.140.15.15"),
        )
        for (proto in listOf("vless-reality", "vless-xhttp", "hysteria2", "trojan", "shadowsocks")) {
            for (adBlock in listOf(false, true)) {
                for (lanBypass in listOf(false, true)) {
                    for (ipv6 in listOf(false, true)) {
                        for (dns in dnsVariants) {
                            for (geo in listOf(false, true)) {
                                val text = XrayConfig.build(
                                    outbound = outbound(proto),
                                    socksPort = 10808,
                                    dns = dns,
                                    adBlock = adBlock,
                                    lanBypass = lanBypass,
                                    geoReady = geo,
                                    ipv6Blocked = ipv6,
                                )
                                validate(text)
                                if (!geo) {
                                    assertFalse(text.contains("geosite:"))
                                    assertFalse(text.contains("geoip:"))
                                }
                                if (ipv6) {
                                    assertTrue(text.contains("\"queryStrategy\":\"UseIPv4\""))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
