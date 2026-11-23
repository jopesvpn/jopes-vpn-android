package com.jopesvpn.vpn

object HevTunnel {
    init {
        System.loadLibrary("hev-socks5-tunnel")
    }

    external fun TProxyStartService(config: String, fd: Int): Boolean

    external fun TProxyStopService(): Boolean
    external fun TProxyIsRunning(): Boolean
    external fun TProxyGetStats(): LongArray
}
