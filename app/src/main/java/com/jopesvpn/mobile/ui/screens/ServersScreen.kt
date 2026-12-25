package com.jopesvpn.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.width
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.PING_GOOD_MAX_MS
import com.jopesvpn.mobile.ui.components.PulseDot
import com.jopesvpn.mobile.ui.components.ServerFlag
import com.jopesvpn.mobile.ui.components.ServerSkeletonList
import com.jopesvpn.mobile.ui.components.pingStatusColor
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.subscription.ServerFilter
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import com.jopesvpn.subscription.roleBadge
import com.jopesvpn.subscription.uniqueDisplayName
import com.jopesvpn.subscription.isBridge
import com.jopesvpn.subscription.bridgeTitle

private val baseFilters = listOf("Все", "Избранные", "Быстрые", "Мосты")

@Composable
fun ServersScreen(
    state: AppUiState,
    onSelect: (Int) -> Unit,
    onRefreshPings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSpeed: () -> Unit,
    onPickFastest: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    val haptic = LocalHapticFeedback.current
    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(baseFilters.first()) }
    var collapsed by remember { mutableStateOf<Set<String>?>(null) }
    var infoVisible by remember { mutableStateOf(false) }
    val favorites = state.preferences.favorites
    val indexed = remember(state.servers) { state.servers.withIndex().map { it.index to it.value } }
    val countries = remember(state.servers) {
        state.servers.map { it.country() }.distinct().sorted()
    }
    val occurrences = remember(state.servers) {
        val counters = mutableMapOf<String, Int>()
        state.servers.map { server ->
            val base = server.country()
            val next = (counters[base] ?: 0) + 1
            counters[base] = next
            next
        }
    }
    val totals = remember(state.servers) {
        state.servers.groupingBy { it.country() }.eachCount()
    }
    val groupKeys = remember(state.servers) {
        state.servers.map { if (it.isBridge()) "Мосты" else it.country() }.distinct()
    }
    val collapsedKeys = collapsed ?: groupKeys.toSet()
    val filtered = remember(state.servers, query, state.pings, state.pingUnreachable, favorites, activeFilter) {
        val searched = ServerFilter(state.servers).search(query)
        val pool = searched.mapNotNull { server ->
            indexed.firstOrNull { it.second == server }?.let { it.first to server }
        }.filter { (_, server) ->
            when (activeFilter) {
                "Избранные" -> server.id in favorites
                "Быстрые" -> isGreenPing(state.pings[server.name]) && server.name !in state.pingUnreachable
                "Мосты" -> server.isBridge()
                else -> true
            }
        }
        val selected = pool
        selected.sortedWith(
            compareBy<Pair<Int, ServerProfile>>(
                { (_, server) -> server.name in state.pingUnreachable || !isGreenPing(state.pings[server.name]) },
                { (_, server) -> state.pings[server.name] ?: Int.MAX_VALUE },
            )
        )
    }
    val fastestIndex = remember(state.servers, state.pings, state.pingUnreachable) {
        state.servers.withIndex()
            .filter { (_, server) -> state.pings[server.name] != null && server.name !in state.pingUnreachable }
            .minByOrNull { (_, server) -> state.pings[server.name] ?: Int.MAX_VALUE }
            ?.index
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.brand.copy(alpha = 0.12f), palette.background.copy(alpha = 0f)),
                        center = Offset(size.width / 2f, size.height * 0.15f),
                        radius = size.width,
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Серверы",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.surface1.copy(alpha = 0.72f))
                        .clickable(onClick = onOpenSpeed),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = "Тест скорости", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.surface1.copy(alpha = 0.72f))
                        .clickable(enabled = !state.pingRefreshing, onClick = onRefreshPings),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.pingRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.brand)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Обновить пинг", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.surface1.copy(alpha = 0.72f))
                        .clickable(onClick = onRefresh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Обновить подписку", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SearchField(value = query, onValueChange = { query = it })
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            baseFilters.forEach { label ->
                FilterChip(
                    label = label,
                    selected = activeFilter == label,
                    onClick = { activeFilter = label },
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        val error = state.error
        when {
            state.loading && state.servers.isEmpty() -> ServerSkeletonList()
            state.servers.isEmpty() -> EmptyState(text = error ?: "Серверов пока нет", onRetry = onRefresh)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (error != null) {
                    item(key = "stale-error") {
                        StaleSubscriptionBanner(error = error, refreshing = state.refreshing, onRetry = onRefresh)
                    }
                }
                item(key = "auto") {
                    AutoSelectCard(
                        fastestIndex = fastestIndex,
                        servers = state.servers,
                        pings = state.pings,
                        totals = totals,
                        selected = fastestIndex != null && fastestIndex == state.selectedServer,
                        onClick = onPickFastest,
                    )
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(text = "Ничего не найдено", onRetry = null)
                    }
                }
                run {
                    val groups = filtered.groupBy { pair -> if (pair.second.isBridge()) "Мосты" else pair.second.country() }
                    groups.forEach { (country, list) ->
                        val expanded = country !in collapsedKeys
                        item(key = "group:$country") {
                            CountryHeader(
                                country = country,
                                servers = list,
                                pings = state.pings,
                                unreachable = state.pingUnreachable,
                                expanded = expanded,
                                onClick = {
                                    collapsed = if (expanded) collapsedKeys + country else collapsedKeys - country
                                },
                            )
                        }
                        if (expanded) {
                            itemsIndexed(
                                items = list,
                                key = { _, pair -> "${pair.second.name}|${pair.second.address}|${pair.second.port}" },
                                contentType = { _, pair -> pair.second.protocol },
                            ) { _, pair ->
                                val (originalIndex, server) = pair
                                val displayTitle = if (server.isBridge()) server.bridgeTitle() else server.country()
                                ServerCard(
                                    server = server,
                                    title = displayTitle,
                                    selected = originalIndex == state.selectedServer,
                                    ping = state.pings[server.name],
                                    unreachable = server.name in state.pingUnreachable,
                                    favorite = server.id in favorites,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(originalIndex)
                                    },
                                    onToggleFavorite = { onToggleFavorite(server.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaleSubscriptionBanner(error: String, refreshing: Boolean, onRetry: () -> Unit) {
    val palette = JopesColors.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.warning.copy(alpha = 0.14f))
            .border(1.dp, palette.warning.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = error,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (refreshing) "…" else "Повторить",
            style = MaterialTheme.typography.labelMedium,
            color = palette.brand,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !refreshing, onClick = onRetry)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(palette.surface1)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = "Поиск страны, протокола или номера…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(palette.brand),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Очистить",
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp).clickable { onValueChange("") },
            )
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .height(36.dp)
            .testTag("filter:$label")
            .clip(shape)
            .background(if (selected) palette.brandTint else palette.surface1)
            .border(1.dp, if (selected) palette.brandBorder else palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.brand else palette.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun AutoSelectCard(
    fastestIndex: Int?,
    servers: List<ServerProfile>,
    pings: Map<String, Int?>,
    totals: Map<String, Int>,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(16.dp)
    val fastest = fastestIndex?.let { servers.getOrNull(it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface1)
            .border(1.5.dp, if (selected) palette.brand else palette.border, shape)
            .clickable(enabled = fastestIndex != null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Star, null, tint = palette.brand, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Автовыбор (Рекомендуем)",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
            )
            Text(
                text = if (fastest != null) "Сейчас: ${fastest.uniqueDisplayName(1, totals[fastest.country()] ?: 1)} · ${pings[fastest.name]} мс" else "Нет живых серверов",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Text(text = "Выбран", style = MaterialTheme.typography.labelSmall, color = palette.brand)
        }
    }
}

@Composable
private fun CountryHeader(
    country: String,
    servers: List<Pair<Int, ServerProfile>>,
    pings: Map<String, Int?>,
    unreachable: Set<String>,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val palette = JopesColors.palette
    val best = servers.mapNotNull { pings[it.second.name] }.minOrNull()
    val allUnreachable = servers.all { it.second.name in unreachable }
    val color = pingStatusColor(best, allUnreachable)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerFlag(server = servers.first().second, size = 24.dp)
        Spacer(Modifier.size(8.dp))
        Text(
            text = country,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${servers.size} нод",
            style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
            color = palette.textTertiary,
        )
        Spacer(Modifier.size(8.dp))
        PulseDot(color = color, size = 10.dp, pulsing = false)
        Spacer(Modifier.size(4.dp))
        Text(
            text = best?.let { "$it мс" } ?: "—",
            style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
            color = color,
        )
        Spacer(Modifier.size(4.dp))
        val rotation by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (expanded) 90f else 0f,
            animationSpec = androidx.compose.animation.core.tween(200),
            label = "chevron",
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(18.dp).then(Modifier.graphicsLayer {
                rotationZ = rotation
            }),
        )
    }
}

@Composable
private fun ServerCard(
    server: ServerProfile,
    title: String,
    selected: Boolean,
    ping: Int?,
    unreachable: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(16.dp)
    val pingColor = pingStatusColor(ping, unreachable)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface1)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerFlag(server = server, size = 36.dp)
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${server.protocolLabel()} · ${server.roleBadge()}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = "В избранное",
            tint = if (favorite) palette.brand else palette.textTertiary,
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onToggleFavorite)
                .padding(2.dp),
        )
        Spacer(Modifier.size(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulseDot(color = pingColor, size = 10.dp, pulsing = ping != null && !unreachable)
                Spacer(Modifier.size(4.dp))
                Text(
                    text = when {
                        unreachable -> "Таймаут"
                        ping != null -> "$ping мс"
                        else -> "…"
                    },
                    style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)),
                    color = pingColor,
                    maxLines = 1,
                )
            }
            if (selected) {
                Text(text = "Авто", style = MaterialTheme.typography.labelSmall, color = palette.good)
            }
        }
    }
}

private fun isGreenPing(ping: Int?): Boolean = ping != null && ping < PING_GOOD_MAX_MS

@Composable
private fun EmptyState(text: String, onRetry: (() -> Unit)?) {
    val palette = JopesColors.palette
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Повторить",
                style = MaterialTheme.typography.labelLarge,
                color = palette.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
