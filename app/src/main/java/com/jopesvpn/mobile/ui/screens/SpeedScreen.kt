package com.jopesvpn.mobile.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.ServerSpeedResult
import com.jopesvpn.mobile.ui.SpeedUiState
import com.jopesvpn.mobile.ui.components.ServerFlag
import com.jopesvpn.mobile.ui.components.SkeletonBox
import com.jopesvpn.mobile.ui.formatSpeed
import com.jopesvpn.mobile.ui.formatTimestamp
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.network.SpeedPhase
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import com.jopesvpn.subscription.roleBadge
import com.jopesvpn.subscription.uniqueDisplayName
import com.jopesvpn.subscription.bridgeTitle
import com.jopesvpn.subscription.isBridge

@Composable
fun SpeedScreen(
    state: AppUiState,
    onMeasure: (Int) -> Unit,
    onMeasureAll: () -> Unit,
    onConfirmMeasure: () -> Unit,
    onDismissMeasure: () -> Unit,
    onConfirmMeasureAll: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    val speed = state.speed
    val servers = state.servers
    val selectedIndex = state.selectedServer.coerceIn(0, (servers.size - 1).coerceAtLeast(0))
    val selected = servers.getOrNull(selectedIndex)
    val currentResult = speed.results.firstOrNull { it.serverIndex == selectedIndex }
    val finished = !speed.running && currentResult != null && !currentResult.failed && currentResult.status == "Готово"

    if (speed.pendingConfirmIndex != null) {
        val target = servers.getOrNull(speed.pendingConfirmIndex)
        AlertDialog(
            onDismissRequest = onDismissMeasure,
            containerColor = palette.surface1,
            title = { Text("VPN будет переключён", color = palette.textPrimary) },
            text = {
                Text(
                    "Для замера другого сервера при активном VPN замер пойдёт через текущий туннель. Выбранный: ${target?.country() ?: "сервер"}.",
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmMeasure) { Text("Продолжить", color = palette.brand) }
            },
            dismissButton = {
                TextButton(onClick = onDismissMeasure) { Text("Отмена", color = palette.textSecondary) }
            },
        )
    }
    if (speed.pendingMeasureAll) {
        AlertDialog(
            onDismissRequest = onDismissMeasure,
            containerColor = palette.surface1,
            title = { Text("Замерить все серверы?", color = palette.textPrimary) },
            text = {
                Text(
                    "Замер всех ${servers.size} серверов потратит трафик (~50 МБ на сервер). Продолжить?",
                    color = palette.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmMeasureAll) { Text("Замерить", color = palette.brand) }
            },
            dismissButton = {
                TextButton(onClick = onDismissMeasure) { Text("Отмена", color = palette.textSecondary) }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface1)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    tint = palette.textPrimary,
                )
            }
            Spacer(Modifier.size(10.dp))
            Text(
                text = "Тест скорости",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Замер через выбранный сервер",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(16.dp))

        if (selected == null) {
            if (state.loading) {
                SkeletonBox(Modifier.fillMaxWidth().height(88.dp))
            } else {
                Text("Серверы ещё не загружены", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
            Spacer(Modifier.navigationBarsPadding())
            Spacer(Modifier.height(24.dp))
            return
        }

        val occurrences = remember(state.servers) {
            val counters = mutableMapOf<String, Int>()
            state.servers.map { s ->
                val base = s.country()
                val n = (counters[base] ?: 0) + 1
                counters[base] = n
                n
            }
        }
        val totals = remember(state.servers) {
            state.servers.groupingBy { it.country() }.eachCount()
        }
        ServerRow(
            server = selected,
            occurrence = occurrences.getOrElse(selectedIndex) { 1 },
            total = totals[selected.country()] ?: 1,
        )

        Spacer(Modifier.height(12.dp))
        ResultCard(result = currentResult, speed = speed, finished = finished, running = speed.running)

        if (!speed.running && currentResult?.failed == true) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = currentResult.status.ifBlank { "Сервер не отвечает" },
                style = MaterialTheme.typography.bodySmall,
                color = palette.danger,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(Modifier.height(16.dp))
        MeasureButton(
            running = speed.running,
            hasResult = finished,
            onClick = { if (speed.running) onCancel() else onMeasure(selectedIndex) },
        )

        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Сравнить другие серверы",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
            )
            Text(
                text = if (speed.running && speed.total > 1) "${speed.completed}/${speed.total}" else "Замерить все",
                style = MaterialTheme.typography.labelMedium,
                color = palette.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !speed.running, onClick = onMeasureAll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface1)
                .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
        ) {
            servers.forEachIndexed { index, server ->
                if (index == selectedIndex) return@forEachIndexed
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(1.dp)
                            .background(palette.border)
                    )
                }
                val rowResult = speed.results.firstOrNull { it.serverIndex == index }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !speed.running) { onMeasure(index) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ServerFlag(server = server, size = 28.dp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (server.isBridge()) server.bridgeTitle() else server.uniqueDisplayName(occurrences.getOrElse(index) { 1 }, totals[server.country()] ?: 1),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${server.protocolLabel()} · ${server.roleBadge()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                        )
                    }
                    when {
                        rowResult?.failed == true -> Text("Недоступен", style = MaterialTheme.typography.labelSmall, color = palette.danger)
                        rowResult?.status == "Готово" -> Text(
                            text = "${formatSpeed(rowResult.downloadMbps)} Мбит/с",
                            style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)),
                            color = palette.textPrimary,
                            maxLines = 1,
                        )
                        rowResult?.status == "Проверка…" -> CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.brand,
                        )
                        else -> Text(
                            text = "Замерить",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.brand,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.brandTint)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.navigationBarsPadding())
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ServerRow(server: com.jopesvpn.subscription.ServerProfile, occurrence: Int, total: Int) {
    val palette = JopesColors.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface1)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerFlag(server = server, size = 40.dp)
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
    val palette = JopesColors.palette
    val download = if (running && speed.phase == SpeedPhase.Download) speed.liveDownloadMbps else result?.downloadMbps ?: 0.0
    val upload = if (running && speed.phase == SpeedPhase.Upload) speed.liveUploadMbps else result?.uploadMbps ?: 0.0
    val ping = (if (running) speed.pingMs else null) ?: result?.pingMs
    val jitter = (if (running) speed.jitterMs else null) ?: result?.jitterMs
    val loss = (if (running) speed.lossPercent else null) ?: result?.lossPercent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface1)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Text(
            text = when {
                running && speed.phase == SpeedPhase.Ping -> "Проверка пинга"
                running && speed.phase == SpeedPhase.Download -> "↓ Скачивание"
                running && speed.phase == SpeedPhase.Upload -> "↑ Отдача"
                finished -> "↓ Скачивание"
                result?.failed == true -> "Ошибка"
                else -> "Готов к замеру"
            },
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(6.dp))
        val failed = result?.failed == true && !running
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (failed) "—" else formatSpeed(download),
                style = TabularNumbers.merge(MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold)),
                color = if (running && speed.phase == SpeedPhase.Download) palette.brand else palette.textPrimary,
                maxLines = 1,
            )
            if (!failed) {
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "Мбит/с",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile("↑ Отдача", if (failed) "—" else "${formatSpeed(upload)} Мбит/с", running && speed.phase == SpeedPhase.Upload, Modifier.weight(1f))
            MetricTile("Пинг", if (failed) "—" else ping?.let { "$it мс" } ?: "—", running && speed.phase == SpeedPhase.Ping, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile("Джиттер", jitter?.let { "$it мс" } ?: "—", false, Modifier.weight(1f))
            MetricTile("Потери", loss?.let { "$it%" } ?: "—", false, Modifier.weight(1f))
        }
        if (result?.measuredAt != null && result.measuredAt > 0L && !running) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Замерено: ${formatTimestamp(result.measuredAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textTertiary,
            )
        }
        if (running) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.surface2)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(speed.progress.coerceIn(0f, 1f).coerceAtLeast(0.04f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.brand)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, active: Boolean, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) palette.brandTint else palette.surface2)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) palette.brand else palette.textSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ErrorNote(text: String, onRetry: () -> Unit) {
    val palette = JopesColors.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.dangerTint)
            .border(1.dp, palette.danger.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Spacer(Modifier.size(8.dp))
        Text(
            text = "Повторить",
            style = MaterialTheme.typography.labelMedium,
            color = palette.danger,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onRetry).padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun MeasureButton(running: Boolean, hasResult: Boolean, onClick: () -> Unit) {
    val palette = JopesColors.palette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (running) SolidColor(palette.surface2) else SolidColor(palette.brandPressed))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (running) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.5.dp, color = palette.textSecondary)
                Spacer(Modifier.size(8.dp))
                Text("Отменить", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
        } else {
            Text(
                text = if (hasResult) "Повторить замер" else "Начать замер",
                style = MaterialTheme.typography.labelLarge.copy(color = palette.brandInk, fontWeight = FontWeight.Bold),
            )
        }
    }
}
