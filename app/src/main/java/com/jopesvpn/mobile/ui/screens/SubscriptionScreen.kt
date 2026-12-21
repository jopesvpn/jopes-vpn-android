package com.jopesvpn.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.SkeletonBox
import com.jopesvpn.mobile.ui.daysUntil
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
import kotlinx.coroutines.launch

@Composable
fun SubscriptionScreen(
    state: AppUiState,
    glass: GlassState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sub = state.subscription
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val botUrl = state.botUrl ?: sub?.botUrl

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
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
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Подписка",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JopesColors.TextPrimary,
                )
                Text(
                    text = "Тариф, трафик и продление",
                    style = MaterialTheme.typography.bodySmall,
                    color = JopesColors.TextSecondary,
                )
            }
            if (sub != null) {
                StatusPill(sub.status)
            }
        }
        Spacer(Modifier.height(20.dp))

        if (sub == null) {
            if (state.loading) {
                SkeletonBox(Modifier.fillMaxWidth().height(180.dp))
                Spacer(Modifier.height(14.dp))
                SkeletonBox(Modifier.fillMaxWidth().height(120.dp))
            } else {
                EmptySubscription(state.error)
            }
        } else {
            PlanHeroCard(sub, glass)
            Spacer(Modifier.height(12.dp))
            val limit = sub.limitBytes
            if (limit != null && limit > 0) {
                TrafficCard(sub)
                Spacer(Modifier.height(12.dp))
            }
            QuickActions(
                sub = sub,
                botUrl = botUrl,
                refreshing = state.refreshing,
                copied = copied,
                onCopy = {
                    val url = sub.url
                    if (!url.isNullOrBlank()) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Jopes VPN", url))
                        scope.launch {
                            copied = true
                            kotlinx.coroutines.delay(1600)
                            copied = false
                        }
                    }
                },
                onOpenBot = {
                    botUrl?.let { openUrl(context, it) }
                },
                onRefresh = onRefresh,
            )
            Spacer(Modifier.height(24.dp))
            val purchasable = sub.purchasablePlans.toSet()
            val plans = state.plans.filter { plan -> plan.terms.isNotEmpty() && (purchasable.isEmpty() || plan.code in purchasable) }
            Text(
                text = "ПРОДЛЕНИЕ",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = JopesColors.TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
            if (plans.isEmpty()) {
                Text(
                    text = if (botUrl != null) "Актуальные тарифы доступны в боте." else "Тарифы временно недоступны.",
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
        Spacer(Modifier.height(24.dp))
    }
}

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun StatusPill(status: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(JopesColors.SurfaceRaised)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(statusColor(status))
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = statusLabel(status),
            style = MaterialTheme.typography.labelSmall,
            color = JopesColors.TextPrimary,
        )
    }
}

@Composable
private fun EmptySubscription(error: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(JopesColors.Surface)
            .padding(20.dp),
    ) {
        Text(
            text = "Нет данных подписки",
            style = MaterialTheme.typography.titleMedium,
            color = JopesColors.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = error ?: "Обнови подписку, чтобы загрузить актуальные данные.",
            style = MaterialTheme.typography.bodySmall,
            color = JopesColors.TextSecondary,
        )
    }
}

