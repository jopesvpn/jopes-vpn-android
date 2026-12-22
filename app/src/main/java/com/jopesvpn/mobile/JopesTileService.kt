package com.jopesvpn.mobile

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.vpn.JopesVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class JopesTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val active = JopesVpnService.state.value.active
            updateTile(active)
        }
    }

    override fun onClick() {
        super.onClick()
        val active = JopesVpnService.state.value.active
        if (active) {
            JopesVpnService.stop(this)
            updateTile(false)
            return
        }
        val saved = ConnectionStore(this).load()
        if (saved == null) {
            openApp()
            return
        }
        val consent = android.net.VpnService.prepare(this)
        if (consent != null) {
            openApp()
            return
        }
        JopesVpnService.start(
            this,
            saved.outbound,
            saved.serverName,
            saved.dns,
            saved.splitMode,
            saved.splitPackages,
        )
        updateTile(true)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun updateTile(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Jopes VPN"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_launcher_foreground)
        tile.subtitle = if (active) "Подключено" else "Отключено"
        tile.updateTile()
    }

    private fun openApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    android.app.PendingIntent.getActivity(
                        this,
                        0,
                        intent,
                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }
}
