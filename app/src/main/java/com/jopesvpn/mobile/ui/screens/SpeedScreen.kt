package com.jopesvpn.mobile.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.ServerSpeedResult
import com.jopesvpn.mobile.ui.SpeedUiState
import com.jopesvpn.mobile.ui.components.ServerFlag
import com.jopesvpn.mobile.ui.components.SkeletonBox
import com.jopesvpn.mobile.ui.formatSpeed
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.network.SpeedPhase
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel

@Composable
fun SpeedScreen(
    state: AppUiState,
    onMeasure: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val speed = state.speed
    val servers = state.servers
    val selectedIndex = state.selectedServer.coerceIn(0, (servers.size - 1).coerceAtLeast(0))
    val selected = servers.getOrNull(selectedIndex)
    val currentResult = speed.results.firstOrNull { it.serverIndex == selectedIndex }
    val finished = !speed.running && currentResult != null && !currentResult.failed && currentResult.status == "Готово"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Тест скорости",
            style = MaterialTheme.typography.headlineMedium,
            color = JopesColors.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Замер через выбранный сервер",
            style = MaterialTheme.typography.bodySmall,
            color = JopesColors.TextSecondary,
        )
        Spacer(Modifier.height(18.dp))

        if (selected == null) {
            if (state.loading) {
                SkeletonBox(Modifier.fillMaxWidth().height(88.dp))
            } else {
                Text(
                    text = "Серверы ещё не загружены",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JopesColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(112.dp))
            return
        }

        ServerRow(server = selected)

        Spacer(Modifier.height(14.dp))
        ResultCard(
            result = currentResult,
            speed = speed,
            finished = finished,
            running = speed.running,
        )

        if (!speed.running && currentResult?.failed == true) {
            Spacer(Modifier.height(12.dp))
            ErrorNote(
                text = currentResult.status.ifBlank { "Сервер не отвечает" },
                onRetry = { onMeasure(selectedIndex) },
            )
        }

        Spacer(Modifier.height(20.dp))
        MeasureButton(
            running = speed.running,
            hasResult = finished,
            onClick = { onMeasure(selectedIndex) },
        )

        Spacer(Modifier.height(24.dp))
        Text(
            text = "Другие серверы",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = JopesColors.TextSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(JopesColors.Surface)
                .border(1.dp, JopesColors.Outline, RoundedCornerShape(20.dp)),
        ) {
            servers.forEachIndexed { index, server ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(1.dp)
                            .background(JopesColors.Outline)
                    )
                }
                val isSelected = index == selectedIndex
                val rowResult = speed.results.firstOrNull { it.serverIndex == index }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) JopesColors.AccentStart.copy(alpha = 0.07f) else Color.Transparent)
                        .clickable(enabled = !speed.running) { onMeasure(index) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ServerFlag(server = server, size = 30.dp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = server.country(),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
                    if (rowResult != null) {
                        if (rowResult.failed) {
                            Text(
                                text = "Недоступен",
                                style = MaterialTheme.typography.labelSmall,
                                color = JopesColors.Error,
                            )
                        } else if (rowResult.status == "Готово") {
                            Text(
                                text = "↓ ${formatSpeed(rowResult.downloadMbps)}",
                                style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)),
                                color = JopesColors.TextPrimary,
                                maxLines = 1,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = JopesColors.AccentStart,
                            )
                        }
                    } else if (isSelected && speed.running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = JopesColors.AccentStart,
                        )
                    } else {
                        Text(
                            text = "Замерить",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) JopesColors.AccentStart else JopesColors.TextSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(112.dp))
    }
}

@Composable
private fun ServerRow(server: com.jopesvpn.subscription.ServerProfile) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(JopesColors.Surface)
            .border(1.dp, JopesColors.Outline, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerFlag(server = server, size = 42.dp)
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = server.country(),
                style = MaterialTheme.typography.titleMedium,
                color = JopesColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${server.protocolLabel()} · ${server.address}:${server.port}",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall.copy(color = JopesColors.TextSecondary)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ResultCard(
    result: ServerSpeedResult?,
    speed: SpeedUiState,
    finished: Boolean,
    running: Boolean,
) {
    val download = if (running && speed.phase == SpeedPhase.Download) speed.liveDownloadMbps else result?.downloadMbps ?: 0.0
    val upload = if (running && speed.phase == SpeedPhase.Upload) speed.liveUploadMbps else result?.uploadMbps ?: 0.0
    val ping = (if (running) speed.pingMs else null) ?: result?.pingMs
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(JopesColors.Surface)
            .border(1.dp, JopesColors.Outline, RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = when {
                        running && speed.phase == SpeedPhase.Ping -> "Проверка пинга"
                        running && speed.phase == SpeedPhase.Download -> "Скачивание"
                        running && speed.phase == SpeedPhase.Upload -> "Отдача"
                        finished -> "Результат"
                        result?.failed == true -> "Ошибка"
                        else -> "Готов к замеру"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = JopesColors.TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatSpeed(download),
                        style = TabularNumbers.merge(
                            MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold)
                        ),
                        color = if (running && speed.phase == SpeedPhase.Download) JopesColors.AccentStart else JopesColors.TextPrimary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.size(5.dp))
                    Text(
                        text = "Мбит/с",
                        style = MaterialTheme.typography.labelSmall,
                        color = JopesColors.TextSecondary,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (running) JopesColors.SurfaceRaised else JopesColors.AccentStart.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (running) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = JopesColors.AccentStart,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = JopesColors.AccentStart,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTile(
                label = "Пинг",
                value = ping?.let { "$it мс" } ?: "—",
                active = running && speed.phase == SpeedPhase.Ping,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "↓ Приём",
                value = formatSpeed(download),
                active = running && speed.phase == SpeedPhase.Download,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = "↑ Отдача",
                value = formatSpeed(upload),
                active = running && speed.phase == SpeedPhase.Upload,
                modifier = Modifier.weight(1f),
            )
        }
        if (running) {
            Spacer(Modifier.height(14.dp))
            val progress by animateFloatAsState(
                targetValue = speed.progress.coerceIn(0f, 1f),
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                label = "speedProgress",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(JopesColors.SurfaceRaised)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceAtLeast(0.04f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(JopesColors.AccentGradient)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val background by animateColorAsState(
        targetValue = if (active) JopesColors.AccentStart.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f),
        label = "metricBg",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) JopesColors.AccentStart else JopesColors.TextSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)),
            color = JopesColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ErrorNote(text: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(JopesColors.Error.copy(alpha = 0.12f))
            .border(1.dp, JopesColors.Error.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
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
private fun MeasureButton(running: Boolean, hasResult: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (running) SolidColor(JopesColors.SurfaceRaised) else JopesColors.ButtonGradient)
            .clickable(enabled = !running, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (running) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = JopesColors.TextSecondary,
            )
        } else {
            Text(
                text = if (hasResult) "Повторить замер" else "Начать замер",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}
