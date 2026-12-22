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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.ServerFlag
import com.jopesvpn.mobile.ui.components.ServerSkeletonList
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.subscription.ServerFilter
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel

private val filters = listOf("Все", "Быстрые", "Швеция", "Россия")

@Composable
fun ServersScreen(
    state: AppUiState,
    glass: GlassState,
    onSelect: (Int) -> Unit,
    onPickFastest: () -> Unit,
    onRefreshPings: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Все") }
    val indexed = remember(state.servers) {
        state.servers.withIndex().map { it.index to it.value }
    }
    val filtered = remember(state.servers, query, filter, state.pings, state.pingUnreachable) {
        val searched = ServerFilter(state.servers).search(query)
        val pool = searched.mapIndexed { searchIndex, server ->
            val original = indexed.firstOrNull { it.second == server }?.first ?: searchIndex
            original to server
        }
        val selected = when (filter) {
            "Быстрые" -> pool.filter { (_, server) ->
                val ping = state.pings[server.name]
                ping != null && ping <= 150 && server.name !in state.pingUnreachable
            }
            "Швеция", "Россия" -> pool.filter { (_, server) ->
                server.name.contains(filter, ignoreCase = true) || server.country() == filter
            }
            else -> pool
        }
        selected.sortedWith(
            compareBy<Pair<Int, ServerProfile>>(
                { (_, server) -> server.name in state.pingUnreachable || !isGreenPing(state.pings[server.name]) },
                { (_, server) -> state.pings[server.name] ?: Int.MAX_VALUE },
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Выбор сервера",
                style = MaterialTheme.typography.headlineMedium,
                color = JopesColors.TextPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Авто",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = JopesColors.AccentStart,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(JopesColors.SurfaceRaised)
                        .clickable(onClick = onPickFastest)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(JopesColors.SurfaceRaised)
                        .clickable(enabled = !state.pingRefreshing, onClick = onRefreshPings),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.pingRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = JopesColors.AccentStart,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Обновить пинг",
                            tint = JopesColors.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        SearchField(value = query, onValueChange = { query = it })
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEach { item ->
                FilterChip(
                    label = item,
                    selected = filter == item,
                    onClick = { filter = item },
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        val error = state.error
        when {
            state.loading && state.servers.isEmpty() -> ServerSkeletonList()
            state.servers.isEmpty() -> EmptyState(
                text = error ?: "Серверов пока нет",
                onRetry = onRefresh,
            )
            filtered.isEmpty() -> EmptyState(text = "Ничего не найдено", onRetry = null)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { _, pair -> "${pair.second.name}|${pair.second.address}|${pair.second.port}" },
                    contentType = { _, pair -> pair.second.protocol },
                ) { index, pair ->
                    val (originalIndex, server) = pair
                    ServerCard(
                        server = server,
                        selected = originalIndex == state.selectedServer,
                        ping = state.pings[server.name],
                        unreachable = server.name in state.pingUnreachable,
                        index = index,
                        onClick = { onSelect(originalIndex) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Color(0xFF141416))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = JopesColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.size(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = "Поиск страны или города",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JopesColors.TextSecondary,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = JopesColors.TextPrimary),
                cursorBrush = SolidColor(JopesColors.AccentStart),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Очистить",
                tint = JopesColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onValueChange("") },
            )
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .height(38.dp)
            .testTag("filter:$label")
            .clip(shape)
            .background(if (selected) JopesColors.AccentDeepGradient else SolidColor(Color(0xFF1A1A1F)))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else JopesColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ServerCard(
    server: ServerProfile,
    selected: Boolean,
    ping: Int?,
    unreachable: Boolean,
    index: Int,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(18.dp)
    val pingColor = when {
        unreachable -> JopesColors.Error
        ping == null -> JopesColors.TextSecondary
        ping <= 80 -> JopesColors.Success
        ping <= 160 -> JopesColors.Warning
        else -> JopesColors.Error
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Color(0xFF1F1712) else JopesColors.Surface)
            .then(
                if (selected) Modifier.border(1.dp, JopesColors.AccentStart.copy(alpha = 0.45f), shape)
                else Modifier.border(1.dp, JopesColors.Outline, shape)
            )
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerFlag(
            server = server,
            size = 42.dp,
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = cardTitle(server, index),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = JopesColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = cardSubtitle(server, ping, unreachable),
                style = TabularNumbers.merge(MaterialTheme.typography.bodySmall.copy(color = JopesColors.TextSecondary)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(pingColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(pingColor),
                )
            }
        }
    }
}

private fun isGreenPing(ping: Int?): Boolean = ping != null && ping <= 150

private fun cardTitle(server: ServerProfile, index: Int): String {
    val base = server.country()
    val suffix = if (index == 0) " #1" else ""
    return base + suffix
}

private fun cardSubtitle(server: ServerProfile, ping: Int?, unreachable: Boolean): String {
    val protocol = server.protocolLabel()
    return when {
        unreachable -> "$protocol · нет ответа"
        ping != null -> "$protocol · $ping мс"
        else -> "$protocol · проверка…"
    }
}

@Composable
private fun EmptyState(text: String, onRetry: (() -> Unit)?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = JopesColors.TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Повторить",
                style = MaterialTheme.typography.labelLarge,
                color = JopesColors.AccentStart,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
