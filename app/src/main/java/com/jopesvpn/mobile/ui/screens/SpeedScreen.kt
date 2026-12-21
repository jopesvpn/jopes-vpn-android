package com.jopesvpn.mobile.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.ServerSpeedResult
import com.jopesvpn.mobile.ui.SpeedUiState
import com.jopesvpn.mobile.ui.components.ServerFlag
import com.jopesvpn.mobile.ui.formatSpeed
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.network.SpeedPhase
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel

@Composable
fun SpeedScreen(
    state: AppUiState,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speed = state.speed
    val servers = state.servers
    val currentIndex = speed.currentIndex
    val activeServer = if (currentIndex in servers.indices) servers[currentIndex] else null
    val liveValue = when (speed.phase) {
        SpeedPhase.Download -> speed.liveDownloadMbps
        SpeedPhase.Upload -> speed.liveUploadMbps
        else -> speed.pingMs?.let { 0.0 } ?: 0.0
    }
    val gaugeValue = when {
        speed.running && speed.phase == SpeedPhase.Ping -> 0.0
        speed.running -> liveValue
        else -> speed.results.maxByOrNull { it.downloadMbps }?.downloadMbps ?: speed.result?.downloadMbps ?: 0.0
    }
    val progress by animateFloatAsState(
        targetValue = (gaugeValue.toFloat() / GAUGE_MAX_MBPS).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "speedArc",
    )
    val sortedResults = rememberSortedResults(speed.results)
    val overallProgress by animateFloatAsState(
        targetValue = if (speed.total > 0) speed.completed.toFloat() / speed.total else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "overallProgress",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Тест скорости",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JopesColors.TextPrimary,
                )
                Text(
                    text = when {
                        speed.running && speed.total > 0 -> "Сервер ${speed.completed + 1} из ${speed.total}"
                        sortedResults.isNotEmpty() -> "Проверено серверов: ${speed.completed}/${speed.total}"
                        else -> "Все серверы по очереди"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = JopesColors.TextSecondary,
                )
            }
            SpeedStageBadge(speed)
        }
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(JopesColors.Surface)
                .border(1.dp, JopesColors.Outline, RoundedCornerShape(20.dp)),
        ) {
            SpeedMetric(
                label = "↓ Скачивание",
                value = formatSpeed(if (speed.running) speed.liveDownloadMbps else speed.result?.downloadMbps ?: 0.0),
                unit = "Мбит/с",
                highlighted = speed.running && speed.phase == SpeedPhase.Download,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.width(1.dp).height(64.dp).background(JopesColors.Outline))
            SpeedMetric(
                label = "↑ Загрузка",
                value = formatSpeed(if (speed.running) speed.liveUploadMbps else speed.result?.uploadMbps ?: 0.0),
                unit = "Мбит/с",
                highlighted = speed.running && speed.phase == SpeedPhase.Upload,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.width(1.dp).height(64.dp).background(JopesColors.Outline))
            SpeedMetric(
                label = "Пинг",
                value = (speed.pingMs ?: speed.result?.pingMs)?.toString() ?: "—",
                unit = "мс",
                highlighted = speed.running && speed.phase == SpeedPhase.Ping,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(20.dp))

        SpeedGauge(progress = progress, value = gaugeValue, running = speed.running, phase = speed.phase)
        Spacer(Modifier.height(8.dp))

        if (activeServer != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(JopesColors.Surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ServerFlag(server = activeServer, size = 36.dp)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = activeServer.country(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = JopesColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeServer.protocolLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = JopesColors.TextSecondary,
                        maxLines = 1,
                    )
                }
                if (speed.running) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = JopesColors.AccentStart,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (speed.running && speed.total > 0) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(JopesColors.SurfaceRaised)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(overallProgress.coerceAtLeast(0.02f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(JopesColors.AccentGradient)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        val error = speed.error
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = JopesColors.Error,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        AnimatedContent(
            targetState = speed.running,
            transitionSpec = {
                (fadeIn(tween(200))).togetherWith(fadeOut(tween(120)))
            },
            label = "speedButton",
        ) { running ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (running) SolidColor(JopesColors.SurfaceRaised) else JopesColors.ButtonGradient)
                    .clickable(enabled = !running, onClick = onStart),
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
                        text = if (sortedResults.isEmpty()) "Проверить все серверы" else "Повторить проверку",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))

        if (sortedResults.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "РЕЗУЛЬТАТЫ",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    color = JopesColors.TextSecondary,
                )
                Text(
                    text = "Сортировка: лучшие выше",
                    style = MaterialTheme.typography.labelSmall,
                    color = JopesColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(JopesColors.Surface)
                    .border(1.dp, JopesColors.Outline, RoundedCornerShape(20.dp)),
            ) {
                sortedResults.forEachIndexed { index, item ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(1.dp)
                                .background(JopesColors.Outline)
                        )
                    }
                    ResultRow(
                        rank = index + 1,
                        result = item,
                        serverIndex = item.serverIndex,
                        state = state,
                        running = speed.running,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        } else if (!speed.running && servers.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(JopesColors.Surface)
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Проверим ${servers.size} ${serversWord(servers.size)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = JopesColors.TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Пинг, скачивание и загрузка через каждый сервер. Лучший окажется сверху.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JopesColors.TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(112.dp))
    }
}

private fun serversWord(count: Int): String {
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "сервер"
        mod10 in 2..4 && mod100 !in 12..14 -> "сервера"
        else -> "серверов"
    }
}

@Composable
private fun rememberSortedResults(results: List<ServerSpeedResult>): List<ServerSpeedResult> =
    androidx.compose.runtime.remember(results) {
        results.sortedWith(
            compareBy<ServerSpeedResult> { it.failed }
                .thenByDescending { it.downloadMbps }
                .thenBy { it.pingMs ?: Int.MAX_VALUE }
        )
    }

