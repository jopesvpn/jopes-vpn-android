package com.jopesvpn.mobile

import android.app.PendingIntent
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.jopesvpn.network.AppSettingsStore
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnState
import com.jopesvpn.vpn.VpnPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class JopesTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listeningJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        updateTile(JopesVpnService.state.value)
        listeningJob?.cancel()
        listeningJob = scope.launch {
            JopesVpnService.state.collect { state -> updateTile(state) }
        }
    }

    override fun onStopListening() {
        listeningJob?.cancel()
        listeningJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val state = JopesVpnService.state.value
        if (state.active || state.phase == VpnPhase.CONNECTING || state.phase == VpnPhase.RECONNECTING) {
            JopesVpnService.stop(this)
            return
        }
        val saved = ConnectionStore(this).load()
        if (saved == null) {
            openApp()
            return
        }
        if (VpnService.prepare(this) != null) {
            openApp()
            return
        }
        val prefs = AppSettingsStore(this).preferences.value
        JopesVpnService.start(
            this,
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

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTile(state: VpnState) {
        val tile = qsTile ?: return
        val active = state.phase == VpnPhase.CONNECTED || state.phase == VpnPhase.CONNECTING || state.phase == VpnPhase.RECONNECTING
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Jopes VPN"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (state.phase) {
                VpnPhase.CONNECTED -> "Подключено"
                VpnPhase.CONNECTING, VpnPhase.RECONNECTING -> "Подключение…"
                VpnPhase.STOPPING -> "Отключение…"
                else -> "Отключено"
            }
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        fun requestUpdate(context: android.content.Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, JopesTileService::class.java))
            }
        }
    }
}
