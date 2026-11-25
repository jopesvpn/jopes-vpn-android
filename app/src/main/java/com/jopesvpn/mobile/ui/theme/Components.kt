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

fun Modifier.glass(
    glass: GlassState?,
    shape: Shape,
    fallbackColor: Color = JopesColors.SurfaceRaised.copy(alpha = 0.78f),
    blurRadius: Dp = 20.dp,
): Modifier {
    val base = this
    if (glass == null || !glass.blurEnabled) {
        return base
            .clip(shape)
            .background(fallbackColor)
            .glassBorder(shape)
    }
    val style = HazeStyle(
        backgroundColor = JopesColors.SurfaceRaised.copy(alpha = 0.78f),
        tint = HazeTint(JopesColors.SurfaceRaised.copy(alpha = 0.78f)),
        blurRadius = blurRadius,
        noiseFactor = 0f,
        fallbackTint = HazeTint(fallbackColor),
    )
    return base
        .clip(shape)
        .hazeEffect(glass.haze, style)
        .glassBorder(shape)
}

fun Modifier.glassBorder(shape: Shape, width: Dp = 1.dp): Modifier = border(
    width = width,
    brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.14f),
        1f to Color.White.copy(alpha = 0.04f),
    ),
    shape = shape,
)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
        color = JopesColors.TextSecondary,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
fun GlassCard(
    glass: GlassState?,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glass(glass, shape)
            .padding(contentPadding),
    ) {
        content()
    }
}
