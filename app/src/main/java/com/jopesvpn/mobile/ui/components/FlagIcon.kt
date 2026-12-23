package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.countryCode
import com.jopesvpn.subscription.countryCodes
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

private val TopLeftHalf = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(0f, size.height)
    close()
}

private val BottomRightHalf = GenericShape { size, _ ->
    moveTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
fun SplitFlag(
    first: String?,
    second: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val firstVector = remember(first) { first?.let { FlagKit.getFlag(it) } }
    val secondVector = remember(second) { second?.let { FlagKit.getFlag(it) } }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF222227)),
        contentAlignment = Alignment.Center,
    ) {
        if (firstVector != null) {
            Box(modifier = Modifier.fillMaxSize().clip(TopLeftHalf)) {
                Image(
                    imageVector = firstVector,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (secondVector != null) {
            Box(modifier = Modifier.fillMaxSize().clip(BottomRightHalf)) {
                Image(
                    imageVector = secondVector,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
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
    val codes = server.countryCodes()
    if (codes.size >= 2) {
        SplitFlag(first = codes[0], second = codes[1], size = size, modifier = modifier)
    } else {
        CircleFlag(code = server.countryCode(), size = size, modifier = modifier)
    }
}
