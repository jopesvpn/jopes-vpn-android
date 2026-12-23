package com.jopesvpn.mobile

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.jopesvpn.network.AppSettingsStore
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.vpn.JopesVpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = AppSettingsStore(context).preferences.value
        if (!prefs.autoConnectOnBoot) return
        val saved = ConnectionStore(context).load() ?: return
        if (VpnService.prepare(context) != null) return
        runCatching {
            JopesVpnService.start(
            context,
            saved.outbound,
            saved.serverName,
            saved.dns,
            saved.splitMode,
            saved.splitPackages,
                adBlock = prefs.adBlock,
                lanBypass = prefs.lanBypass,
                ipv6Protection = prefs.ipv6Protection,
            )
        }
    }
}
