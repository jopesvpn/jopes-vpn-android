package com.jopesvpn.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.JopesLogo
import com.jopesvpn.mobile.ui.components.LocationCarousel
import com.jopesvpn.mobile.ui.components.PingSparkline
import com.jopesvpn.mobile.ui.components.PowerButton
import com.jopesvpn.mobile.ui.formatDuration
import com.jopesvpn.mobile.ui.formatMbps
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import kotlinx.coroutines.delay

private enum class ConnectionPhase { Disconnected, Connecting, Connected, Error }

@Composable
fun HomeScreen(
    state: AppUiState,
    vpnState: JopesVpnService.VpnState,
    glass: GlassState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestOverlay: () -> Unit,
    onSelectServer: (Int) -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSplitTunnel: () -> Unit,
    onReconnect: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshPings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var elapsed by remember(vpnState.active) { mutableLongStateOf(0L) }
    LaunchedEffect(vpnState.active, vpnState.connectedAt) {
        if (!vpnState.active) {
            elapsed = 0L
            return@LaunchedEffect
        }
        val started = if (vpnState.connectedAt > 0L) vpnState.connectedAt else System.currentTimeMillis()
        while (true) {
            elapsed = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val selected = state.servers.getOrNull(state.selectedServer)
    val isConnected = vpnState.active
    val connecting = vpnState.serverName != null && !vpnState.active && vpnState.error == null
    val error = vpnState.error ?: state.error
    val phase = when {
        isConnected -> ConnectionPhase.Connected
        connecting -> ConnectionPhase.Connecting
        vpnState.error != null -> ConnectionPhase.Error
        else -> ConnectionPhase.Disconnected
    }
    val accountLabel = state.telegramId?.let { "tg_$it" }
        ?: state.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ?: "Аккаунт"
    val activeServer = state.servers.firstOrNull { it.name == vpnState.serverName } ?: selected
    val activePing = activeServer?.let { state.pings[it.name] }
    val activeSamples = activeServer?.let { state.pingSamples[it.name].orEmpty() }.orEmpty()
    val activeUnreachable = activeServer != null && activeServer.name in state.pingUnreachable
    val splitModeLabel = when (state.preferences.splitMode.name) {
        "ONLY_SELECTED" -> "Только выбранные (${state.preferences.splitPackages.size})"
        "EXCLUDE_SELECTED" -> "Исключено: ${state.preferences.splitPackages.size}"
        else -> "Все приложения"
    }
    val reconnectNeeded = isConnected && (
        vpnState.splitMode != state.preferences.splitMode.name ||
            vpnState.splitPackages != state.preferences.splitPackages ||
            (selected != null && vpnState.serverName != null && selected.name != vpnState.serverName)
        )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            JopesColors.AccentStart.copy(alpha = if (isConnected) 0.18f else 0.11f),
                            JopesColors.BackgroundGlow.copy(alpha = 0.07f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height * 0.34f),
                        radius = size.width * 0.95f,
                    )
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JopesLogo(size = 20.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Jopes VPN",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = JopesColors.TextPrimary,
                    )
                    Spacer(Modifier.size(6.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when (phase) {
                                    ConnectionPhase.Connected -> JopesColors.Success
                                    ConnectionPhase.Connecting -> JopesColors.Warning
                                    ConnectionPhase.Error -> JopesColors.Error
                                    ConnectionPhase.Disconnected -> JopesColors.TextSecondary
                                }
                            )
                    )
                }
                AccountPill(label = accountLabel, glass = glass, onClick = onOpenSubscription)
            }

            Spacer(Modifier.height(44.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatDuration(elapsed),
                    style = TabularNumbers.merge(
                        MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.5).sp,
                        )
                    ),
                    color = if (isConnected) Color.White else JopesColors.TextPrimary.copy(alpha = 0.86f),
                    maxLines = 1,
                )
                Spacer(Modifier.height(10.dp))
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        (fadeIn(tween(220))).togetherWith(fadeOut(tween(140)))
                    },
                    label = "phase",
                ) { current ->
                    val label = when (current) {
                        ConnectionPhase.Connected -> "Подключено"
                        ConnectionPhase.Connecting -> "Подключение…"
                        ConnectionPhase.Error -> "Ошибка подключения"
                        ConnectionPhase.Disconnected -> "Отключено"
                    }
                    val color = when (current) {
                        ConnectionPhase.Connected -> JopesColors.Success
                        ConnectionPhase.Connecting -> JopesColors.Warning
                        ConnectionPhase.Error -> JopesColors.Error
                        ConnectionPhase.Disconnected -> JopesColors.TextSecondary
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(Modifier.size(7.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = color,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (isConnected && activeServer != null) {
                    ActiveServerCard(
                        server = activeServer,
                        ping = activePing,
                        samples = activeSamples,
                        unreachable = activeUnreachable,
                        downMbps = vpnState.downMbps,
                        upMbps = vpnState.upMbps,
                        onClick = onOpenServers,
                    )
                } else if (selected != null) {
                    IdleServerRow(server = selected, ping = state.pings[selected.name], onClick = onOpenServers)
                }
                if (error != null) {
                    Spacer(Modifier.height(12.dp))
                    ErrorBanner(
                        message = error,
                        onRetry = {
                            if (phase == ConnectionPhase.Error) onReconnect() else onRefresh()
                        },
                    )
                }
                if (reconnectNeeded) {
                    Spacer(Modifier.height(12.dp))
                    ReconnectBanner(onReconnect = onReconnect)
                }
            }

            Spacer(Modifier.weight(1f))
            PowerButton(
                active = isConnected,
                enabled = selected != null && phase != ConnectionPhase.Connecting,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (isConnected) onDisconnect() else onConnect()
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionChip(
                    label = "Раздельный туннель · $splitModeLabel",
                    onClick = onOpenSplitTunnel,
                )
                Spacer(Modifier.width(8.dp))
                ActionChip(
                    label = "Тест скорости",
                    icon = true,
                    onClick = onOpenSpeed,
                )
            }
            Spacer(Modifier.height(292.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(JopesColors.Surface)
                .padding(top = 10.dp, bottom = 104.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "ЛОКАЦИИ",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = JopesColors.TextSecondary,
                )
                Text(
                    text = if (state.pingRefreshing) "Проверяем…" else "Обновить пинг",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.pingRefreshing) JopesColors.TextSecondary else JopesColors.AccentStart,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !state.pingRefreshing, onClick = onRefreshPings)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            if (state.servers.isEmpty()) {
                Text(
                    text = if (connecting) "Загружаем список серверов…" else "Серверов пока нет",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JopesColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                )
                if (!connecting) {
                    Text(
                        text = "Повторить",
                        style = MaterialTheme.typography.labelLarge,
                        color = JopesColors.AccentStart,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onRefresh)
                            .padding(horizontal = 28.dp, vertical = 8.dp),
                    )
                }
            } else {
                LocationCarousel(
                    servers = state.servers,
                    selectedIndex = state.selectedServer,
                    connectedName = if (isConnected) vpnState.serverName else null,
                    pings = state.pings,
                    unreachable = state.pingUnreachable,
                    downMbps = vpnState.downMbps,
                    upMbps = vpnState.upMbps,
                    onSelect = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectServer(it)
                    },
                )
            }
        }
    }
}

