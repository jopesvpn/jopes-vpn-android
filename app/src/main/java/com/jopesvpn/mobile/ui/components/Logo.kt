package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.theme.JopesColors

private val bars = listOf(
    floatArrayOf(254f, 269.831f),
    floatArrayOf(285.661f, 301.492f),
    floatArrayOf(317.323f, 364.815f),
    floatArrayOf(412.307f, 459.799f),
    floatArrayOf(475.63f, 491.461f),
    floatArrayOf(507.539f, 523.37f),
    floatArrayOf(570.862f, 618.354f),
    floatArrayOf(634.185f, 650.016f),
    floatArrayOf(665.846f, 681.677f),
    floatArrayOf(697.508f, 745f),
)

@Composable
fun JopesLogo(
    modifier: Modifier = Modifier,
    tint: Color = JopesColors.TextPrimary,
    size: androidx.compose.ui.unit.Dp = 28.dp,
) {
    val color = tint
    Canvas(modifier = modifier.size(size)) {
        val scale = this.size.width / 1000f
        val top = 344f * scale
        val height = (655.338f - 344f) * scale
        for (bar in bars) {
            drawRect(
                color = color,
                topLeft = Offset(bar[0] * scale, top),
                size = Size((bar[1] - bar[0]) * scale, height),
            )
        }
    }
}
