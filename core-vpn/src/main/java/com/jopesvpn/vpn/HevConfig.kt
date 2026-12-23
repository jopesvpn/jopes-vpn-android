package com.jopesvpn.vpn

object HevConfig {
    fun build(
        socksPort: Int,
        socksAddress: String = "127.0.0.1",
        tcpBufferSize: Int = 262144,
        udpRecvBufferSize: Int = 1048576,
        maxSessionCount: Int = 2048,
    ): String = """
        tunnel:
          mtu: 1420
          ipv4: 198.18.0.1
          ipv6: 'fdfe:dcba:9876::1'
          icmp: 'off'
        socks5:
          port: $socksPort
          address: $socksAddress
          udp: 'udp'
          pipeline: true
          tcp-fastopen: true
        misc:
          tcp-buffer-size: $tcpBufferSize
          udp-recv-buffer-size: $udpRecvBufferSize
          udp-copy-buffer-nums: 32
          max-session-count: $maxSessionCount
          log-level: error
    """.trimIndent() + "\n"
}
