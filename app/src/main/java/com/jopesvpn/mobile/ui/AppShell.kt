package com.jopesvpn.mobile.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.jopesvpn.mobile.ui.components.AppTab
import com.jopesvpn.mobile.ui.components.BottomNav
import com.jopesvpn.mobile.ui.screens.HomeScreen
import com.jopesvpn.mobile.ui.screens.ServersScreen
import com.jopesvpn.mobile.ui.screens.SettingsScreen
import com.jopesvpn.mobile.ui.screens.SpeedScreen
import com.jopesvpn.mobile.ui.screens.SplitTunnelScreen
import com.jopesvpn.mobile.ui.screens.SubscriptionScreen
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.mobile.ui.theme.rememberGlassState
import com.jopesvpn.network.AppIconMode
import com.jopesvpn.network.AppLanguage
import com.jopesvpn.network.DnsPreset
import com.jopesvpn.network.SplitTunnelMode
import com.jopesvpn.network.ThemeMode
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnState
import dev.chrisbanes.haze.hazeSource

@Composable
fun AppShell(
    state: AppUiState,
    vpnState: VpnState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onSelectServer: (Int) -> Unit,
    onSetSplitMode: (SplitTunnelMode) -> Unit,
    onSetSplitPackages: (Set<String>) -> Unit,
    onReconnect: () -> Unit,
    onSetCustomDns: (String, DnsPreset) -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onSetRefreshInterval: (Int) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetAdBlock: (Boolean) -> Unit,
    onSetLanBypass: (Boolean) -> Unit,
    onSetIpv6Protection: (Boolean) -> Unit,
    onSetAutoConnectOnBoot: (Boolean) -> Unit,
    onSetNotificationSpeed: (Boolean) -> Unit,
    onSetAppIcon: (AppIconMode) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleShowIp: () -> Unit,
    onRequestMeasure: (Int) -> Unit,
    onConfirmMeasure: (() -> Unit) -> Unit,
    onDismissMeasure: () -> Unit,
    onRequestMeasureAll: () -> Unit,
    onConfirmMeasureAll: (() -> Unit) -> Unit,
    onCancelMeasure: () -> Unit,
    onMeasurePings: () -> Unit,
    onPickFastest: () -> Unit,
    onPingMonitoring: (Boolean) -> Unit,
    onOpenSupport: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismissUpdate: () -> Unit,
    onLogout: () -> Unit,
    initialTab: String = "home",
    initialOverlay: String = "",
) {
    var tab by rememberSaveable {
        mutableStateOf(
            when (initialTab) {
                "servers" -> AppTab.Servers
                "plan" -> AppTab.Plan
                "settings" -> AppTab.Settings
                else -> AppTab.Home
            }
        )
    }
    var showSplitTunnel by rememberSaveable { mutableStateOf(initialOverlay == "split") }
    var showSpeed by rememberSaveable { mutableStateOf(initialOverlay == "speed") }
    BackHandler(enabled = showSplitTunnel) { showSplitTunnel = false }
    BackHandler(enabled = showSpeed) { showSpeed = false }
    val glass = rememberGlassState(blur = true)
    val matte = rememberGlassState(blur = false)

    LifecycleResumeEffect(Unit) {
        onPingMonitoring(true)
        onPauseOrDispose { onPingMonitoring(false) }
    }

    LaunchedEffect(state.servers) {
        if (state.servers.isNotEmpty()) onMeasurePings()
    }

    Box(modifier = Modifier.fillMaxSize().background(JopesColors.Background)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(glass.haze)
        ) {
            if (showSplitTunnel) {
                SplitTunnelScreen(
                    state = state,
                    vpnState = vpnState,
                    glass = matte,
                    onBack = { showSplitTunnel = false },
                    onSetMode = onSetSplitMode,
                    onSetPackages = onSetSplitPackages,
                    onReconnect = onReconnect,
                )
            } else if (showSpeed) {
                SpeedScreen(
                    state = state,
                    onMeasure = onRequestMeasure,
                    onMeasureAll = onRequestMeasureAll,
                    onConfirmMeasure = { onConfirmMeasure(onDisconnect) },
                    onDismissMeasure = onDismissMeasure,
                    onConfirmMeasureAll = { onConfirmMeasureAll(onDisconnect) },
                    onCancel = onCancelMeasure,
                    onBack = { showSpeed = false },
                )
            } else {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(260), initialOffsetX = { it / 10 }))
                            .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(200), targetOffsetX = { -it / 14 }))
                    },
                    label = "tab",
                ) { current ->
                    when (current) {
                        AppTab.Home -> HomeScreen(
                            state = state,
                            vpnState = vpnState,
                            onConnect = onConnect,
                            onDisconnect = onDisconnect,
                            onSelectServer = onSelectServer,
                            onOpenSubscription = { tab = AppTab.Plan },
                            onOpenServers = { tab = AppTab.Servers },
                            onOpenSpeed = { showSpeed = true },
                            onOpenSplitTunnel = { showSplitTunnel = true },
                            onReconnect = onReconnect,
                            onRefresh = onRefresh,
                            onRefreshPings = onMeasurePings,
                            onToggleShowIp = onToggleShowIp,
                        )
                        AppTab.Servers -> ServersScreen(
                            state = state,
                            onSelect = { index ->
                                onSelectServer(index)
                                tab = AppTab.Home
                            },
                            onRefreshPings = onMeasurePings,
                            onRefresh = onRefresh,
                            onOpenSpeed = { showSpeed = true },
                            onPickFastest = onPickFastest,
                            onToggleFavorite = onToggleFavorite,
                        )
                        AppTab.Plan -> SubscriptionScreen(
                            state = state,
                            onRefresh = onRefresh,
                            onOpenSupport = onOpenSupport,
                        )
                        AppTab.Settings -> SettingsScreen(
                            state = state,
                            vpnState = vpnState,
                            onOpenSubscription = { tab = AppTab.Plan },
                            onOpenSplitTunnel = { showSplitTunnel = true },
                            onOpenSpeed = { showSpeed = true },
                            onSetCustomDns = onSetCustomDns,
                            onSetAutoRefresh = onSetAutoRefresh,
                            onSetRefreshInterval = onSetRefreshInterval,
                            onSetTheme = onSetTheme,
                            onSetLanguage = onSetLanguage,
                            onSetAdBlock = onSetAdBlock,
                            onSetLanBypass = onSetLanBypass,
                            onSetIpv6Protection = onSetIpv6Protection,
                            onSetAutoConnectOnBoot = onSetAutoConnectOnBoot,
                            onSetNotificationSpeed = onSetNotificationSpeed,
                            onSetAppIcon = onSetAppIcon,
                            onCheckUpdate = onCheckUpdate,
                            onLogout = onLogout,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(JopesColors.Background.copy(alpha = 0.9f), JopesColors.Background.copy(alpha = 0f))
                    )
                )
        )
        if (!showSplitTunnel && !showSpeed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(118.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(JopesColors.Background.copy(alpha = 0f), JopesColors.Background.copy(alpha = 0.95f))
                        )
                    )
            )
            BottomNav(
                selected = tab,
                onSelect = { tab = it },
                glass = glass,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        val pendingUpdate = state.pendingUpdate
        if (pendingUpdate != null && state.loggedIn) {
            UpdateDialog(
                state = state,
                onDownload = onDownloadUpdate,
                onInstall = onInstallUpdate,
                onRequestPermission = onRequestInstallPermission,
                onDismiss = onDismissUpdate,
            )
        }
    }
}

