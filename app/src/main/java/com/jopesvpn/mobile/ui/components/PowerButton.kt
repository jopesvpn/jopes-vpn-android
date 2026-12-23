package com.jopesvpn.mobile.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.vpn.VpnPhase

@Composable
fun PowerButton(
    phase: VpnPhase,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val palette = JopesColors.palette
    val active = phase == VpnPhase.CONNECTED
    val connecting = phase == VpnPhase.CONNECTING || phase == VpnPhase.RECONNECTING
    val error = phase == VpnPhase.ERROR
    val infinite = rememberInfiniteTransition(label = "power")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse",
    )
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Restart),
        label = "rotation",
    )
    var pressed by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val press by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    Box(
        modifier = modifier
            .size(156.dp)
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
                alpha = if (enabled) 1f else 0.55f
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(156.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.40f
            if (active) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF10B981).copy(alpha = 0.40f + pulse * 0.12f),
                            Color(0xFF059669).copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius * 1.7f,
                    ),
                    radius = radius * 1.7f,
                    center = center,
                )
            }
            val fill = when {
                active -> Brush.radialGradient(
                    colors = listOf(Color(0xFF10B981), Color(0xFF059669)),
                    center = center,
                    radius = radius * 1.1f,
                )
                error -> Brush.radialGradient(
                    colors = listOf(palette.danger.copy(alpha = 0.85f), palette.danger.copy(alpha = 0.55f)),
                    center = center,
                    radius = radius * 1.1f,
                )
                else -> Brush.radialGradient(
                    colors = listOf(palette.surfaceElevated, palette.surface2),
                    center = center,
                    radius = radius * 1.1f,
                )
            }
            drawCircle(brush = fill, radius = radius, center = center)
            drawCircle(
                color = if (active) Color(0x33FFFFFF) else palette.brandBorder,
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
            if (connecting) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, palette.brand, Color.Transparent)),
                    startAngle = rotation,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = if (active) "Отключить VPN" else "Подключить VPN",
            tint = if (active || error) Color.White else palette.brand,
            modifier = Modifier.size(52.dp),
        )
    }
}
