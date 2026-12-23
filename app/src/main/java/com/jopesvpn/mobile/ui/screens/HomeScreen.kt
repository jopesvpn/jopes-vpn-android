package com.jopesvpn.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.JopesLogo
import com.jopesvpn.mobile.ui.components.PingSparkline
import com.jopesvpn.mobile.ui.components.AccountAvatar
import com.jopesvpn.mobile.ui.components.PowerButton
import com.jopesvpn.mobile.ui.components.PulseDot
import com.jopesvpn.mobile.ui.components.ServerFlag
import com.jopesvpn.mobile.ui.components.pingStatusColor
import com.jopesvpn.mobile.ui.formatBytes
import com.jopesvpn.mobile.ui.formatDuration
import com.jopesvpn.mobile.ui.formatMbps
import com.jopesvpn.mobile.ui.maskIp
import com.jopesvpn.mobile.ui.sanitizeError
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.mobile.ui.theme.rememberGlassState
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import com.jopesvpn.subscription.roleBadge
import com.jopesvpn.subscription.uniqueDisplayName
import com.jopesvpn.subscription.bridgeTitle
import com.jopesvpn.subscription.isBridge
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnState
import com.jopesvpn.vpn.VpnPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun HomeScreen(
    state: AppUiState,
    vpnState: VpnState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onSelectServer: (Int) -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSplitTunnel: () -> Unit,
    onReconnect: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshPings: () -> Unit,
    onToggleShowIp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val palette = JopesColors.palette
    val glass = rememberGlassState()
    val context = LocalContext.current
    val phase = vpnState.phase
    val isConnected = phase == VpnPhase.CONNECTED
    val connecting = phase == VpnPhase.CONNECTING || phase == VpnPhase.RECONNECTING
    val error = vpnState.error ?: state.error
    val selectedIndex = state.selectedServer.coerceIn(0, (state.servers.size - 1).coerceAtLeast(0))
    val selected = state.servers.getOrNull(selectedIndex)
    val activeServer = state.servers.firstOrNull { it.name == vpnState.serverName } ?: selected
    val activePing = activeServer?.let { state.pings[it.name] }
    val activeSamples = activeServer?.let { state.pingSamples[it.name].orEmpty() }.orEmpty()
    val activeUnreachable = activeServer != null && activeServer.name in state.pingUnreachable
    val splitCount = state.preferences.splitPackages.count { it != context.packageName }
    val splitModeLabel = when (state.preferences.splitMode.name) {
        "ONLY_SELECTED" -> "Только $splitCount"
        "EXCLUDE_SELECTED" -> "Кроме $splitCount"
        else -> "Все приложения"
    }
    val reconnectNeeded = isConnected && (
        vpnState.splitMode != state.preferences.splitMode.name ||
            vpnState.splitPackages != state.preferences.splitPackages ||
            (selected != null && vpnState.serverName != null && selected.name != vpnState.serverName)
        )
    var outboundIp by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(isConnected, state.preferences.showIp) {
        outboundIp = null
        if (!isConnected || !state.preferences.showIp) return@LaunchedEffect
        while (true) {
            val ip = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = (URL("https://api.ipify.org").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                    }
                    connection.inputStream.bufferedReader().use { it.readText() }.trim()
                        .takeIf { it.matches(Regex("[0-9a-fA-F.:]{3,45}")) }
                }.getOrNull()
            }
            if (ip != null) {
                outboundIp = ip
                break
            }
            delay(5000L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind {
                val glow = when {
                    isConnected -> palette.good.copy(alpha = 0.16f)
                    phase == VpnPhase.ERROR -> palette.danger.copy(alpha = 0.13f)
                    else -> palette.brand.copy(alpha = 0.12f)
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, palette.background.copy(alpha = 0f)),
                        center = Offset(size.width / 2f, size.height * 0.34f),
                        radius = size.width * 0.95f,
                    )
                )
            }
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JopesLogo(size = 28.dp)
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Jopes VPN",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                )
            }
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .glass(glass, RoundedCornerShape(20.dp), blurRadius = 18.dp)
                    .clickable(onClick = onOpenSubscription)
                    .padding(start = 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccountAvatar(
                    name = state.displayName ?: state.username,
                    avatarUrl = state.avatarUrl,
                    size = 32.dp,
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = accountName(state),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.fillMaxWidth().height(116.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                targetState = phase,
                transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(140))) },
                label = "homeStatus",
            ) { current ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (current) {
                        VpnPhase.CONNECTED -> {
                            SessionTimerText(connectedAt = vpnState.connectedAt)
                            Spacer(Modifier.height(8.dp))
                            StatusBadge(text = "Защищено", color = palette.good)
                        }
                        VpnPhase.CONNECTING, VpnPhase.RECONNECTING -> {
                            Text(
                                text = "Подключение…",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${activeServer?.country() ?: "Сервер"} · ${activeServer?.protocolLabel() ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        VpnPhase.ERROR -> {
                            Text(
                                text = "Ошибка подключения",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.danger,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = sanitizeError(error ?: "Проверьте соединение"),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        else -> {
                            Text(
                                text = "Не защищено",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Ваш IP виден провайдеру",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp),
        ) {
            if (isConnected && activeServer != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .glass(glass, RoundedCornerShape(18.dp), blurRadius = 18.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TelemetryCell(
                            label = "↓ Приём",
                            value = formatMbps(vpnState.downMbps),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryCell(
                            label = "↑ Отдача",
                            value = formatMbps(vpnState.upMbps),
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryCell(
                            label = "Пинг",
                            value = when {
                                activeUnreachable -> "Таймаут"
                                activePing != null -> "$activePing мс"
                                else -> "—"
                            },
                            color = pingStatusColor(activePing, activeUnreachable),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (state.preferences.showIp && outboundIp != null) {
                                    "IP: ${maskIp(outboundIp!!)}"
                                } else {
                                    "IP: •••.•••.•••.•••"
                                },
                                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                                color = palette.textTertiary,
                                maxLines = 1,
                            )
                            Spacer(Modifier.size(4.dp))
                            Icon(
                                imageVector = if (state.preferences.showIp) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "Показать IP",
                                tint = palette.textTertiary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable(onClick = onToggleShowIp),
                            )
                        }
                        PingSparkline(
                            samples = activeSamples,
                            color = pingStatusColor(activePing, activeUnreachable),
                            width = 56.dp,
                            height = 18.dp,
                        )
                        Text(
                            text = "Сессия: ${formatBytes(vpnState.downBytes + vpnState.upBytes)}",
                            style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                            color = palette.textTertiary,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReadinessCell(
                        icon = Icons.Rounded.Shield,
                        title = "Kill Switch",
                        subtitle = if (vpnState.lockdown) "Lockdown" else if (vpnState.alwaysOn) "Always-on" else "Не настроен",
                        ok = vpnState.lockdown || vpnState.alwaysOn,
                        modifier = Modifier.weight(1f).clickable { openVpnSettings(context) },
                    )
                    ReadinessCell(
                        icon = Icons.Rounded.CallSplit,
                        title = "VPN",
                        subtitle = if (state.preferences.lanBypass) "LAN обход" else "Весь трафик",
                        ok = true,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenSplitTunnel),
                    )
                    ReadinessCell(
                        icon = Icons.Rounded.Dns,
                        title = "DNS",
                        subtitle = if (state.preferences.customDns.isBlank()) "Авто" else "Свой",
                        ok = true,
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenSubscription),
                    )
                }
            }
        }

        if (error != null && phase != VpnPhase.ERROR) {
            Spacer(Modifier.height(10.dp))
            Banner(text = sanitizeError(error), color = palette.danger, action = "Повторить", onAction = onRefresh)
        }
        if (reconnectNeeded) {
            Spacer(Modifier.height(10.dp))
            Banner(text = "Сервер или маршрутизация изменены", color = palette.warning, action = "Переподключить", onAction = onReconnect)
        }

        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PowerButton(
                phase = phase,
                enabled = selected != null && !connecting && phase != VpnPhase.STOPPING,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (isConnected) onDisconnect() else onConnect()
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = when (phase) {
                    VpnPhase.CONNECTED -> "Отключить"
                    VpnPhase.CONNECTING, VpnPhase.RECONNECTING -> "Подключение…"
                    VpnPhase.ERROR -> "Повторить подключение"
                    else -> "Подключить VPN"
                },
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary,
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickAction(
                icon = { Icon(Icons.Rounded.CallSplit, null, tint = palette.brand, modifier = Modifier.size(18.dp)) },
                label = "Приложения · $splitModeLabel",
                onClick = onOpenSplitTunnel,
                modifier = Modifier.weight(1f),
            )
            QuickAction(
                icon = { Icon(Icons.Rounded.Speed, null, tint = palette.brand, modifier = Modifier.size(18.dp)) },
                label = "Тест скорости",
                onClick = onOpenSpeed,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Текущий сервер",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !state.pingRefreshing, onClick = onRefreshPings)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.pingRefreshing) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = palette.brand,
                    )
                } else {
                    Icon(Icons.Rounded.Refresh, null, tint = palette.brand, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.size(4.dp))
                Text(
                    text = if (state.pingRefreshing) "Проверяем…" else "Обновить пинг",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.brand,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (selected != null) {
            CurrentServerCard(
                server = selected,
                occurrence = occurrenceOf(state.servers, selectedIndex),
                total = totalOf(state.servers, selectedIndex),
                ping = state.pings[selected.name],
                unreachable = selected.name in state.pingUnreachable,
                connected = isConnected,
                onClick = onOpenServers,
            )
        } else {
            Text(
                text = if (state.loading) "Загружаем список серверов…" else "Серверов пока нет",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
        if (state.skippedNodes > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Обновлено: ${state.servers.size} нод (пропущено: ${state.skippedNodes})",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textTertiary,
            )
        }
        Spacer(Modifier.height(140.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

private fun totalOf(servers: List<ServerProfile>, index: Int): Int {
    val target = servers.getOrNull(index) ?: return 1
    return servers.count { it.country() == target.country() }
}

private fun occurrenceOf(servers: List<ServerProfile>, index: Int): Int {
    val target = servers.getOrNull(index) ?: return 1
    val base = target.country()
    var count = 0
    servers.forEachIndexed { i, server ->
        if (server.country() == base) {
            count += 1
            if (i == index) return count
        }
    }
    return 1
}

@Composable
private fun SessionTimerText(connectedAt: Long) {
    var elapsed by remember(connectedAt) { mutableLongStateOf(0L) }
    LaunchedEffect(connectedAt) {
        val started = if (connectedAt > 0L) connectedAt else System.currentTimeMillis()
        while (true) {
            elapsed = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    Text(
        text = formatDuration(elapsed),
        style = TabularNumbers.merge(
            MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold)
        ),
        color = JopesColors.palette.textPrimary,
        maxLines = 1,
    )
}

@Composable
private fun StatusBadge(text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulseDot(color = color, size = 10.dp, pulsing = true)
        Spacer(Modifier.size(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@Composable
private fun TelemetryCell(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface2)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textTertiary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReadinessCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    ok: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface1.copy(alpha = 0.72f))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (ok) palette.good else palette.warning, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickAction(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface1)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CurrentServerCard(
    server: ServerProfile,
    occurrence: Int,
    total: Int,
    ping: Int?,
    unreachable: Boolean,
    connected: Boolean,
    onClick: () -> Unit,
) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface1)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerFlag(server = server, size = 32.dp)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (server.isBridge()) server.bridgeTitle() else server.uniqueDisplayName(occurrence, total),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${server.protocolLabel()} · ${server.roleBadge()}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!connected) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(pingStatusColor(ping, unreachable).copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PulseDot(color = pingStatusColor(ping, unreachable), size = 10.dp, pulsing = ping != null && !unreachable)
                Spacer(Modifier.size(4.dp))
                Text(
                    text = when {
                        unreachable -> "Таймаут"
                        ping != null -> "$ping мс"
                        else -> "…"
                    },
                    style = TabularNumbers.merge(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)),
                    color = pingStatusColor(ping, unreachable),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.size(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun Banner(text: String, color: Color, action: String, onAction: () -> Unit) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.32f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = action,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

private fun openVpnSettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_VPN_SETTINGS)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

fun accountName(state: AppUiState): String {
    val name = state.displayName?.trim().orEmpty()
    if (name.isNotEmpty()) return name
    val user = state.username?.trim().orEmpty()
    if (user.isNotEmpty()) return "@$user"
    return "Аккаунт"
}