@Composable
private fun UpdateDialog(
    state: AppUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = JopesColors.palette
    val update = state.pendingUpdate ?: return
    if (state.updateDismissed && !update.mandatory) return
    val abiHint = remember {
        when {
            Build.SUPPORTED_ABIS.any { it == "arm64-v8a" } -> "arm64"
            Build.SUPPORTED_ABIS.any { it == "armeabi-v7a" } -> "armeabi"
            else -> ""
        }
    }
    val report = remember(update.notes, abiHint) { parseUpdateReport(update.notes, abiHint) }
    val scroll = rememberScrollState()
    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!update.mandatory) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface1)
                .border(1.dp, palette.border, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.brandTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = palette.brand, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (update.mandatory) "Обязательное обновление" else "Доступно обновление",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.brand,
                        )
                        Text(
                            text = "Jopes VPN ${update.versionName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReportChip(label = "Версия", value = update.versionName)
                    report.date?.let { ReportChip(label = "Дата", value = it) }
                    report.sizeBytes?.let { ReportChip(label = "Размер", value = formatFileSize(it)) }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                if (report.sections.isEmpty()) {
                    Text("Исправления и улучшения стабильности.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                } else {
                    report.sections.forEachIndexed { index, section ->
                        if (index > 0) Spacer(Modifier.height(14.dp))
                        Text(
                            text = section.title.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.brand,
                        )
                        Spacer(Modifier.height(6.dp))
                        section.bullets.forEach { bullet ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(palette.brand)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(bullet, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            }
                        }
                    }
                }
                state.updateError?.let { error ->
                    Spacer(Modifier.height(12.dp))
                    Text(error, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                }
                if (state.updateNeedsPermission) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Разреши установку из этого источника и вернись в приложение.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                UpdateActionButton(state, onDownload, onInstall, onRequestPermission)
                if (!update.mandatory) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Позже",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportChip(label: String, value: String) {
    val palette = JopesColors.palette
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface2)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)),
            color = palette.textPrimary,
            maxLines = 1,
        )
    }
}

private enum class UpdateAction { Download, Install, Permission, Progress }

@Composable
private fun UpdateActionButton(
    state: AppUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRequestPermission: () -> Unit,
) {
    val palette = JopesColors.palette
    val action = when {
        state.updateNeedsPermission -> UpdateAction.Permission
        state.updateReadyFile != null -> UpdateAction.Install
        state.updateDownloading -> UpdateAction.Progress
        else -> UpdateAction.Download
    }
    AnimatedContent(
        targetState = action,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.92f))
                .togetherWith(fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.96f))
        },
        label = "updateAction",
    ) { current ->
        when (current) {
            UpdateAction.Progress -> {
                val progress by animateFloatAsState(
                    targetValue = state.updateProgress.coerceIn(0f, 1f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                    label = "updateProgress",
                )
                val percent = (progress * 100f).toInt().coerceIn(0, 100)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface2),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceAtLeast(0.02f))
                            .height(52.dp)
                            .background(palette.brand)
                    )
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "$percent%",
                            style = TabularNumbers.merge(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)),
                            color = if (progress > 0.55f) palette.brandInk else palette.textPrimary,
                        )
                    }
                }
            }
            UpdateAction.Install -> UpdateActionSurface("Установить", onInstall)
            UpdateAction.Permission -> UpdateActionSurface("Разрешить установку", onRequestPermission)
            UpdateAction.Download -> UpdateActionSurface("Обновить", onDownload)
        }
    }
}

@Composable
private fun UpdateActionSurface(text: String, onClick: () -> Unit) {
    val palette = JopesColors.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "updateButtonScale",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.brand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(color = palette.brandInk, fontWeight = FontWeight.Bold),
        )
    }
}

