package com.jopesvpn.mobile.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.theme.JopesColors

@Composable
fun PowerButton(
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "power")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    var pressed by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val press by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    val activeProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "ring",
    )

    Box(
        modifier = modifier
            .size(204.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { currentOnClick() },
                )
            }
            .graphicsLayer {
                val breathing = if (active) 1f + pulse * 0.025f else 1f
                scaleX = press * breathing
                scaleY = press * breathing
                alpha = if (enabled) 1f else 0.45f
            }
            .drawBehind {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension * 0.4f
                val glow = if (active) 0.42f + pulse * 0.18f else 0.12f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            JopesColors.AccentStart.copy(alpha = glow),
                            JopesColors.AccentEnd.copy(alpha = glow * 0.4f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius * 1.7f,
                    ),
                    radius = radius * 1.7f,
                    center = center,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (active) listOf(
                            Color(0xFFFFB347),
                            JopesColors.AccentStart,
                            JopesColors.AccentDeepStart,
                        ) else listOf(
                            Color(0xFF2A2A30),
                            Color(0xFF1A1A1E),
                            Color(0xFF111113),
                        ),
                        center = center,
                        radius = radius * 1.15f,
                    ),
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    color = if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    radius = radius,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                )
                if (active) {
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f * activeProgress),
                                Color.Transparent,
                            ),
                            startY = center.y - radius,
                            endY = center.y,
                        ),
                        radius = radius - 3.dp.toPx(),
                        center = center,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = if (active) "Отключить VPN" else "Подключить VPN",
            tint = if (active) Color.White else JopesColors.AccentStart,
            modifier = Modifier.size(64.dp),
        )
    }
}
