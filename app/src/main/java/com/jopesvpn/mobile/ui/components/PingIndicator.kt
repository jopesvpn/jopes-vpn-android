package com.jopesvpn.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.theme.JopesColors
import kotlin.math.max

const val PING_GOOD_MAX_MS = 100
const val PING_MID_MAX_MS = 199

fun pingIsGood(ping: Int?, unreachable: Boolean): Boolean = ping != null && !unreachable && ping < PING_GOOD_MAX_MS

@Composable
fun pingStatusColor(ping: Int?, unreachable: Boolean): Color = when {
    unreachable -> JopesColors.Error
    ping == null -> JopesColors.TextTertiary
    ping < PING_GOOD_MAX_MS -> JopesColors.Success
    ping <= PING_MID_MAX_MS -> JopesColors.Warning
    else -> JopesColors.Error
}

@Composable
fun PulseDot(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    pulsing: Boolean = true,
) {
    val animatedColor by animateColorAsState(color, tween(320), label = "pulseDotColor")
    val transition = rememberInfiniteTransition(label = "pulseDot")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseDotWave",
    )
    val core by transition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseDotCore",
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (pulsing) {
            Canvas(modifier = Modifier.size(size)) {
                val maxRadius = this.size.minDimension / 2f
                val radius = maxRadius * (0.3f + wave * 0.7f)
                drawCircle(
                    color = animatedColor.copy(alpha = (1f - wave) * 0.45f),
                    radius = radius,
                )
                drawCircle(
                    color = animatedColor.copy(alpha = (1f - wave) * 0.22f),
                    radius = maxRadius * 0.55f * wave,
                    style = Stroke(width = max(1f, 1.2.dp.toPx())),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(size * 0.42f)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(animatedColor.copy(alpha = if (pulsing) core else 1f))
        )
    }
}
