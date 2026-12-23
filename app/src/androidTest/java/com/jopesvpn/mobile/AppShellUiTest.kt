package com.jopesvpn.mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jopesvpn.mobile.ui.AppShell
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.SpeedUiState
import com.jopesvpn.mobile.ui.theme.JopesTheme
import com.jopesvpn.network.MobileWire
import com.jopesvpn.network.SpeedResult
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.SubscriptionParser
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnState
import kotlinx.serialization.json.JsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val servers: List<ServerProfile> = SubscriptionParser().parse(
        listOf(
            "vless://11111111-2222-3333-4444-555555555555@203.0.113.10:2443?encryption=none&flow=xtls-rprx-vision&type=tcp&security=reality&sni=example.com&fp=chrome&pbk=rK&sid=19#%F0%9F%87%B8%F0%9F%87%AA%20%D0%A8%D0%B2%D0%B5%D1%86%D0%B8%D1%8F%20%C2%B7%20VLESS%20Reality",
            "hysteria2://11111111-2222-3333-4444-555555555555@198.51.100.20:4443/?obfs=salamander&obfs-password=secret&sni=sub.example.test#%F0%9F%87%B7%F0%9F%87%BA%20%D0%A0%D0%BE%D1%81%D1%81%D0%B8%D1%8F%20%C2%B7%20Hysteria%202",
        ).joinToString("\n").let { java.util.Base64.getEncoder().encodeToString(it.toByteArray()) }
    )

    private fun state(vpnActive: Boolean = false): AppUiState = AppUiState(
        loggedIn = true,
        servers = servers,
        selectedServer = 0,
        subscription = MobileWire.SubscriptionDto(
            title = "PREMIUM · безлимит",
            status = "ACTIVE",
            usedBytes = 512L * 1024 * 1024,
            limitBytes = 10L * 1024 * 1024 * 1024,
            expiresAt = "2027-01-05T00:00:00+00:00",
            purchasablePlans = listOf("unlimited-7"),
            botUrl = "https://t.me/JopesVPNBot",
        ),
        plans = listOf(
            MobileWire.PlanDto(
                code = "unlimited-7",
                title = "PREMIUM · безлимит",
                terms = listOf(
                    MobileWire.PlanTermDto(days = 30, rub = 29900, stars = 199),
                ),
            )
        ),
        speed = SpeedUiState(result = SpeedResult(pingMs = 42, downloadMbps = 42.5, uploadMbps = 18.2)),
    )

    private fun setShell(initial: AppUiState, vpn: VpnState = VpnState()) {
        compose.setContent {
            var current by remember { mutableStateOf(initial) }
            JopesTheme {
                Box(Modifier.fillMaxSize()) {
                    AppShell(
                        state = current,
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
                    )
                }
            }
        }
    }

    @Test
    fun homeShowsTimerAndSubscriptionPill() {
        setShell(state())
        compose.onNodeWithText("00:00:00").assertIsDisplayed()
        compose.onNodeWithText("Не защищено").assertIsDisplayed()
        compose.onNodeWithText("PRO").assertIsDisplayed()
    }

    @Test
    fun subscriptionPillOpensSubscriptionScreen() {
        setShell(state())
        compose.onNodeWithText("PRO").performClick()
        compose.onNodeWithText("Активна").assertIsDisplayed()
        compose.onNodeWithText("Ключ подписки").assertIsDisplayed()
    }

    @Test
    fun allFourTabsAreReachable() {
        setShell(state())
        compose.onNodeWithContentDescription("Серверы").performClick()
        compose.onNodeWithText("Серверы").assertIsDisplayed()
        compose.onNodeWithContentDescription("Скорость").performClick()
        compose.onNodeWithText("Готов к замеру").assertIsDisplayed()
        compose.onNodeWithContentDescription("Настройки").performClick()
        compose.onNodeWithText("Подключение").assertIsDisplayed()
        compose.onNodeWithText("Приложение").assertIsDisplayed()
        compose.onNodeWithContentDescription("Главная").performClick()
        compose.onNodeWithText("Текущий сервер").assertIsDisplayed()
    }

    @Test
    fun serversScreenFiltersAndShowsProtocols() {
        setShell(state())
        compose.onNodeWithContentDescription("Серверы").performClick()
        compose.onNodeWithTag("filter:Швеция").performClick()
        compose.onNodeWithText("VLESS + REALITY", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("filter:Россия").performClick()
        compose.onNodeWithText("Hysteria2", substring = true).assertIsDisplayed()
    }

    @Test
    fun speedScreenShowsResult() {
        setShell(state())
        compose.onNodeWithContentDescription("Серверы").performClick()
        compose.onNodeWithContentDescription("Тест скорости").performClick()
        compose.onNodeWithText("Начать замер").assertIsDisplayed()
    }

    @Test
    fun expiredSubscriptionIsCommunicated() {
        setShell(state().copy(subscription = state().subscription?.copy(status = "EXPIRED")))
        compose.onNodeWithContentDescription("Тариф").performClick()
        compose.onNodeWithText("Истекла").assertIsDisplayed()
    }
}
