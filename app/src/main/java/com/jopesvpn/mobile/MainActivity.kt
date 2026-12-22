package com.jopesvpn.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jopesvpn.mobile.ui.AppShell
import com.jopesvpn.mobile.ui.AppViewModel
import com.jopesvpn.mobile.ui.LoginScreen
import com.jopesvpn.mobile.ui.theme.JopesTheme
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.network.SavedConnection
import com.jopesvpn.network.SplitTunnelMode
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.mobile.JopesApp
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    private var pendingOutbound: String? = null
    private var pendingName: String? = null
    private var pendingDns: String = ""
    private var pendingSplitMode: String = JopesVpnService.SPLIT_ALL
    private var pendingSplitPackages: Set<String> = emptySet()

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val outbound = pendingOutbound
        val name = pendingName
        val dns = pendingDns
        val splitMode = pendingSplitMode
        val splitPackages = pendingSplitPackages
        pendingOutbound = null
        pendingName = null
        pendingDns = ""
        pendingSplitMode = JopesVpnService.SPLIT_ALL
        pendingSplitPackages = emptySet()
        if (result.resultCode == Activity.RESULT_OK && outbound != null) {
            startVpn(outbound, name.orEmpty(), dns, splitMode, splitPackages)
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyHighestRefreshRate()
        setContent {
            JopesTheme {
                JopesRoot(onConnect = ::requestConnect)
            }
        }
    }

    private fun applyHighestRefreshRate() {
        val display = display ?: return
        val current = window.attributes
        val best = display.supportedModes
            .filter { it.physicalWidth == display.mode.physicalWidth && it.physicalHeight == display.mode.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        if (best.modeId != current.preferredDisplayModeId) {
            val attrs = window.attributes
            attrs.preferredDisplayModeId = best.modeId
            window.attributes = attrs
        }
    }

    private fun requestConnect(
        outbound: String,
        name: String,
        dns: String,
        splitMode: String,
        splitPackages: Set<String>,
    ) {
        val consent = VpnService.prepare(this)
        if (consent != null) {
            pendingOutbound = outbound
            pendingName = name
            pendingDns = dns
            pendingSplitMode = splitMode
            pendingSplitPackages = splitPackages
            vpnPermission.launch(consent)
        } else {
            startVpn(outbound, name, dns, splitMode, splitPackages)
        }
    }

    private fun startVpn(
        outbound: String,
        name: String,
        dns: String = "",
        splitMode: String = JopesVpnService.SPLIT_ALL,
        splitPackages: Set<String> = emptySet(),
    ) {
        ConnectionStore(this).save(SavedConnection(outbound, name, dns, splitMode, splitPackages))
        JopesVpnService.start(this, outbound, name, dns, splitMode, splitPackages)
    }
}

private fun openOverlaySettings(context: android.content.Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun JopesRoot(
    onConnect: (String, String, String, String, Set<String>) -> Unit,
    viewModel: AppViewModel = viewModel(factory = viewModelFactory()),
) {
    val state by viewModel.state.collectAsState()
    val vpnState by JopesVpnService.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(vpnState.active, vpnState.serverName) {
        viewModel.markConnected(if (vpnState.active) vpnState.serverName ?: "" else null)
    }

    if (state.loggedIn) {
        AppShell(
            state = state,
            vpnState = vpnState,
            onConnect = {
                val server = state.servers.getOrNull(state.selectedServer) ?: return@AppShell
                onConnect(
                    Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), server.outbound),
                    server.name,
                    state.preferences.customDns,
                    state.preferences.splitMode.name,
                    state.preferences.splitPackages,
                )
            },
            onReconnect = {
                val server = state.servers.getOrNull(state.selectedServer) ?: return@AppShell
                JopesVpnService.stop(context)
                onConnect(
                    Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), server.outbound),
                    server.name,
                    state.preferences.customDns,
                    state.preferences.splitMode.name,
                    state.preferences.splitPackages,
                )
            },
            onDisconnect = { JopesVpnService.stop(context) },
            onRequestOverlay = { openOverlaySettings(context) },
            onRefresh = viewModel::refresh,
            onSelectServer = viewModel::selectServer,
            onPickFastest = viewModel::pickFastestServer,
            onSetSplitMode = viewModel::setSplitMode,
            onSetSplitPackages = viewModel::setSplitPackages,
            onSetCustomDns = viewModel::setCustomDns,
            onSetAutoRefresh = viewModel::setAutoRefresh,
            onMeasureSpeed = viewModel::measureSpeed,
            onMeasurePings = viewModel::measurePings,
            onPingMonitoring = { active ->
                if (active) viewModel.startPingMonitoring() else viewModel.stopPingMonitoring()
            },
            onCheckUpdate = { viewModel.checkUpdate() },
            onDownloadUpdate = viewModel::downloadUpdate,
            onInstallUpdate = viewModel::installUpdate,
            onRequestInstallPermission = { viewModel.requestInstallPermission(context) },
            onDismissUpdate = viewModel::dismissUpdate,
            onLogout = {
                JopesVpnService.stop(context)
                viewModel.logout()
            },
        )
    } else {
        LoginScreen(
            loading = state.loading,
            error = state.error,
            onLogin = viewModel::login,
        )
    }
}

@Composable
private fun viewModelFactory(): ViewModelProvider.Factory {
    val context = LocalContext.current
    val app = context.applicationContext as JopesApp
    return remember(app) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AppViewModel(
                    app.container.api,
                    app.container.sessionStore,
                    app.container.subscriptionParser,
                    app.container.settingsStore,
                    app.container.speedTester,
                    app.container.deviceIdentity,
                    app.container.updateManager,
                ) as T
        }
    }
}