@Composable
private fun SpeedMetric(
    label: String,
    value: String,
    unit: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) JopesColors.AccentStart else JopesColors.TextSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = TabularNumbers.merge(
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                ),
                color = if (highlighted) JopesColors.AccentStart else JopesColors.TextPrimary,
                maxLines = 1,
            )
            Spacer(Modifier.size(3.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = JopesColors.TextSecondary,
                modifier = Modifier.padding(bottom = 3.dp),
                maxLines = 1,
            )
        }
    }
}

private fun speedStageLabel(speed: SpeedUiState): String? = when {
    !speed.running && speed.results.isEmpty() && speed.result == null -> null
    !speed.running -> "Готово"
    speed.phase == SpeedPhase.Ping -> "Пинг…"
    speed.phase == SpeedPhase.Download -> "Скачивание…"
    speed.phase == SpeedPhase.Upload -> "Загрузка…"
    else -> "Готово"
}

@Composable
private fun SpeedStageBadge(speed: SpeedUiState) {
    val label = speedStageLabel(speed) ?: return
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = JopesColors.AccentStart,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(JopesColors.SurfaceRaised)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun ResultRow(
    rank: Int,
    result: ServerSpeedResult,
    serverIndex: Int,
    state: AppUiState,
    running: Boolean,
) {
    val server = state.servers.getOrNull(serverIndex)
    val isCurrent = state.speed.currentIndex == serverIndex
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCurrent) JopesColors.AccentStart.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$rank",
            style = TabularNumbers.merge(
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            ),
            color = if (rank == 1 && !result.failed) JopesColors.AccentStart else JopesColors.TextSecondary,
            modifier = Modifier.width(20.dp),
        )
        if (server != null) {
            ServerFlag(server = server, size = 32.dp)
            Spacer(Modifier.size(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = server?.country() ?: result.serverName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = JopesColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    if (server != null) append(server.protocolLabel())
                    if (result.pingMs != null) {
                        if (isNotEmpty()) append(" · ")
                        append("${result.pingMs} мс")
                    }
                }.ifBlank { result.status },
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall.copy(color = JopesColors.TextSecondary)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        when {
            result.failed -> Text(
                text = "Недоступен",
                style = MaterialTheme.typography.labelSmall,
                color = JopesColors.Error,
            )
            result.status == "Ожидание" -> Text(
                text = "В очереди",
                style = MaterialTheme.typography.labelSmall,
                color = JopesColors.TextSecondary,
            )
            isCurrent && running -> CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = JopesColors.AccentStart,
            )
            else -> Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "↓ ${formatSpeed(result.downloadMbps)}",
                    style = TabularNumbers.merge(
                        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    ),
                    color = JopesColors.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "↑ ${formatSpeed(result.uploadMbps)}",
                    style = TabularNumbers.merge(MaterialTheme.typography.labelSmall.copy(color = JopesColors.TextSecondary)),
                    maxLines = 1,
                )
            }
        }
    }
}

private const val GAUGE_MAX_MBPS = 300f

@Composable
private fun SpeedGauge(progress: Float, value: Double, running: Boolean, phase: SpeedPhase) {
    val sweep = 260f
    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "gauge")
    val pulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(900),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "gaugePulse",
    )
    Box(
        modifier = Modifier
            .size(240.dp)
            .drawBehindGauge(progress, running, phase, pulse, sweep),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatSpeed(value),
                style = TabularNumbers.merge(
                    MaterialTheme.typography.displayMedium.copy(fontSize = 46.sp, fontWeight = FontWeight.Bold)
                ),
                color = JopesColors.TextPrimary,
            )
            Text(
                text = when {
                    running && phase == SpeedPhase.Ping -> "Пинг…"
                    running && phase == SpeedPhase.Download -> "↓ Скачивание"
                    running && phase == SpeedPhase.Upload -> "↑ Загрузка"
                    else -> "Мбит/с"
                },
                style = MaterialTheme.typography.labelSmall,
                color = JopesColors.TextSecondary,
            )
        }
    }
}

private fun Modifier.drawBehindGauge(
    progress: Float,
    running: Boolean,
    phase: SpeedPhase,
    pulse: Float,
    sweep: Float,
): Modifier = this.then(
    Modifier.drawBehind {
        val stroke = 13.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = JopesColors.SurfaceRaised,
            startAngle = 140f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.05f),
            startAngle = 140f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke * 0.35f, cap = StrokeCap.Round),
        )
        for (tick in 0..36) {
            val angle = Math.toRadians((140f + sweep * tick / 36f).toDouble())
            val inner = size.minDimension / 2f - stroke * 2.4f
            val outer = inner - if (tick % 6 == 0) stroke * 1.1f else stroke * 0.55f
            val cx = center.x
            val cy = center.y
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(cx + (inner * kotlin.math.cos(angle)).toFloat(), cy + (inner * kotlin.math.sin(angle)).toFloat()),
                end = Offset(cx + (outer * kotlin.math.cos(angle)).toFloat(), cy + (outer * kotlin.math.sin(angle)).toFloat()),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        if (progress > 0.001f) {
            drawArc(
                color = JopesColors.AccentStart.copy(alpha = (if (running) 0.18f + pulse * 0.2f else 0.28f)),
                startAngle = 140f,
                sweepAngle = sweep * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke * 2.4f, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(JopesColors.AccentStart, JopesColors.AccentEnd, JopesColors.AccentStart),
                    center = center,
                ),
                startAngle = 140f,
                sweepAngle = sweep * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
)
