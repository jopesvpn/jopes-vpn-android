package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.countryCode
import dev.carlsen.flagkit.FlagKit

@Composable
fun CircleFlag(
    code: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val vector = remember(code) { code?.let { FlagKit.getFlag(it) } }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF222227)),
        contentAlignment = Alignment.Center,
    ) {
        if (vector != null) {
            Image(
                imageVector = vector,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = this.size.minDimension / 2f
                drawCircle(color = Color(0xFF3A3A40), radius = radius, center = Offset(this.size.width / 2f, this.size.height / 2f))
                drawCircle(
                    color = Color(0xFF8E8E93),
                    radius = radius - 3.dp.toPx(),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
    }
}

@Composable
fun ServerFlag(
    server: ServerProfile,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    CircleFlag(code = server.countryCode(), size = size, modifier = modifier)
}
