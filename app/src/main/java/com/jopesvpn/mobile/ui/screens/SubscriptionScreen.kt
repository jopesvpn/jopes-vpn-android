package com.jopesvpn.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.SkeletonBox
import com.jopesvpn.mobile.ui.formatBytes
import com.jopesvpn.mobile.ui.formatExpiry
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.formatRub
import com.jopesvpn.mobile.ui.statusColor
import com.jopesvpn.mobile.ui.statusLabel
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.network.MobileWire

@Composable
fun SubscriptionScreen(
    state: AppUiState,
    glass: GlassState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sub = state.subscription
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .glass(glass, CircleShape, blurRadius = 16.dp)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    tint = JopesColors.TextPrimary,
                )
            }
            Spacer(Modifier.size(12.dp))
            Text(
                text = "Подписка",
                style = MaterialTheme.typography.headlineMedium,
                color = JopesColors.TextPrimary,
            )
        }
        Spacer(Modifier.height(20.dp))

        if (sub == null) {
            if (state.loading) {
                SkeletonBox(Modifier.fillMaxWidth().height(170.dp))
                Spacer(Modifier.height(14.dp))
                SkeletonBox(Modifier.fillMaxWidth().height(120.dp))
            } else {
                Text(
                    text = state.error ?: "Нет данных подписки",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JopesColors.TextSecondary,
                )
            }
        } else {
            SubscriptionCard(sub, glass)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Продление",
                style = MaterialTheme.typography.labelMedium,
                color = JopesColors.TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            val purchasable = sub.purchasablePlans.toSet()
            val plans = state.plans.filter { plan -> plan.terms.isNotEmpty() && (purchasable.isEmpty() || plan.code in purchasable) }
            if (plans.isEmpty()) {
                Text(
                    text = if (sub.botUrl != null) "Актуальные тарифы доступны в боте." else "Тарифы временно недоступны.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JopesColors.TextSecondary,
                )
            } else {
                plans.forEach { plan ->
                    PlanCard(plan, glass)
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        val error = state.error
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = JopesColors.Error,
            )
        }

        Spacer(Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(JopesColors.SurfaceRaised)
                .clickable(enabled = !state.refreshing, onClick = onRefresh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (state.refreshing) "Обновляем…" else "Обновить подписку",
                style = MaterialTheme.typography.labelLarge,
                color = JopesColors.TextPrimary,
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SubscriptionCard(sub: MobileWire.SubscriptionDto, glass: GlassState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(glass, RoundedCornerShape(24.dp), blurRadius = 20.dp)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = formatPlanTitle(sub.title).ifBlank { "Подписка" },
                    style = MaterialTheme.typography.titleLarge,
                    color = JopesColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sub.tag,
                    style = MaterialTheme.typography.bodySmall,
                    color = JopesColors.TextSecondary,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(JopesColors.SurfaceRaised)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor(sub.status))
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = statusLabel(sub.status),
                    style = MaterialTheme.typography.labelSmall,
                    color = JopesColors.TextPrimary,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        val limit = sub.limitBytes
        val used = sub.usedBytes
        val remaining = if (limit != null && limit > 0) (limit - used).coerceAtLeast(0) else null
        val fraction = if (limit != null && limit > 0) (used.toFloat() / limit).coerceIn(0f, 1f) else 0f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Трафик", style = MaterialTheme.typography.labelMedium, color = JopesColors.TextSecondary)
            Text(
                text = if (limit != null) "${formatBytes(used)} / ${formatBytes(limit)}" else formatBytes(used),
                style = TabularNumbers.merge(MaterialTheme.typography.labelMedium.copy(color = JopesColors.TextPrimary)),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(JopesColors.SurfaceRaised)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (limit == null) 0f else fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(JopesColors.AccentGradient),
            )
        }
        if (remaining != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Осталось ${formatBytes(remaining)}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = JopesColors.TextPrimary,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("Окончание", style = MaterialTheme.typography.labelSmall, color = JopesColors.TextSecondary)
                Text(
                    text = formatExpiry(sub.expiresAt) ?: "—",
                    style = TabularNumbers.merge(MaterialTheme.typography.bodyMedium),
                    color = JopesColors.TextPrimary,
                )
            }
            if (sub.deviceLimit != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("Устройств", style = MaterialTheme.typography.labelSmall, color = JopesColors.TextSecondary)
                    Text(
                        text = sub.deviceLimit.toString(),
                        style = TabularNumbers.merge(MaterialTheme.typography.bodyMedium),
                        color = JopesColors.TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanCard(plan: MobileWire.PlanDto, glass: GlassState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(glass, RoundedCornerShape(20.dp), blurRadius = 18.dp)
            .padding(16.dp),
    ) {
        Text(
            text = formatPlanTitle(plan.title),
            style = MaterialTheme.typography.titleMedium,
            color = JopesColors.TextPrimary,
        )
        if (plan.description.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = plan.description,
                style = MaterialTheme.typography.bodySmall,
                color = JopesColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        plan.terms.take(3).forEachIndexed { index, term ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(JopesColors.SurfaceRaised)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${term.days} дн.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JopesColors.TextPrimary,
                )
                Text(
                    text = formatRub(term.rub),
                    style = TabularNumbers.merge(MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)),
                    color = JopesColors.AccentStart,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Оформление и оплата — в Telegram-боте",
            style = MaterialTheme.typography.labelSmall,
            color = JopesColors.TextSecondary,
        )
    }
}
