package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.theme.JopesColors

@Composable
fun JopesLogo(
    modifier: Modifier = Modifier,
    tint: Color = JopesColors.AccentStart,
    size: androidx.compose.ui.unit.Dp = 28.dp,
) {
    val ink = JopesColors.AccentInk
    val pressed = JopesColors.palette.brandPressed
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.20f)
            lineTo(w * 0.90f, h * 0.50f)
            cubicTo(w * 0.90f, h * 0.72f, w * 0.74f, h * 0.86f, w * 0.50f, h * 0.95f)
            cubicTo(w * 0.26f, h * 0.86f, w * 0.10f, h * 0.72f, w * 0.10f, h * 0.50f)
            lineTo(w * 0.10f, h * 0.20f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.linearGradient(listOf(tint, pressed)),
        )
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.24f)
            lineTo(w * 0.34f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.43f, h * 0.77f)
            lineTo(w * 0.67f, h * 0.45f)
            lineTo(w * 0.52f, h * 0.45f)
            close()
        }
        drawPath(path = bolt, color = ink)
    }
}
