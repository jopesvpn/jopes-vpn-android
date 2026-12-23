package com.jopesvpn.vpn

data class SplitRoutingPlan(
    val allowed: List<String> = emptyList(),
    val disallowed: List<String> = emptyList(),
    val invalidSelection: Boolean = false,
)

object SplitTunnel {
    fun routingPlan(mode: String, packages: Set<String>, ownPackage: String): SplitRoutingPlan {
        val targets = packages.filter { it.isNotBlank() && it != ownPackage }.sorted()
        return when (mode) {
            "ONLY_SELECTED" -> SplitRoutingPlan(
                allowed = targets,
                invalidSelection = targets.isEmpty(),
            )
            "EXCLUDE_SELECTED" -> SplitRoutingPlan(disallowed = listOf(ownPackage) + targets)
            else -> SplitRoutingPlan(disallowed = listOf(ownPackage))
        }
    }

    private val excluded = listOf(
        "10.0.0.0" to 8,
        "100.64.0.0" to 10,
        "127.0.0.0" to 8,
        "169.254.0.0" to 16,
        "172.16.0.0" to 12,
        "192.0.0.0" to 24,
        "192.0.2.0" to 24,
        "192.168.0.0" to 16,
        "198.18.0.0" to 15,
        "198.51.100.0" to 24,
        "203.0.113.0" to 24,
        "224.0.0.0" to 4,
        "240.0.0.0" to 4,
    )

    fun publicIpv4Routes(): List<Pair<String, Int>> {
        val result = mutableListOf<Pair<String, Int>>()
        val excludedRanges = excluded.map { (address, prefix) ->
            val start = ipToLong(address)
            val size = 1L shl (32 - prefix)
            start to (start + size - 1)
        }
        var current = 0L
        for ((start, end) in excludedRanges.sortedBy { it.first }) {
            if (start > current) result += rangeToCidrs(current, start - 1)
            current = maxOf(current, end + 1)
        }
        if (current <= 0xFFFFFFFFL) result += rangeToCidrs(current, 0xFFFFFFFFL)
        return result
    }

    private fun rangeToCidrs(start: Long, end: Long): List<Pair<String, Int>> {
        val out = mutableListOf<Pair<String, Int>>()
        var value = start
        while (value <= end) {
            var prefix = 0
            for (candidate in 0..32) {
                val step = 1L shl (32 - candidate)
                val aligned = value and (step - 1) == 0L
                if (aligned && value + step - 1 <= end) {
                    prefix = candidate
                    break
                }
            }
            out += longToIp(value) to prefix
            value += 1L shl (32 - prefix)
        }
        return out
    }

    private fun ipToLong(ip: String): Long =
        ip.split('.').fold(0L) { acc, part -> (acc shl 8) or part.toLong() }

    private fun longToIp(value: Long): String =
        listOf(24, 16, 8, 0).joinToString(".") { shift -> ((value shr shift) and 0xFF).toString() }
}
