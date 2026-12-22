package com.jopesvpn.mobile.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.shadow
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
import com.jopesvpn.subscription.protocolLabel
import com.jopesvpn.subscription.shortName
import kotlinx.coroutines.flow.distinctUntilChanged

private val CardWidth = 236.dp
private val CardGap = 12.dp

@Composable
fun LocationCarousel(
    servers: List<ServerProfile>,
    selectedIndex: Int,
    connectedName: String?,
    pings: Map<String, Int?>,
    unreachable: Set<String> = emptySet(),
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
                ping = pings[server.name],
                unreachable = server.name in unreachable,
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
    ping: Int?,
    unreachable: Boolean,
    downMbps: Double,
    upMbps: Double,
    distanceFraction: Float,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val textColor by animateColorAsState(if (active) Color.White else JopesColors.TextPrimary, tween(200), label = "cardText")
    val secondaryColor by animateColorAsState(
        if (active) Color.White.copy(alpha = 0.82f) else JopesColors.TextSecondary,
        tween(200),
        label = "cardSecondary",
    )
    val elevation by animateDpAsState(if (active) 10.dp else 0.dp, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow), label = "cardElevation")
    val pingColor = when {
        unreachable -> JopesColors.Error
        ping == null -> JopesColors.TextSecondary
        ping <= 80 -> JopesColors.Success
        ping <= 160 -> JopesColors.Warning
        else -> JopesColors.Error
    }
    val showLive = active && (downMbps > 0.0 || upMbps > 0.0)
    Column(
        modifier = Modifier
            .width(CardWidth)
            .shadow(elevation, RoundedCornerShape(24.dp), clip = false)
            .graphicsLayer {
                val scaleFactor = 1f - 0.06f * distanceFraction
                scaleX = scaleFactor
                scaleY = scaleFactor
                alpha = 1f - 0.42f * distanceFraction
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
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0x33FFFFFF) else JopesColors.Surface),
                contentAlignment = Alignment.Center,
            ) {
                ServerFlag(server = server, size = 34.dp)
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
                    text = "${server.protocolLabel()} · ${server.shortName()}",
                    color = secondaryColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) Color(0x2E000000) else JopesColors.Surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (active) Color.White else pingColor)
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    text = when {
                        unreachable -> "Нет ответа"
                        ping != null -> "$ping мс"
                        else -> "Пинг…"
                    },
                    style = TabularNumbers.merge(
                        androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    ),
                    color = if (active) Color.White else pingColor,
                    maxLines = 1,
                )
            }
            if (showLive) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricText(
                        text = "↓ ${formatMbps(downMbps)}",
                        color = if (active) textColor else JopesColors.TextSecondary,
                    )
                    MetricText(
                        text = "↑ ${formatMbps(upMbps)}",
                        color = if (active) textColor else JopesColors.TextSecondary,
                    )
                }
            } else if (!active) {
                Text(
                    text = "Выбрать",
                    style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = JopesColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun MetricText(text: String, color: Color) {
    Text(
        text = text,
        style = TabularNumbers.merge(androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)),
        color = color,
        maxLines = 1,
    )
}
