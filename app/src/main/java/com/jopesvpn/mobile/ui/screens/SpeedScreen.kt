package com.jopesvpn.mobile.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.jopesvpn.subscription.bridgeTitle
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.isBridge
import com.jopesvpn.subscription.protocolLabel
import com.jopesvpn.subscription.roleBadge
import com.jopesvpn.subscription.uniqueDisplayName

@Composable
fun SpeedScreen(
    state: AppUiState,
    onMeasure: (Int) -> Unit,
    onMeasureAll: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    val speed = state.speed
    val servers = state.servers
    val selectedIndex = state.selectedServer.coerceIn(0, (servers.size - 1).coerceAtLeast(0))
    val selected = servers.getOrNull(selectedIndex)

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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = palette.textPrimary)
            }
            Spacer(Modifier.size(10.dp))
            Text("Тест скорости", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
        }
        Spacer(Modifier.height(16.dp))

        if (selected == null) {
            if (state.loading) SkeletonBox(Modifier.fillMaxWidth().height(88.dp))
            else Text("Серверы ещё не загружены", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            Spacer(Modifier.height(24.dp))
            return
        }

        val occurrences = remember(servers) {
            val counters = mutableMapOf<String, Int>()
            servers.map { s ->
                val base = s.country()
                val n = (counters[base] ?: 0) + 1
                counters[base] = n
                n
            }
        }
        val totals = remember(servers) { servers.groupingBy { it.country() }.eachCount() }
        val visibleIndexes = remember(servers, selectedIndex) { servers.indices.filter { it != selectedIndex } }
        val listIndex = visibleIndexes.indexOf(selectedIndex).coerceAtLeast(0)
        val cycleIndex = if (visibleIndexes.isEmpty()) 0 else (listIndex + 1) % visibleIndexes.size
        val nextIndex = visibleIndexes.getOrElse(cycleIndex) { selectedIndex }

        val currentResult = speed.results.firstOrNull { it.serverIndex == selectedIndex }
        val running = speed.running
        val phase = speed.phase
        val measuringThis = running && speed.currentIndex == selectedIndex
        val liveDownload = if (measuringThis) speed.liveDownloadMbps else currentResult?.downloadMbps ?: 0.0
        val liveUpload = if (measuringThis && phase == SpeedPhase.Upload) speed.liveUploadMbps else currentResult?.uploadMbps ?: 0.0
        val failed = !running && currentResult?.failed == true
        val finished = !running && currentResult != null && !currentResult.failed && currentResult.status == "Готово"
        val ping = (if (measuringThis) speed.pingMs else null) ?: currentResult?.pingMs
        val jitter = (if (measuringThis) speed.jitterMs else null) ?: currentResult?.jitterMs
        val loss = (if (measuringThis) speed.lossPercent else null) ?: currentResult?.lossPercent

        ServerCard(
            server = selected,
            title = if (selected.isBridge()) selected.bridgeTitle() else selected.uniqueDisplayName(
                occurrences.getOrElse(selectedIndex) { 1 },
                totals[selected.country()] ?: 1,
            ),
        )
        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface1)
                .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SpeedGauge(
                    value = if (failed) 0.0 else liveDownload,
                    active = measuringThis && phase == SpeedPhase.Download,
                    failed = failed,
                    size = 226.dp,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        failed -> "Сервер не отвечает"
                        measuringThis && phase == SpeedPhase.Ping -> "Проверка пинга…"
                        measuringThis && phase == SpeedPhase.Download -> "↓ Скачивание через сервер"
                        measuringThis && phase == SpeedPhase.Upload -> "↑ Отдача на сервер"
                        finished -> "↓ Скачивание через сервер"
                        else -> "Готов к замеру"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (failed) palette.danger else palette.textSecondary,
                )
                if (failed) {
                    Spacer(Modifier.height(6.dp))
                    currentResult?.status?.takeIf { it.isNotBlank() }?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.danger,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!running && !failed && currentResult?.measuredAt != null && currentResult.measuredAt > 0L) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Замерено: ${formatTimestamp(currentResult.measuredAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                    )
                }
                if (measuringThis) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StageDot("Пинг", phase == SpeedPhase.Ping, Modifier.weight(1f))
                        StageDot("Приём", phase == SpeedPhase.Download, Modifier.weight(1f))
                        StageDot("Отдача", phase == SpeedPhase.Upload, Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile("↑ Отдача", if (failed) "—" else "${formatSpeed(liveUpload)} Мбит/с", measuringThis && phase == SpeedPhase.Upload, Modifier.weight(1f))
            MetricTile("Пинг", if (failed) "—" else ping?.let { "$it мс" } ?: "—", measuringThis && phase == SpeedPhase.Ping, Modifier.weight(1f))
            MetricTile("Джиттер", if (failed) "—" else jitter?.let { "$it мс" } ?: "—", false, Modifier.weight(1f))
            MetricTile("Потери", if (failed) "—" else loss?.let { "$it%" } ?: "—", false, Modifier.weight(1f))
        }

        Spacer(Modifier.height(18.dp))
        MeasureButton(
            running = running,
            hasResult = finished,
            onClick = { if (running) onCancel() else onMeasure(selectedIndex) },
        )

        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Сравнить серверы", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
            Text(
                text = if (running && speed.total > 1) "${speed.completed}/${speed.total}" else "Замерить все",
                style = MaterialTheme.typography.labelMedium,
                color = palette.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !running, onClick = onMeasureAll)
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
            visibleIndexes.forEachIndexed { rowIndex, index ->
                if (rowIndex > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(1.dp)
                            .background(palette.border)
                    )
                }
                val server = servers[index]
                val rowResult = speed.results.firstOrNull { it.serverIndex == index }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !running) { onMeasure(index) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ServerFlag(server = server, size = 28.dp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (server.isBridge()) server.bridgeTitle() else server.country(),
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

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Приём и отдача измеряются между устройством и выбранным сервером.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textTertiary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ServerCard(server: com.jopesvpn.subscription.ServerProfile, title: String, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    Row(
        modifier = modifier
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
                text = title,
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
private fun SpeedGauge(value: Double, active: Boolean, failed: Boolean, size: androidx.compose.ui.unit.Dp) {
    val palette = JopesColors.palette
    val maxValue = 100.0
    val fraction = (value / maxValue).coerceIn(0.0, 1.0).toFloat()
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "gauge",
    )
    val track = palette.surface2
    val arcColor = if (failed) palette.danger else if (active) palette.brand else palette.brand
    val startAngle = 135f
    val sweepTotal = 270f
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val pad = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = track,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (animated > 0.001f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(arcColor.copy(alpha = 0.4f), arcColor, palette.brand),
                        center = Offset(this.size.width / 2f, this.size.height / 2f),
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * animated,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (failed) "—" else formatSpeed(value),
                style = TabularNumbers.merge(
                    MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold, fontSize = 44.sp)
                ),
                color = palette.textPrimary,
                maxLines = 1,
            )
            Text(
                text = if (failed) "нет соединения" else "Мбит/с",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun StageDot(label: String, active: Boolean, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) palette.brandTint else palette.surface2)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(if (active) palette.brand else palette.textTertiary)
        )
        Spacer(Modifier.size(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) palette.brand else palette.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, active: Boolean, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) palette.brandTint else palette.surface2)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) palette.brand else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
