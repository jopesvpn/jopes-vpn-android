package com.jopesvpn.vpn

object HevConfig {
    fun build(
        socksPort: Int,
        socksAddress: String = "127.0.0.1",
        tcpBufferSize: Int = 196608,
        udpRecvBufferSize: Int = 1048576,
        maxSessionCount: Int = 2048,
    ): String = """
        tunnel:
          mtu: 1380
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
          connect-timeout: 5000
          tcp-read-write-timeout: 300000
          udp-read-write-timeout: 60000
          task-stack-size: 20480
          log-level: error
    """.trimIndent() + "\n"
}