@Composable
private fun ActiveServerCard(
    server: ServerProfile,
    ping: Int?,
    samples: List<Int>,
    unreachable: Boolean,
    downMbps: Double,
    upMbps: Double,
    onClick: () -> Unit,
) {
    val pingColor = pingColor(ping, unreachable)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JopesColors.SurfaceRaised.copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = server.country(),
                    style = MaterialTheme.typography.titleMedium,
                    color = JopesColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = server.protocolLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = JopesColors.TextSecondary,
                    maxLines = 1,
                )
            }
            PingBadge(ping = ping, unreachable = unreachable)
            Spacer(Modifier.width(10.dp))
            PingSparkline(samples = samples, color = pingColor, width = 64.dp, height = 24.dp)
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(JopesColors.Outline)
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TrafficStat(label = "↓ Приём", value = formatMbps(downMbps))
            TrafficStat(label = "↑ Отдача", value = formatMbps(upMbps))
            TrafficStat(label = "Пинг", value = if (unreachable) "Нет ответа" else ping?.let { "$it мс" } ?: "—")
        }
    }
}

@Composable
private fun TrafficStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = JopesColors.TextSecondary,
        )
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)),
            color = JopesColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun IdleServerRow(server: ServerProfile, ping: Int?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Выбран: ${server.country()} · ${server.protocolLabel()}",
            style = MaterialTheme.typography.bodySmall,
            color = JopesColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (ping != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$ping мс",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                color = pingColor(ping, false),
            )
        }
    }
}

@Composable
private fun PingBadge(ping: Int?, unreachable: Boolean) {
    val color = pingColor(ping, unreachable)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.size(5.dp))
        Text(
            text = when {
                unreachable -> "Нет ответа"
                ping == null -> "…"
                else -> "$ping мс"
            },
            style = TabularNumbers.merge(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)),
            color = color,
            maxLines = 1,
        )
    }
}

private fun pingColor(ping: Int?, unreachable: Boolean): Color = when {
    unreachable -> JopesColors.Error
    ping == null -> JopesColors.TextSecondary
    ping <= 80 -> JopesColors.Success
    ping <= 160 -> JopesColors.Warning
    else -> JopesColors.Error
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JopesColors.Error.copy(alpha = 0.12f))
            .border(1.dp, JopesColors.Error.copy(alpha = 0.32f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = classifyError(message),
            style = MaterialTheme.typography.bodySmall,
            color = JopesColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Повторить",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = JopesColors.Error,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ReconnectBanner(onReconnect: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JopesColors.Warning.copy(alpha = 0.12f))
            .border(1.dp, JopesColors.Warning.copy(alpha = 0.32f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Сервер или маршрутизация изменены",
            style = MaterialTheme.typography.bodySmall,
            color = JopesColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Переподключить",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = JopesColors.Warning,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onReconnect)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

fun classifyError(message: String): String {
    val lower = message.lowercase()
    return when {
        lower.contains("timeout") || lower.contains("таймаут") || lower.contains("timed out") -> "Сервер не отвечает. Таймаут."
        lower.contains("unable to resolve") || lower.contains("unknown host") || lower.contains("resolve") -> "Нет сети или сервер не найден."
        lower.contains("network is unreachable") || lower.contains("no route") || lower.contains("нет соединения") -> "Нет интернета."
        lower.contains("refused") || lower.contains("unreachable") || lower.contains("недоступ") -> "Сервер недоступен."
        lower.contains("permission") || lower.contains("denied") -> "Нет разрешения на VPN."
        else -> message
    }
}

@Composable
private fun ActionChip(label: String, icon: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(JopesColors.SurfaceRaised.copy(alpha = 0.9f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(17.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = JopesColors.AccentStart,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = JopesColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountPill(label: String, glass: GlassState, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .glass(glass, RoundedCornerShape(18.dp), blurRadius = 18.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(JopesColors.AccentStart)
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = JopesColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
