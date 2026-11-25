package com.jopesvpn.mobile.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.SpeedUiState
import com.jopesvpn.mobile.ui.formatSpeed
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.network.SpeedPhase
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.flagEmoji
import com.jopesvpn.subscription.protocolLabel

@Composable
fun SpeedScreen(
    state: AppUiState,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = state.servers.getOrNull(state.selectedServer)
    val speed = state.speed
    val current = speedGaugeValue(speed)
    val progress by animateFloatAsState(
        targetValue = current.first,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "speedArc",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Тест скорости",
                style = MaterialTheme.typography.headlineMedium,
                color = JopesColors.TextPrimary,
            )
            SpeedStageBadge(speed)
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SpeedValue(
                label = "↓ Скачивание",
                value = formatSpeed(if (speed.running) speed.liveDownloadMbps else speed.result?.downloadMbps ?: 0.0),
                unit = "Мбит/с",
                highlighted = speed.phase == SpeedPhase.Download && speed.running,
            )
            SpeedValue(
                label = "↑ Загрузка",
                value = formatSpeed(if (speed.running) speed.liveUploadMbps else speed.result?.uploadMbps ?: 0.0),
                unit = "Мбит/с",
                highlighted = speed.phase == SpeedPhase.Upload && speed.running,
            )
        }
        Spacer(Modifier.weight(0.6f))
        SpeedGauge(progress = progress, value = current.second, running = speed.running, phase = speed.phase)
        Spacer(Modifier.weight(0.6f))
        Spacer(Modifier.height(20.dp))

        if (selected != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(JopesColors.Surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(JopesColors.SurfaceRaised),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(selected.flagEmoji())
                }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = selected.country(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = JopesColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(selected.protocolLabel())
                            speed.pingMs?.let { append(" · $it мс") }
                        },
                        style = TabularNumbers.merge(MaterialTheme.typography.labelSmall.copy(color = JopesColors.TextSecondary)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        val error = speed.error
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = JopesColors.Error,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (speed.running) SolidColor(JopesColors.SurfaceRaised) else JopesColors.ButtonGradient
                )
                .clickable(enabled = !speed.running, onClick = onStart),
            contentAlignment = Alignment.Center,
        ) {
            if (speed.running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = JopesColors.TextSecondary,
                )
                Spacer(Modifier.size(10.dp))
                Text("Замер…", style = MaterialTheme.typography.labelLarge.copy(color = JopesColors.TextSecondary))
            } else {
                Text(
                    text = if (speed.result == null) "Начать замер" else "Повторить замер",
                    style = MaterialTheme.typography.labelLarge.copy(color = Color.White, fontWeight = FontWeight.Bold),
                )
            }
        }
        Spacer(Modifier.height(108.dp))
    }
}

private fun speedGaugeValue(speed: SpeedUiState): Pair<Float, Double> {
    val value = when (speed.phase) {
        SpeedPhase.Download -> speed.liveDownloadMbps
        SpeedPhase.Upload -> speed.liveUploadMbps
        else -> speed.result?.downloadMbps ?: 0.0
    }
    val fraction = (value.toFloat() / GAUGE_MAX_MBPS).coerceIn(0f, 1f)
    return fraction to value
}

private const val GAUGE_MAX_MBPS = 300f

@Composable
private fun SpeedStageBadge(speed: SpeedUiState) {
    val label = when {
        !speed.running && speed.result == null -> null
        !speed.running -> "Готово"
        speed.phase == SpeedPhase.Ping -> "Пинг…"
        speed.phase == SpeedPhase.Download -> "Скачивание…"
        speed.phase == SpeedPhase.Upload -> "Загрузка…"
        else -> "Готово"
    } ?: return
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
private fun SpeedValue(label: String, value: String, unit: String, highlighted: Boolean) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) JopesColors.AccentStart else JopesColors.TextSecondary,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = TabularNumbers.merge(
                    MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                    )
                ),
                color = JopesColors.TextPrimary,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = JopesColors.TextSecondary,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
    }
}

@Composable
private fun SpeedGauge(progress: Float, value: Double, running: Boolean, phase: SpeedPhase) {
    val sweep = 260f
    val infinite = rememberInfiniteTransition(label = "gauge")
    val pulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gaugePulse",
    )
    Box(
        modifier = Modifier
            .size(260.dp)
            .drawBehind {
                val stroke = 14.dp.toPx()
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
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatSpeed(value),
                style = TabularNumbers.merge(
                    MaterialTheme.typography.displayMedium.copy(fontSize = 48.sp, fontWeight = FontWeight.Bold)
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