@Composable
private fun PlanHeroCard(sub: MobileWire.SubscriptionDto, glass: GlassState) {
    val daysLeft = daysUntil(sub.expiresAt)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(glass, RoundedCornerShape(24.dp), blurRadius = 22.dp)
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
                if (sub.tag.isNotBlank()) {
                    Text(
                        text = sub.tag,
                        style = MaterialTheme.typography.bodySmall,
                        color = JopesColors.TextSecondary,
                        maxLines = 1,
                    )
                }
            }
            if (daysLeft != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = daysLeft.toString(),
                        style = TabularNumbers.merge(
                            MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        ),
                        color = if (daysLeft <= 3) JopesColors.Warning else JopesColors.AccentStart,
                    )
                    Text(
                        text = daysWord(daysLeft),
                        style = MaterialTheme.typography.labelSmall,
                        color = JopesColors.TextSecondary,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroStat(
                label = "Окончание",
                value = formatExpiry(sub.expiresAt) ?: "—",
                modifier = Modifier.weight(1f),
            )
            sub.deviceLimit?.let { limit ->
                HeroStat(
                    label = "Устройств",
                    value = limit.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
            sub.lastSeen?.let { last ->
                formatExpiry(last)?.let { formatted ->
                    HeroStat(
                        label = "Активность",
                        value = formatted,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun daysWord(days: Int): String {
    val mod10 = days % 10
    val mod100 = days % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "день"
        mod10 in 2..4 && mod100 !in 12..14 -> "дня"
        else -> "дней"
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = JopesColors.TextSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)),
            color = JopesColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TrafficCard(sub: MobileWire.SubscriptionDto) {
    val limit = sub.limitBytes ?: return
    if (limit <= 0) return
    val used = sub.usedBytes.coerceIn(0, limit)
    val remaining = (limit - used).coerceAtLeast(0)
    val fraction = (used.toFloat() / limit).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "trafficFraction",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(JopesColors.Surface)
            .border(1.dp, JopesColors.Outline, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text(
                    text = "Осталось трафика",
                    style = MaterialTheme.typography.labelMedium,
                    color = JopesColors.TextSecondary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatBytes(remaining),
                    style = TabularNumbers.merge(
                        MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    ),
                    color = if (fraction > 0.9f) JopesColors.Error else JopesColors.TextPrimary,
                )
            }
            Text(
                text = "${formatBytes(used)} из ${formatBytes(limit)}",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                color = JopesColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(JopesColors.SurfaceRaised)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated.coerceAtLeast(if (used > 0) 0.015f else 0f))
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (fraction > 0.9f) SolidColor(JopesColors.Error) else JopesColors.AccentGradient)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${(fraction * 100).toInt()}% использовано",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                color = JopesColors.TextSecondary,
            )
            Text(
                text = "Лимит ${formatBytes(limit)}",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                color = JopesColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun QuickActions(
    sub: MobileWire.SubscriptionDto,
    botUrl: String?,
    refreshing: Boolean,
    copied: Boolean,
    onCopy: () -> Unit,
    onOpenBot: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ActionTile(
            icon = Icons.Rounded.ContentCopy,
            label = if (copied) "Скопировано" else "Копировать ссылку",
            enabled = !sub.url.isNullOrBlank() && !copied,
            onClick = onCopy,
            modifier = Modifier.weight(1f),
            highlight = copied,
        )
        ActionTile(
            icon = Icons.Rounded.OpenInNew,
            label = "Продлить",
            enabled = botUrl != null,
            onClick = onOpenBot,
            modifier = Modifier.weight(1f),
            primary = true,
        )
        ActionTile(
            icon = Icons.Rounded.Refresh,
            label = if (refreshing) "Обновление…" else "Обновить",
            enabled = !refreshing,
            onClick = onRefresh,
            modifier = Modifier.weight(1f),
            loading = refreshing,
        )
    }
}

@Composable
private fun ActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    highlight: Boolean = false,
    loading: Boolean = false,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .animateContentSize(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
            .clip(shape)
            .background(
                when {
                    primary -> JopesColors.AccentDeepGradient
                    highlight -> SolidColor(JopesColors.Success.copy(alpha = 0.18f))
                    else -> SolidColor(JopesColors.Surface)
                }
            )
            .then(
                if (primary || highlight) Modifier else Modifier.border(1.dp, JopesColors.Outline, shape)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = JopesColors.TextSecondary,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    primary -> Color.White
                    highlight -> JopesColors.Success
                    enabled -> JopesColors.AccentStart
                    else -> JopesColors.TextSecondary.copy(alpha = 0.5f)
                },
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                primary -> Color.White
                highlight -> JopesColors.Success
                enabled -> JopesColors.TextPrimary
                else -> JopesColors.TextSecondary
            },
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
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
            }
            plan.trafficGb?.let { gb ->
                Text(
                    text = if (gb <= 0) "Безлимит" else "$gb ГБ",
                    style = MaterialTheme.typography.labelSmall,
                    color = JopesColors.AccentStart,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(JopesColors.SurfaceRaised)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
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
