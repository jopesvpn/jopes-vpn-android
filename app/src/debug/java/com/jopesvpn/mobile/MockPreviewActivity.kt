package com.jopesvpn.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.jopesvpn.mobile.ui.AppShell
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.formatMbps
import com.jopesvpn.mobile.ui.theme.JopesTheme
import com.jopesvpn.network.AppPreferences
import com.jopesvpn.network.MobileWire
import com.jopesvpn.network.ThemeMode
import com.jopesvpn.vpn.VpnPhase
import com.jopesvpn.vpn.VpnState
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.SubscriptionParser
import java.util.Base64

class MockPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val phase = intent.getStringExtra("phase") ?: "connected"
        val tab = intent.getStringExtra("tab") ?: "home"
        val theme = intent.getStringExtra("theme") ?: "dark"
        val overlay = intent.getStringExtra("overlay") ?: ""
        setContent {
            val themeMode = when (theme) {
                "amoled" -> ThemeMode.AMOLED
                "light" -> ThemeMode.LIGHT
                else -> ThemeMode.DARK
            }
            JopesTheme(themeMode = themeMode) {
                MockRoot(phase, tab, overlay)
            }
        }
    }

    @Composable
    private fun MockRoot(phaseName: String, tabName: String, overlay: String) {
        val parser = SubscriptionParser()
        val payload = Base64.getEncoder().encodeToString(
            listOf(
                "vless://11111111-2222-3333-4444-555555555555@203.0.113.10:2443?encryption=none&flow=xtls-rprx-vision&type=tcp&security=reality&sni=example.com&fp=chrome&pbk=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA&sid=0123456789abcdef#%F0%9F%87%B8%F0%9F%87%AA%20%D0%A8%D0%B2%D0%B5%D1%86%D0%B8%D1%8F%20%C2%B7%20VLESS%20Reality",
                "vless://11111111-2222-3333-4444-555555555555@203.0.113.10:2444?encryption=none&type=xhttp&path=%2Fc&host=example.com&mode=auto&security=tls&sni=example.com#%F0%9F%87%B8%F0%9F%87%AA%20%D0%A8%D0%B2%D0%B5%D1%86%D0%B8%D1%8F%20%C2%B7%20XHTTP",
                "hysteria2://11111111-2222-3333-4444-555555555555@203.0.113.10:4443/?obfs=salamander&obfs-password=secret&sni=example.com#%F0%9F%87%B7%F0%9F%87%BA%20%D0%A0%D0%BE%D1%81%D1%81%D0%B8%D1%8F%20%C2%B7%20Hysteria2",
                "hysteria2://11111111-2222-3333-4444-555555555555@203.0.113.11:4444/?obfs=salamander&obfs-password=secret&sni=example.com#%F0%9F%87%B7%F0%9F%87%BA%20%D0%A0%D0%BE%D1%81%D1%81%D0%B8%D1%8F%20%C2%B7%20Hysteria2%2F2",
                "trojan://password@203.0.113.10:10443?type=tcp&security=tls&sni=example.com#%F0%9F%87%B7%F0%9F%87%BA%20%D0%A0%D0%BE%D1%81%D1%81%D0%B8%D1%8F%20%C2%B7%20Trojan",
            ).joinToString("\n").toByteArray()
        )
        val servers: List<ServerProfile> = parser.parse(payload)
        val phase = when (phaseName) {
            "disconnected" -> VpnPhase.DISCONNECTED
            "connecting" -> VpnPhase.CONNECTING
            "error" -> VpnPhase.ERROR
            else -> VpnPhase.CONNECTED
        }
        val vpn = VpnState(
            phase = phase,
            active = phase == VpnPhase.CONNECTED,
            serverName = if (phase == VpnPhase.CONNECTED || phase == VpnPhase.CONNECTING) servers[0].name else null,
            error = if (phase == VpnPhase.ERROR) "Таймаут соединения" else null,
            downMbps = 97.8,
            upMbps = 30.3,
            downBytes = 12_500_000,
            upBytes = 1_900_000,
            connectedAt = System.currentTimeMillis() - 873_000L,
            alwaysOn = true,
            lockdown = true,
            splitMode = "EXCLUDE_SELECTED",
            splitPackages = setOf("org.telegram.messenger", "com.vkontakte.android"),
        )
        val prefs = AppPreferences(autoRefresh = true, lanBypass = true, splitMode = com.jopesvpn.network.SplitTunnelMode.EXCLUDE_SELECTED, splitPackages = setOf("org.telegram.messenger", "com.vkontakte.android"))
        val state = AppUiState(
            loggedIn = true,
            servers = servers,
            selectedServer = 0,
            telegramId = 123456,
            username = "tester",
            displayName = "Иван Петров",
            preferences = prefs,
            pings = mapOf(servers[0].name to 85, servers[1].name to 120, servers[2].name to 210, servers[3].name to 140, servers[4].name to 95),
            pingSamples = mapOf(servers[0].name to listOf(90, 85, 88, 80, 95, 84, 86, 82)),
            subscription = MobileWire.SubscriptionDto(
                title = "PREMIUM · безлимит",
                status = "ACTIVE",
                usedBytes = 3_500_000_000,
                limitBytes = 100_000_000_000,
                expiresAt = "2027-05-15T00:00:00+00:00",
                deviceLimit = 3,
                purchasablePlans = listOf("unlimited-7"),
                botUrl = "https://t.me/JopesVPNBot",
                url = "https://sub.example.test/token",
            ),
            plans = listOf(MobileWire.PlanDto(code = "unlimited-7", title = "PREMIUM · безлимит", description = "1 устройство", terms = listOf(MobileWire.PlanTermDto(days = 30, rub = 29900)))),
        )
        AppShell(
            state = state,
            vpnState = vpn,
            onConnect = {},
            onDisconnect = {},
            onRefresh = {},
            onSelectServer = {},
            onSetSplitMode = {},
            onSetSplitPackages = {},
            onReconnect = {},
            onSetCustomDns = { _, _ -> },
            onSetAutoRefresh = {},
            onSetRefreshInterval = {},
            onSetTheme = {},
            onSetLanguage = {},
            onSetAdBlock = {},
            onSetLanBypass = {},
            onSetIpv6Protection = {},
            onSetAutoConnectOnBoot = {},
            onSetNotificationSpeed = {},
            onSetAppIcon = {},
            onToggleFavorite = {},
            onToggleShowIp = {},
            onOpenSupport = {},
            onRequestMeasure = {},
            onConfirmMeasure = {},
            onDismissMeasure = {},
            onRequestMeasureAll = {},
            onConfirmMeasureAll = {},
            onCancelMeasure = {},
            onMeasurePings = {},
            onPickFastest = {},
            onPingMonitoring = {},
            onCheckUpdate = {},
            onDownloadUpdate = {},
            onInstallUpdate = {},
            onRequestInstallPermission = {},
            onDismissUpdate = {},
            onLogout = {},
            initialTab = tabName,
            initialOverlay = overlay,
        )
    }
}
