package com.jopesvpn.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.components.SkeletonBox
import com.jopesvpn.mobile.ui.formatBytes
import com.jopesvpn.mobile.ui.formatExpiry
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.formatRub
import com.jopesvpn.mobile.ui.formatTimestamp
import com.jopesvpn.mobile.ui.daysUntil
import com.jopesvpn.mobile.ui.statusColor
import com.jopesvpn.mobile.ui.statusLabel
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.TabularNumbers
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.mobile.ui.theme.rememberGlassState
import com.jopesvpn.network.MobileWire
import kotlinx.coroutines.launch

@Composable
fun SubscriptionScreen(
    state: AppUiState,
    onRefresh: () -> Unit,
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    val sub = state.subscription
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = rememberGlassState()
    var copied by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var showPlans by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Тариф",
            style = MaterialTheme.typography.headlineMedium,
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Управление подпиской",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
        Spacer(Modifier.height(16.dp))

        if (sub == null) {
            if (state.loading) {
                SkeletonBox(Modifier.fillMaxWidth().height(170.dp))
                Spacer(Modifier.height(12.dp))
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
            val deviceLimit = sub.deviceLimit
            if (deviceLimit != null && deviceLimit > 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Лимит устройств: $deviceLimit",
                    style = TabularNumbers.merge(MaterialTheme.typography.labelMedium),
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            val plans = state.plans.filter { it.code in sub.purchasablePlans }
            if (plans.isNotEmpty()) {
                PrimaryButton(
                    text = "Продлить или сменить тариф",
                    onClick = { showPlans = true },
                )
                Spacer(Modifier.height(12.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryButton(
                    icon = { Icon(Icons.Rounded.QrCode2, null, tint = palette.brand, modifier = Modifier.size(18.dp)) },
                    text = "QR-код",
                    enabled = !sub.url.isNullOrBlank(),
                    onClick = { showQr = true },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    icon = {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = if (copied) palette.good else palette.brand,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    text = if (copied) "Скопировано" else "Ключ подписки",
                    enabled = !sub.url.isNullOrBlank() && !copied,
                    onClick = {
                        val url = sub.url ?: return@SecondaryButton
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Jopes VPN", url))
                        scope.launch {
                            copied = true
                            kotlinx.coroutines.delay(2000)
                            copied = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Обновлено: ${formatTimestamp(state.preferences.lastSubscriptionUpdatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !state.refreshing, onClick = onRefresh)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.refreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.brand)
                    } else {
                        Icon(Icons.Rounded.Refresh, null, tint = palette.brand, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = if (state.refreshing) "Обновление…" else "Обновить",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.brand,
                    )
                }
            }
            if (state.skippedNodes > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Обновлено: ${state.servers.size} нод (пропущено: ${state.skippedNodes})",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surface1)
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = "Помощь и продление",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "QR-код и ключ подписки подходят для подключения на других устройствах. Продление и смена тарифа — в боте поддержки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface2)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSupport),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = palette.brand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Открыть бота поддержки",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                    )
                }
            }
        }

        val error = state.error
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.danger.copy(alpha = 0.12f))
                    .border(1.dp, palette.danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(text = error, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                if (sub != null && state.servers.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Сохранённые серверы остались — можно подключаться.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    icon = {
                        if (state.refreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.brand)
                        } else {
                            Icon(Icons.Rounded.Refresh, null, tint = palette.brand, modifier = Modifier.size(16.dp))
                        }
                    },
                    text = if (state.refreshing) "Обновление…" else "Повторить",
                    enabled = !state.refreshing,
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(124.dp))
    }

    if (showQr && sub != null) {
        val url = sub.url
        Dialog(onDismissRequest = { showQr = false }) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surface1)
                    .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("QR-код подписки", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Spacer(Modifier.height(12.dp))
                val bitmap = remember(url) { url?.let { generateQr(it, 420) } }
                if (bitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "QR-код подписки",
                        modifier = Modifier.size(240.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Не показывайте код посторонним",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Закрыть",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.brand,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showQr = false }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (showPlans && sub != null) {
        val plans = state.plans.filter { it.code in sub.purchasablePlans }
        Dialog(onDismissRequest = { showPlans = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surface1)
                    .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                    .padding(18.dp),
            ) {
                Text("Тарифы", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Spacer(Modifier.height(12.dp))
                plans.forEach { plan ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface2)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = formatPlanTitle(plan.title).ifBlank { plan.code },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                        )
                        plan.description.takeIf { it.isNotBlank() }?.let {
                            Text(text = it, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        plan.terms.forEach { term ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${term.days} дн.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                )
                                Text(
                                    text = formatRub(term.rub),
                                    style = TabularNumbers.merge(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)),
                                    color = palette.textPrimary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    text = "Перейти в бота для оплаты",
                    onClick = {
                        showPlans = false
                        val bot = state.botUrl ?: "https://t.me/JopesVPNBot"
                        openUrl(context, bot)
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Закрыть",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showPlans = false }
                        .padding(vertical = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

private fun generateQr(content: String, size: Int): android.graphics.Bitmap? = runCatching {
    val hints = mapOf(
        com.google.zxing.EncodeHintType.MARGIN to 1,
        com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(content, com.google.zxing.BarcodeFormat.QR_CODE, size, size, hints)
    val pixels = IntArray(size * size)
    val black = android.graphics.Color.BLACK
    val white = android.graphics.Color.WHITE
    for (y in 0 until size) {
        val offset = y * size
        for (x in 0 until size) {
            pixels[offset + x] = if (matrix.get(x, y)) black else white
        }
    }
    android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
}.getOrNull()

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun EmptySubscription(error: String?) {
    val palette = JopesColors.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface1)
            .padding(20.dp),
    ) {
        Text("Нет данных подписки", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = error ?: "Обнови подписку, чтобы загрузить актуальные данные.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun PlanHeroCard(sub: MobileWire.SubscriptionDto, glass: com.jopesvpn.mobile.ui.theme.GlassState) {
    val palette = JopesColors.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(glass, RoundedCornerShape(16.dp), blurRadius = 20.dp)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = formatPlanTitle(sub.title).ifBlank { "Подписка" },
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(statusColor(sub.status))
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = statusLabel(sub.status),
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor(sub.status),
                    )
                }
            }
        }
        val expiry = formatExpiry(sub.expiresAt)
        if (expiry != null) {
            Spacer(Modifier.height(12.dp))
            val days = daysUntil(sub.expiresAt)
            Text(
                text = if (days != null) "До $expiry · Осталось $days дн." else "Срок действия: $expiry",
                style = TabularNumbers.merge(MaterialTheme.typography.bodySmall),
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeroStat(
                label = "Использовано",
                value = formatBytes(sub.usedBytes),
                modifier = Modifier.weight(1f),
            )
            val limit = sub.limitBytes
            HeroStat(
                label = "Лимит",
                value = if (limit != null && limit > 0) formatBytes(limit) else "∞",
                modifier = Modifier.weight(1f),
            )
            sub.deviceLimit?.let { count ->
                HeroStat(
                    label = "Устройств",
                    value = count.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = JopesColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface2)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularNumbers.merge(MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TrafficCard(sub: MobileWire.SubscriptionDto) {
    val palette = JopesColors.palette
    val limit = sub.limitBytes ?: return
    if (limit <= 0) return
    val used = sub.usedBytes.coerceIn(0, limit)
    val remaining = (limit - used).coerceAtLeast(0)
    val fraction = (used.toFloat() / limit).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface1)
            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text("Осталось трафика", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatBytes(remaining),
                    style = TabularNumbers.merge(MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)),
                    color = if (fraction > 0.9f) palette.danger else palette.textPrimary,
                )
            }
            Text(
                text = "${formatBytes(used)} / ${formatBytes(limit)}",
                style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
                color = palette.textSecondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.surface2)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(if (used > 0) 0.015f else 0f))
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (fraction > 0.9f) palette.danger else palette.brand)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${(fraction * 100).toInt()}% использовано",
            style = TabularNumbers.merge(MaterialTheme.typography.labelSmall),
            color = palette.textSecondary,
        )
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    val palette = JopesColors.palette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.brandPressed)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(color = palette.brandInk, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun SecondaryButton(
    icon: @Composable () -> Unit,
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface1)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(Modifier.size(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) palette.textPrimary else palette.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
