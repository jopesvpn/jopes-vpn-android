package com.jopesvpn.mobile.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.JopesLogo
import com.jopesvpn.mobile.ui.components.LocationCarousel
import com.jopesvpn.mobile.ui.components.PowerButton
import com.jopesvpn.mobile.ui.formatDuration
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import kotlinx.coroutines.delay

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
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var elapsed by remember(vpnState.active) { mutableLongStateOf(0L) }
    var panelHeightPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(vpnState.active) {
        if (!vpnState.active) {
            elapsed = 0L
            return@LaunchedEffect
        }
        val started = System.currentTimeMillis()
        while (true) {
            elapsed = (System.currentTimeMillis() - started) / 1000L
            delay(1000L)
        }
    }

    val selected = state.servers.getOrNull(state.selectedServer)
    val isConnected = vpnState.active
    val connecting = state.loading && state.servers.isEmpty()
    val error = vpnState.error ?: state.error
    val accountLabel = state.telegramId?.let { "tg_$it" }
        ?: state.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ?: "Аккаунт"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .drawBehind {
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            JopesColors.AccentStart.copy(alpha = 0.12f),
                            JopesColors.BackgroundGlow.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height * 0.34f),
                        radius = size.width * 0.9f,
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
                    Spacer(Modifier.size(5.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(JopesColors.Success)
                    )
                }
                AccountPill(label = accountLabel, glass = glass, onClick = onOpenSubscription)
            }

            Spacer(Modifier.height(76.dp))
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
                    color = Color.White,
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isConnected -> JopesColors.Success
                                    connecting -> JopesColors.Warning
                                    else -> JopesColors.TextSecondary
                                }
                            )
                    )
                    Spacer(Modifier.size(7.dp))
                    Text(
                        text = when {
                            isConnected -> "Подключено"
                            connecting -> "Загрузка серверов…"
                            else -> "Отключено"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = when {
                            isConnected -> JopesColors.Success
                            connecting -> JopesColors.Warning
                            else -> JopesColors.TextSecondary
                        },
                        maxLines = 1,
                    )
                }
                if (isConnected && selected != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${selected.country()} · ${selected.protocolLabel()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = JopesColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = JopesColors.Error,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            PowerButton(
                active = isConnected,
                enabled = selected != null,
                onClick = { if (isConnected) onDisconnect() else onConnect() },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(336.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .onSizeChanged { panelHeightPx = it.height }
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
            Spacer(Modifier.height(12.dp))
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
                    downMbps = vpnState.downMbps,
                    upMbps = vpnState.upMbps,
                    onSelect = onSelectServer,
                )
            }
        }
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
