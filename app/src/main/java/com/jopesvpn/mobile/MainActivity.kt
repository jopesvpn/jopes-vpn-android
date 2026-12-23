package com.jopesvpn.mobile

import android.app.Activity
import android.content.Intent
import android.net.VpnService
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jopesvpn.mobile.SubscriptionRefreshWorker
import com.jopesvpn.mobile.ui.AppShell
import com.jopesvpn.mobile.ui.AppViewModel
import com.jopesvpn.mobile.ui.LoginScreen
import com.jopesvpn.mobile.ui.theme.JopesTheme
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.network.SavedConnection
import com.jopesvpn.network.ThemeMode
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnPhase
import com.jopesvpn.vpn.VpnState
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    private var pendingOutbound: String? = null
    private var pendingName: String? = null
    private var pendingDns: String = ""
    private var pendingSplitMode: String = JopesVpnService.SPLIT_ALL
    private var pendingSplitPackages: Set<String> = emptySet()
    private var pendingAdBlock: Boolean = false
    private var pendingLanBypass: Boolean = true
    private var pendingIpv6: Boolean = true
    private var deepLinkKey by mutableStateOf<String?>(null)

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val outbound = pendingOutbound
        val name = pendingName
        val dns = pendingDns
        val splitMode = pendingSplitMode
        val splitPackages = pendingSplitPackages
        val adBlock = pendingAdBlock
        val lanBypass = pendingLanBypass
        val ipv6 = pendingIpv6
        pendingOutbound = null
        pendingName = null
        pendingDns = ""
        pendingSplitMode = JopesVpnService.SPLIT_ALL
        pendingSplitPackages = emptySet()
        if (result.resultCode == Activity.RESULT_OK && outbound != null) {
            startVpn(outbound, name.orEmpty(), dns, splitMode, splitPackages, adBlock, lanBypass, ipv6)
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onResume() {
        super.onResume()
        syncVpnState()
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
        handleDeepLink(intent)
        setContent {
            val app = applicationContext as JopesApp
            val prefs by app.container.settingsStore.preferences.collectAsState()
            LaunchedEffect(prefs.autoRefresh, prefs.refreshIntervalHours) {
                SubscriptionRefreshWorker.schedule(
                    applicationContext,
                    prefs.autoRefresh,
                    prefs.refreshIntervalHours,
                )
            }
            JopesTheme(themeMode = prefs.theme) {
                JopesRoot(
                    onConnect = ::requestConnect,
                    deepLinkKey = deepLinkKey,
                    onDeepLinkConsumed = { deepLinkKey = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "jopesvpn" || data.host != "login") return
        val key = data.getQueryParameter("key")?.trim().orEmpty()
        if (key.matches(Regex("^[a-f0-9]{32}\\.[A-Za-z0-9_-]{43}$"))) {
            deepLinkKey = key
        }
    }

    private fun syncVpnState() {
        val systemVpn = JopesVpnService.syncSystemVpn(this)
        val state = JopesVpnService.state.value
        if (systemVpn && state.phase == VpnPhase.DISCONNECTED) {
            JopesVpnService.markExternalActive()
        }
    }

    private fun applyHighestRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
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
        adBlock: Boolean,
        lanBypass: Boolean,
        ipv6: Boolean,
    ) {
        val consent = VpnService.prepare(this)
        if (consent != null) {
            pendingOutbound = outbound
            pendingName = name
            pendingDns = dns
            pendingSplitMode = splitMode
            pendingSplitPackages = splitPackages
            pendingAdBlock = adBlock
            pendingLanBypass = lanBypass
            pendingIpv6 = ipv6
            vpnPermission.launch(consent)
        } else {
            startVpn(outbound, name, dns, splitMode, splitPackages, adBlock, lanBypass, ipv6)
        }
    }

    private fun startVpn(
        outbound: String,
        name: String,
        dns: String = "",
        splitMode: String = JopesVpnService.SPLIT_ALL,
        splitPackages: Set<String> = emptySet(),
        adBlock: Boolean = false,
        lanBypass: Boolean = true,
        ipv6: Boolean = true,
    ) {
        ConnectionStore(this).save(SavedConnection(outbound, name, dns, splitMode, splitPackages))
        JopesVpnService.start(this, outbound, name, dns, splitMode, splitPackages, adBlock, lanBypass, ipv6)
    }
}

@Composable
private fun JopesRoot(
    onConnect: (String, String, String, String, Set<String>, Boolean, Boolean, Boolean) -> Unit,
    deepLinkKey: String?,
    onDeepLinkConsumed: () -> Unit,
    viewModel: AppViewModel = viewModel(factory = viewModelFactory()),
) {
    val state by viewModel.state.collectAsState()
    val vpnState by JopesVpnService.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state.loggedIn) {
        if (state.loggedIn) viewModel.loadAvatar(context)
    }

    LaunchedEffect(vpnState.active, vpnState.serverName, vpnState.phase) {
        viewModel.markConnected(if (vpnState.phase == VpnPhase.CONNECTED) vpnState.serverName ?: "" else null)
        JopesTileService.requestUpdate(context)
    }

    if (state.loggedIn) {
        AppShell(
            state = state,
            vpnState = vpnState,
            onConnect = {
                val server = state.servers.getOrNull(state.selectedServer) ?: return@AppShell
                val prefs = state.preferences
                onConnect(
                    Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), server.outbound),
                    server.name,
                    prefs.customDns,
                    prefs.splitMode.name,
                    prefs.splitPackages,
                    prefs.adBlock,
                    prefs.lanBypass,
                    prefs.ipv6Protection,
                )
            },
            onReconnect = {
                val server = state.servers.getOrNull(state.selectedServer) ?: return@AppShell
                val prefs = state.preferences
                JopesVpnService.stop(context)
                onConnect(
                    Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), server.outbound),
                    server.name,
                    prefs.customDns,
                    prefs.splitMode.name,
                    prefs.splitPackages,
                    prefs.adBlock,
                    prefs.lanBypass,
                    prefs.ipv6Protection,
                )
            },
            onDisconnect = { JopesVpnService.stop(context) },
            onRefresh = viewModel::refresh,
            onSelectServer = viewModel::selectServer,
            onSetSplitMode = viewModel::setSplitMode,
            onSetSplitPackages = viewModel::setSplitPackages,
            onSetCustomDns = viewModel::setCustomDns,
            onSetAutoRefresh = viewModel::setAutoRefresh,
            onSetRefreshInterval = viewModel::setRefreshInterval,
            onSetTheme = viewModel::setTheme,
            onSetLanguage = viewModel::setLanguage,
            onSetAdBlock = viewModel::setAdBlock,
            onSetLanBypass = viewModel::setLanBypass,
            onSetIpv6Protection = viewModel::setIpv6Protection,
            onSetAutoConnectOnBoot = viewModel::setAutoConnectOnBoot,
            onSetNotificationSpeed = viewModel::setNotificationSpeed,
            onSetAppIcon = viewModel::setAppIcon,
            onToggleFavorite = viewModel::toggleFavorite,
            onToggleShowIp = { viewModel.setShowIp(!state.preferences.showIp) },
            onOpenSupport = {
                val url = state.botUrl ?: "https://t.me/JopesVPNBot?start=cabinet"
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                }
            },
            onRequestMeasure = viewModel::requestMeasure,
            onConfirmMeasure = { viewModel.confirmPendingMeasure(it) },
            onDismissMeasure = viewModel::dismissPendingMeasure,
            onRequestMeasureAll = viewModel::requestMeasureAll,
            onConfirmMeasureAll = { viewModel.confirmMeasureAll(it) },
            onCancelMeasure = viewModel::cancelMeasure,
            onMeasurePings = viewModel::measurePings,
            onPickFastest = { viewModel.pickFastestServer() },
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
            initialKey = deepLinkKey,
            onInitialKeyConsumed = onDeepLinkConsumed,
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
                    app.container.connectionStore,
                ) as T
        }
    }
}
