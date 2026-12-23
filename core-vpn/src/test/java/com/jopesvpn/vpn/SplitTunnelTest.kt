package com.jopesvpn.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class SplitTunnelTest {
    private fun contains(routes: List<Pair<String, Int>>, ip: String): Boolean {
        val value = ip.split('.').fold(0L) { acc, part -> (acc shl 8) or part.toLong() }
        return routes.any { (network, prefix) ->
            val base = network.split('.').fold(0L) { acc, part -> (acc shl 8) or part.toLong() }
            val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
            (value and mask) == (base and mask)
        }
    }

    @Test
    fun coversPublicAddressesAndSkipsPrivateRanges() {
        val routes = SplitTunnel.publicIpv4Routes()
        assertTrue(contains(routes, "203.0.113.10"))
        assertTrue(contains(routes, "198.51.100.20"))
        assertTrue(contains(routes, "8.8.8.8"))
        assertFalse(contains(routes, "10.1.2.3"))
        assertFalse(contains(routes, "192.168.1.1"))
        assertFalse(contains(routes, "172.16.0.1"))
        assertFalse(contains(routes, "127.0.0.1"))
        assertFalse(contains(routes, "100.64.0.1"))
        assertFalse(contains(routes, "224.0.0.1"))
    }

    @Test
    fun routingPlanCoversAllModesAndSkipsOwnPackage() {
        val all = SplitTunnel.routingPlan("ALL", setOf("com.example.app"), "com.jopesvpn.mobile")
        assertEquals(emptyList<String>(), all.allowed)
        assertEquals(listOf("com.jopesvpn.mobile"), all.disallowed)

        val only = SplitTunnel.routingPlan(
            "ONLY_SELECTED",
            setOf("com.example.app", "com.jopesvpn.mobile"),
            "com.jopesvpn.mobile",
        )
        assertEquals(listOf("com.example.app"), only.allowed)
        assertEquals(emptyList<String>(), only.disallowed)

        val exclude = SplitTunnel.routingPlan(
            "EXCLUDE_SELECTED",
            setOf("com.example.app", "com.jopesvpn.mobile"),
            "com.jopesvpn.mobile",
        )
        assertEquals(emptyList<String>(), exclude.allowed)
        assertEquals(listOf("com.jopesvpn.mobile", "com.example.app"), exclude.disallowed)
    }

    @Test
    fun emptyOnlySelectedIsRejected() {
        val plan = SplitTunnel.routingPlan("ONLY_SELECTED", emptySet(), "com.jopesvpn.mobile")
        assertTrue(plan.invalidSelection)
        assertTrue(plan.allowed.isEmpty())
    }

    @Test
    fun routesAreValidCidrs() {
        for ((network, prefix) in SplitTunnel.publicIpv4Routes()) {
            assertTrue(prefix in 0..32)
            InetAddress.getByName(network)
        }
    }
}
