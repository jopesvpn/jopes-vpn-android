package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jopesvpn.mobile.ui.theme.JopesColors

@Composable
fun AccountAvatar(
    name: String?,
    avatarUrl: String?,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    var failed by remember(avatarUrl) { mutableStateOf(false) }
    val initial = name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "J"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(palette.brand, palette.brandPressed)
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!avatarUrl.isNullOrBlank() && !failed) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                onError = { failed = true },
                modifier = Modifier.size(size).clip(CircleShape),
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
