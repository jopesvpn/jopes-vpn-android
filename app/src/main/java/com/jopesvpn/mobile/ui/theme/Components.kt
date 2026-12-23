package com.jopesvpn.mobile.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.rememberHazeState

@Stable
class GlassState internal constructor(
    val haze: HazeState,
    val blurEnabled: Boolean,
)

@Composable
fun rememberGlassState(blur: Boolean = true): GlassState {
    val blurEnabled = blur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val haze = rememberHazeState(blurEnabled)
    return remember(haze, blurEnabled) { GlassState(haze, blurEnabled) }
}

@Composable
fun Modifier.glass(
    glass: GlassState?,
    shape: Shape,
    blurRadius: Dp = 20.dp,
): Modifier {
    val palette = JopesColors.palette
    val base = this
    if (glass == null || !glass.blurEnabled) {
        return base
            .clip(shape)
            .background(palette.surface1.copy(alpha = 0.96f))
            .glassBorder(shape)
    }
    val style = HazeStyle(
        backgroundColor = palette.surface1.copy(alpha = 0.86f),
        tint = HazeTint(palette.surface1.copy(alpha = 0.86f)),
        blurRadius = blurRadius,
        noiseFactor = 0f,
        fallbackTint = HazeTint(palette.surface1.copy(alpha = 0.96f)),
    )
    return base
        .clip(shape)
        .hazeEffect(glass.haze, style)
        .glassBorder(shape)
}

@Composable
fun Modifier.glassBorder(shape: Shape, width: Dp = 1.dp): Modifier {
    val palette = JopesColors.palette
    return border(
        width = width,
        brush = Brush.verticalGradient(
            0f to palette.textPrimary.copy(alpha = 0.14f),
            1f to palette.textPrimary.copy(alpha = 0.04f),
        ),
        shape = shape,
    )
}
