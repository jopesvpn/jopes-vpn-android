package com.jopesvpn.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.formatMbps
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.flagEmoji
import com.jopesvpn.subscription.protocolLabel
import kotlinx.coroutines.flow.distinctUntilChanged

private val CardWidth = 212.dp
private val CardGap = 12.dp

@Composable
fun LocationCarousel(
    servers: List<ServerProfile>,
    selectedIndex: Int,
    connectedName: String?,
    downMbps: Double,
    upMbps: Double,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val sidePadding = remember(configuration.screenWidthDp, density) {
        with(density) { (((configuration.screenWidthDp.dp - CardWidth) / 2).coerceAtLeast(20.dp)).toPx() }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0),
    )
    val fling = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                if (index != selectedIndex && index in servers.indices) onSelect(index)
            }
    }

    LazyRow(
        state = listState,
        flingBehavior = fling,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = with(density) { sidePadding.toDp() }),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        itemsIndexed(
            items = servers,
            key = { _, server -> "${server.name}|${server.address}|${server.port}" },
            contentType = { _, server -> server.protocol },
        ) { index, server ->
            val isActive = index == selectedIndex
            val isConnected = connectedName == server.name
            val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            val viewportCenter = (listState.layoutInfo.viewportStartOffset + listState.layoutInfo.viewportEndOffset) / 2f
            val distanceFraction = if (itemInfo == null) 0f else {
                val itemCenter = itemInfo.offset + itemInfo.size / 2f
                (kotlin.math.abs(itemCenter - viewportCenter) / itemInfo.size.coerceAtLeast(1)).coerceIn(0f, 1f)
            }
            LocationCard(
                server = server,
                active = isActive || isConnected,
                connected = isConnected,
                downMbps = downMbps,
                upMbps = upMbps,
                distanceFraction = distanceFraction,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun LocationCard(
    server: ServerProfile,
    active: Boolean,
    connected: Boolean,
    downMbps: Double,
    upMbps: Double,
    distanceFraction: Float,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val textColor = if (active) Color.White else JopesColors.TextPrimary
    val secondaryColor = if (active) Color.White.copy(alpha = 0.82f) else JopesColors.TextSecondary
    Column(
        modifier = Modifier
            .width(CardWidth)
            .graphicsLayer {
                val scale = 1f - 0.07f * distanceFraction
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.4f * distanceFraction
            }
            .clip(shape)
            .then(
                if (active) Modifier.background(JopesColors.AccentDeepGradient)
                else Modifier.background(JopesColors.SurfaceRaised)
            )
            .then(
                if (active) Modifier else Modifier.border(1.dp, JopesColors.Outline, shape)
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) Color(0x33FFFFFF) else JopesColors.Outline)
                    .padding(8.dp),
            ) {
                Text(server.flagEmoji(), fontSize = 20.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = server.country(),
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = server.protocolLabel(),
                    color = secondaryColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            MetricText(
                text = "↓ ${formatMbps(if (active) downMbps else 0.0)}",
                color = if (active) textColor else JopesColors.TextSecondary,
            )
            MetricText(
                text = "↑ ${formatMbps(if (active) upMbps else 0.0)}",
                color = if (active) textColor else JopesColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun MetricText(text: String, color: Color) {
    Text(
        text = text,
        style = TabularNumbers.merge(androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)),
        color = color,
        maxLines = 1,
    )
}
