package com.jopesvpn.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jopesvpn.mobile.ui.components.AppTab
import com.jopesvpn.mobile.ui.components.BottomNav
import com.jopesvpn.mobile.ui.screens.HomeScreen
import com.jopesvpn.mobile.ui.screens.ServersScreen
import com.jopesvpn.mobile.ui.screens.SettingsScreen
import com.jopesvpn.mobile.ui.screens.SpeedScreen
import com.jopesvpn.mobile.ui.screens.SplitTunnelScreen
import com.jopesvpn.mobile.ui.screens.SubscriptionScreen
import com.jopesvpn.network.SplitTunnelMode
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.rememberGlassState
import com.jopesvpn.vpn.JopesVpnService
import dev.chrisbanes.haze.hazeSource

@Composable
fun AppShell(
    state: AppUiState,
    vpnState: JopesVpnService.VpnState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRefresh: () -> Unit,
    onSelectServer: (Int) -> Unit,
    onSetSplitMode: (SplitTunnelMode) -> Unit,
    onSetSplitPackages: (Set<String>) -> Unit,
    onReconnect: () -> Unit,
    onSetCustomDns: (String) -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onMeasureSpeed: () -> Unit,
    onMeasurePings: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismissUpdate: () -> Unit,
    onLogout: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var showSubscription by rememberSaveable { mutableStateOf(false) }
    var showSplitTunnel by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showSubscription) { showSubscription = false }
    BackHandler(enabled = showSplitTunnel) { showSplitTunnel = false }
    val context = androidx.compose.ui.platform.LocalContext.current
    val overlayGranted = rememberOverlayGranted()
    val glass = rememberGlassState()
    val matte = rememberGlassState(blur = false)

    LaunchedEffect(state.servers) {
        if (state.servers.isNotEmpty()) onMeasurePings()
    }

    Box(modifier = Modifier.fillMaxSize().background(JopesColors.Background)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(glass.haze)
        ) {
            if (showSubscription) {
                SubscriptionScreen(
                    state = state,
                    glass = matte,
                    onBack = { showSubscription = false },
                    onRefresh = onRefresh,
                )
            } else if (showSplitTunnel) {
                SplitTunnelScreen(
                    state = state,
                    vpnState = vpnState,
                    glass = matte,
                    onBack = { showSplitTunnel = false },
                    onSetMode = onSetSplitMode,
                    onSetPackages = onSetSplitPackages,
                    onReconnect = onReconnect,
                )
            } else {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.98f))
                            .togetherWith(fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.99f))
                    },
                    label = "tab",
                ) { current ->
                    when (current) {
                        AppTab.Home -> HomeScreen(
                            state = state,
                            vpnState = vpnState,
                            glass = matte,
                            onConnect = onConnect,
                            onDisconnect = onDisconnect,
                            onRequestOverlay = onRequestOverlay,
                            onSelectServer = onSelectServer,
                            onOpenSubscription = { showSubscription = true },
                            onRefresh = onRefresh,
                        )
                        AppTab.Servers -> ServersScreen(
                            state = state,
                            glass = matte,
                            onSelect = { index ->
                                onSelectServer(index)
                                tab = AppTab.Home
                            },
                            onRefresh = onRefresh,
                        )
                        AppTab.Speed -> SpeedScreen(
                            state = state,
                            onStart = onMeasureSpeed,
                        )
                        AppTab.Settings -> SettingsScreen(
                            state = state,
                            glass = matte,
                            onOpenSubscription = { showSubscription = true },
                            onOpenSplitTunnel = { showSplitTunnel = true },
                            onSetCustomDns = onSetCustomDns,
                            onSetAutoRefresh = onSetAutoRefresh,
                            onCheckUpdate = onCheckUpdate,
                            onLogout = onLogout,
                        )
                    }
                }
            }
        }

        if (!showSubscription && !showSplitTunnel) {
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

        if (!overlayGranted && tab == AppTab.Home && !showSubscription && !showSplitTunnel) {
            OverlayPermissionBanner(
                onRequest = onRequestOverlay,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 88.dp),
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
    val update = state.pendingUpdate ?: return
    if (state.updateDismissed && !update.mandatory) return
    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!update.mandatory) onDismiss() }) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .background(com.jopesvpn.mobile.ui.theme.JopesColors.Surface)
                .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f), androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .padding(20.dp),
        ) {
            androidx.compose.material3.Text(
                text = if (update.mandatory) "Нужно обновление" else "Доступно обновление",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                color = com.jopesvpn.mobile.ui.theme.JopesColors.TextPrimary,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
            androidx.compose.material3.Text(
                text = "Версия ${update.versionName}",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = com.jopesvpn.mobile.ui.theme.JopesColors.AccentStart,
            )
            val notes = formatUpdateNotes(update.notes)
            if (notes.isNotBlank()) {
                androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                androidx.compose.material3.Text(
                    text = notes,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = com.jopesvpn.mobile.ui.theme.JopesColors.TextSecondary,
                    maxLines = 8,
                )
            }
            val error = state.updateError
            if (error != null) {
                androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                androidx.compose.material3.Text(
                    text = error,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = com.jopesvpn.mobile.ui.theme.JopesColors.Error,
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
            when {
                state.updateNeedsPermission -> {
                    androidx.compose.material3.Text(
                        text = "Разреши установку из этого источника и вернись в приложение.",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = com.jopesvpn.mobile.ui.theme.JopesColors.TextSecondary,
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                    UpdateDialogButton("Разрешить установку", primary = true, onClick = onRequestPermission)
                }
                state.updateReadyFile != null -> {
                    UpdateDialogButton("Установить", primary = true, onClick = onInstall)
                }
                state.updateDownloading -> {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { state.updateProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = com.jopesvpn.mobile.ui.theme.JopesColors.AccentStart,
                        trackColor = com.jopesvpn.mobile.ui.theme.JopesColors.SurfaceRaised,
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.Text(
                        text = "Скачивание… ${(state.updateProgress * 100).toInt()}%",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = com.jopesvpn.mobile.ui.theme.JopesColors.TextSecondary,
                    )
                }
                else -> {
                    UpdateDialogButton("Обновить", primary = true, onClick = onDownload)
                }
            }
            if (!update.mandatory) {
                androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                UpdateDialogButton("Позже", primary = false, onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun UpdateDialogButton(text: String, primary: Boolean, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(
                if (primary) com.jopesvpn.mobile.ui.theme.JopesColors.ButtonGradient
                else androidx.compose.ui.graphics.SolidColor(com.jopesvpn.mobile.ui.theme.JopesColors.SurfaceRaised)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge.copy(
                color = if (primary) androidx.compose.ui.graphics.Color.White
                else com.jopesvpn.mobile.ui.theme.JopesColors.TextPrimary,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            ),
        )
    }
}

@Composable
private fun rememberOverlayGranted(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    var granted by remember { mutableStateOf(canDrawOverlays(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return granted
}

private fun canDrawOverlays(context: android.content.Context): Boolean =
    android.provider.Settings.canDrawOverlays(context)

@Composable
private fun OverlayPermissionBanner(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .background(com.jopesvpn.mobile.ui.theme.JopesColors.SurfaceRaised)
            .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f), androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            androidx.compose.material3.Text(
                text = "Разрешить поверх окон",
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                color = com.jopesvpn.mobile.ui.theme.JopesColors.TextPrimary,
            )
            androidx.compose.material3.Text(
                text = "Стабильная работа VPN в фоне",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = com.jopesvpn.mobile.ui.theme.JopesColors.TextSecondary,
            )
        }
        androidx.compose.material3.Text(
            text = "Разрешить",
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = com.jopesvpn.mobile.ui.theme.JopesColors.AccentStart,
            modifier = Modifier
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .clickable(onClick = onRequest)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
