package com.jopesvpn.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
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
import com.jopesvpn.mobile.ui.formatFileSize
import com.jopesvpn.mobile.ui.parseUpdateReport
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
    onPickFastest: () -> Int?,
    onSetSplitMode: (SplitTunnelMode) -> Unit,
    onSetSplitPackages: (Set<String>) -> Unit,
    onReconnect: () -> Unit,
    onSetCustomDns: (String) -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onMeasureSpeed: () -> Unit,
    onMeasurePings: () -> Unit,
    onPingMonitoring: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismissUpdate: () -> Unit,
    onLogout: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Home) }
    val overlayGranted = rememberOverlayGranted()
    val glass = rememberGlassState()
    val matte = rememberGlassState(blur = false)
    val lifecycleOwner = LocalLifecycleOwner.current

    LifecycleResumeEffect(lifecycleOwner, Unit) {
        onPingMonitoring(true)
        onPauseOrDispose { onPingMonitoring(false) }
    }

    val navController = rememberNavController()
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val activeTab = when {
        currentRoute?.startsWith("servers") == true -> AppTab.Servers
        currentRoute?.startsWith("speed") == true -> AppTab.Speed
        currentRoute?.startsWith("settings") == true -> AppTab.Settings
        else -> AppTab.Home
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
            NavHost(
                navController = navController,
                startDestination = "home",
                enterTransition = {
                    fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 16 }
                },
                exitTransition = {
                    fadeOut(tween(120)) + slideOutHorizontally(tween(160)) { -it / 16 }
                },
                popEnterTransition = {
                    fadeIn(tween(180)) + slideInHorizontally(tween(200)) { -it / 16 }
                },
                popExitTransition = {
                    fadeOut(tween(120)) + slideOutHorizontally(tween(160)) { it / 16 }
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                composable("home") {
                    HomeScreen(
                        state = state,
                        vpnState = vpnState,
                        glass = matte,
                        onConnect = onConnect,
                        onDisconnect = onDisconnect,
                        onRequestOverlay = onRequestOverlay,
                        onSelectServer = onSelectServer,
                        onOpenSubscription = { navController.navigate("subscription") },
                        onOpenServers = { navigateSingleTop(navController, "servers") },
                        onOpenSpeed = { navigateSingleTop(navController, "speed") },
                        onOpenSplitTunnel = { navController.navigate("split") },
                        onReconnect = onReconnect,
                        onRefresh = onRefresh,
                        onRefreshPings = onMeasurePings,
                    )
                }
                composable("servers") {
                    ServersScreen(
                        state = state,
                        glass = matte,
                        onSelect = { index ->
                            onSelectServer(index)
                            navController.navigate("home") {
                                popUpTo("home") { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onPickFastest = {
                            if (onPickFastest() != null) {
                                navController.navigate("home") {
                                    popUpTo("home") { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        onRefreshPings = onMeasurePings,
                        onRefresh = onRefresh,
                    )
                }
                composable("speed") {
                    SpeedScreen(state = state, onStart = onMeasureSpeed)
                }
                composable("settings") {
                    SettingsScreen(
                        state = state,
                        vpnState = vpnState,
                        glass = matte,
                        onOpenSubscription = { navController.navigate("subscription") },
                        onOpenSplitTunnel = { navController.navigate("split") },
                        onSetCustomDns = onSetCustomDns,
                        onSetAutoRefresh = onSetAutoRefresh,
                        onCheckUpdate = onCheckUpdate,
                        onLogout = onLogout,
                    )
                }
                composable("subscription") {
                    SubscriptionScreen(
                        state = state,
                        glass = matte,
                        onBack = { navController.popBackStack() },
                        onRefresh = onRefresh,
                    )
                }
                composable("split") {
                    SplitTunnelScreen(
                        state = state,
                        vpnState = vpnState,
                        glass = matte,
                        onBack = { navController.popBackStack() },
                        onSetMode = onSetSplitMode,
                        onSetPackages = onSetSplitPackages,
                        onReconnect = onReconnect,
                    )
                }
            }
        }

        if (currentRoute in tabRoutes) {
            BottomNav(
                selected = activeTab,
                onSelect = { target ->
                    val route = tabRoute(target)
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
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

        if (!overlayGranted && currentRoute == "home") {
            OverlayPermissionBanner(
                onRequest = onRequestOverlay,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 88.dp),
            )
        }
    }
}

private val tabRoutes = setOf("home", "servers", "speed", "settings")

private fun tabRoute(tab: AppTab): String = when (tab) {
    AppTab.Home -> "home"
    AppTab.Servers -> "servers"
    AppTab.Speed -> "speed"
    AppTab.Settings -> "settings"
}

private fun navigateSingleTop(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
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
    val report = remember(update.notes) { parseUpdateReport(update.notes) }
    val scroll = rememberScrollState()
    androidx.compose.ui.window.Dialog(onDismissRequest = { if (!update.mandatory) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(JopesColors.Surface)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(JopesColors.SurfaceRaised.copy(alpha = 0.55f))
                    .padding(horizontal = 22.dp, vertical = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(JopesColors.ButtonGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (update.mandatory) "Обязательное обновление" else "Доступно обновление",
                            style = MaterialTheme.typography.labelMedium,
                            color = JopesColors.AccentStart,
                        )
                        Text(
                            text = "Jopes VPN ${update.versionName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = JopesColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (update.mandatory) {
                        Text(
                            text = "ВАЖНО",
                            style = MaterialTheme.typography.labelSmall,
                            color = JopesColors.AccentInk,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(JopesColors.AccentGradient)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReportChip(label = "Версия", value = update.versionName)
                    report.date?.let { ReportChip(label = "Дата", value = it) }
                    report.sizeBytes?.let { ReportChip(label = "Размер", value = formatFileSize(it)) }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(JopesColors.Outline)
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(scroll)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                if (report.sections.isEmpty()) {
                    Text(
                        text = "Исправления и улучшения стабильности.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JopesColors.TextSecondary,
                    )
                } else {
                    report.sections.forEachIndexed { index, section ->
                        if (index > 0) Spacer(Modifier.height(18.dp))
                        Text(
                            text = section.title.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = JopesColors.AccentStart,
                        )
                        Spacer(Modifier.height(8.dp))
                        section.bullets.forEach { bullet ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(JopesColors.AccentStart.copy(alpha = 0.85f))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JopesColors.TextPrimary.copy(alpha = 0.92f),
                                )
                            }
                        }
                    }
                }
                state.updateError?.let { error ->
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = JopesColors.Error,
                    )
                }
                if (state.updateNeedsPermission) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Разреши установку из этого источника и вернись в приложение.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JopesColors.TextSecondary,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(JopesColors.Outline)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                UpdateActionButton(
                    state = state,
                    onDownload = onDownload,
                    onInstall = onInstall,
                    onRequestPermission = onRequestPermission,
                )
                if (!update.mandatory) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Позже",
                        style = MaterialTheme.typography.labelLarge,
                        color = JopesColors.TextSecondary,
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
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = JopesColors.TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = JopesColors.TextPrimary,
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
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(JopesColors.SurfaceRaised),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceAtLeast(0.02f))
                            .height(56.dp)
                            .background(JopesColors.AccentGradient)
                    )
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "$percent%",
                            style = TabularNumbers.merge(
                                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            ),
                            color = if (progress > 0.55f) JopesColors.AccentInk else JopesColors.TextPrimary,
                        )
                    }
                }
            }
            UpdateAction.Install -> UpdateActionSurface(
                text = "Установить",
                primary = true,
                onClick = onInstall,
            )
            UpdateAction.Permission -> UpdateActionSurface(
                text = "Разрешить установку",
                primary = true,
                onClick = onRequestPermission,
            )
            UpdateAction.Download -> UpdateActionSurface(
                text = "Обновить",
                primary = true,
                onClick = onDownload,
            )
        }
    }
}

@Composable
private fun UpdateActionSurface(text: String, primary: Boolean, onClick: () -> Unit) {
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
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (primary) JopesColors.ButtonGradient
                else SolidColor(JopesColors.SurfaceRaised)
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (primary) Color.White else JopesColors.TextPrimary,
                fontWeight = FontWeight.Bold,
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
