package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.theme.JopesColors

@Composable
fun PingSparkline(
    samples: List<Int>,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 24.dp,
    width: Dp = 72.dp,
) {
    if (samples.size < 2) {
        Canvas(modifier = modifier.size(width, height)) {
            drawLine(
                color = JopesColors.Outline,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        return
    }
    val visible = samples.takeLast(20)
    val minValue = visible.minOrNull() ?: 0
    val maxValue = visible.maxOrNull() ?: 1
    val span = (maxValue - minValue).coerceAtLeast(10).toFloat()
    Canvas(modifier = modifier.size(width, height)) {
        val step = size.width / (visible.size - 1).coerceAtLeast(1)
        val path = Path()
        visible.forEachIndexed { index, value ->
            val normalized = ((value - minValue) / span).coerceIn(0f, 1f)
            val x = index * step
            val y = size.height - 3.dp.toPx() - normalized * (size.height - 6.dp.toPx())
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        val last = visible.last()
        val lastNormalized = ((last - minValue) / span).coerceIn(0f, 1f)
        drawCircle(
            color = color,
            radius = 2.5.dp.toPx(),
            center = Offset(size.width, size.height - 3.dp.toPx() - lastNormalized * (size.height - 6.dp.toPx())),
        )
    }
}
