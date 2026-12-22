package com.jopesvpn.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jopesvpn.mobile.BuildConfig
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.formatBytes
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.statusLabel
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import kotlinx.coroutines.launch

private const val BOT_URL = "https://t.me/JopesVPNBot?start=cabinet"
private const val SHOW_REVIEW_ROW = false

@Composable
fun SettingsScreen(
    state: AppUiState,
    vpnState: JopesVpnService.VpnState,
    glass: GlassState,
    onOpenSubscription: () -> Unit,
    onOpenSplitTunnel: () -> Unit,
    onSetCustomDns: (String) -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dnsExpanded by remember { mutableStateOf(false) }
    var dnsDraft by remember(state.preferences.customDns) { mutableStateOf(state.preferences.customDns) }
    var copiedDiagnostics by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Настройки",
            style = MaterialTheme.typography.headlineMedium,
            color = JopesColors.TextPrimary,
        )
        Spacer(Modifier.height(16.dp))

        AccountCard(state = state, glass = glass, onClick = onOpenSubscription)

        Spacer(Modifier.height(22.dp))
        GroupTitle("Подключение")
        SettingsGroup {
            SettingRow(
                title = "Раздельное туннелирование",
                subtitle = splitModeSubtitle(state.preferences.splitMode, state.preferences.splitPackages.size),
                onClick = onOpenSplitTunnel,
            )
            Divider()
            SettingRow(
                title = "Kill Switch / Always-on VPN",
                subtitle = if (vpnState.active) "VPN активен · системные настройки" else "Always-on и блокировка трафика",
                onClick = { openVpnSettings(context) },
            )
            Divider()
            SettingRow(
                title = "Автообновление подписки",
                subtitle = if (state.preferences.autoRefresh) "Включено" else "Выключено",
                onClick = { onSetAutoRefresh(!state.preferences.autoRefresh) },
            )
        }

        Spacer(Modifier.height(22.dp))
        GroupTitle("Маршрутизация")
        SettingsGroup {
            SettingRow(
                title = "DNS-сервер",
                subtitle = state.preferences.customDns.ifBlank { "Авто" },
                onClick = { dnsExpanded = !dnsExpanded },
            )
            if (dnsExpanded) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    BasicTextField(
                        value = dnsDraft,
                        onValueChange = { dnsDraft = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(64) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = JopesColors.TextPrimary),
                        cursorBrush = SolidColor(JopesColors.AccentStart),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(JopesColors.SurfaceRaised)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Сохранить",
                            style = MaterialTheme.typography.labelLarge,
                            color = JopesColors.AccentStart,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSetCustomDns(dnsDraft)
                                    dnsExpanded = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                        Text(
                            text = "Сбросить",
                            style = MaterialTheme.typography.labelLarge,
                            color = JopesColors.TextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    dnsDraft = ""
                                    onSetCustomDns("")
                                    dnsExpanded = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        GroupTitle("Приложение и поддержка")
        SettingsGroup {
            SettingRow(
                title = "Проверить обновления",
                subtitle = updateSubtitle(state),
                onClick = onCheckUpdate,
            )
            Divider()
            SettingRow(
                title = if (copiedDiagnostics) "Диагностика скопирована" else "Скопировать диагностику",
                subtitle = "Версия, Android, сервер и маршрутизация",
                onClick = {
                    val text = buildDiagnostics(state, vpnState)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Jopes VPN diagnostics", text))
                    scope.launch {
                        copiedDiagnostics = true
                        kotlinx.coroutines.delay(1600)
                        copiedDiagnostics = false
                    }
                },
            )
            Divider()
            if (SHOW_REVIEW_ROW) {
                SettingRow(
                    title = "Оценить приложение",
                    subtitle = "Написать отзыв",
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BOT_URL))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                )
                Divider()
            }
            SettingRow(
                title = "Telegram-бот",
                subtitle = "Поддержка и продление",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BOT_URL))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
            )
            Divider()
            SettingRow(
                title = "Выйти из аккаунта",
                subtitle = "",
                onClick = onLogout,
                dangerous = true,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Jopes VPN ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = JopesColors.TextSecondary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(120.dp))
    }
}

private fun openVpnSettings(context: Context) {
    val intent = Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun buildDiagnostics(state: AppUiState, vpnState: JopesVpnService.VpnState): String {
    val server = state.servers.firstOrNull { it.name == vpnState.serverName }
        ?: state.servers.getOrNull(state.selectedServer)
    val routing = when (state.preferences.splitMode.name) {
        "ONLY_SELECTED" -> "ONLY_SELECTED (${state.preferences.splitPackages.size})"
        "EXCLUDE_SELECTED" -> "EXCLUDE_SELECTED (${state.preferences.splitPackages.size})"
        else -> "ALL"
    }
    return buildString {
        appendLine("Jopes VPN ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("VPN: ${if (vpnState.active) "подключён" else "отключён"}")
        appendLine("Сервер: ${server?.country() ?: "—"} · ${server?.protocolLabel() ?: "—"}")
        appendLine("Маршрутизация: $routing")
        appendLine("DNS: ${state.preferences.customDns.ifBlank { "авто" }}")
        appendLine("Последняя ошибка: ${vpnState.error ?: state.error ?: "нет"}")
    }.trim()
}

@Composable
private fun AccountCard(state: AppUiState, glass: GlassState, onClick: () -> Unit) {
    val subscription = state.subscription
    val accountLabel = state.telegramId?.let { "tg_$it" }
        ?: state.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ?: "Аккаунт"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(glass, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2AABEE)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.jopesvpn.mobile.R.drawable.ic_telegram),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = accountLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = JopesColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subscription?.title?.let(::formatPlanTitle)?.ifBlank { "Премиум подписка" } ?: "Подписка",
                    style = MaterialTheme.typography.bodySmall,
                    color = JopesColors.AccentStart,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = JopesColors.TextSecondary,
            )
        }
        if (subscription != null) {
            Spacer(Modifier.height(12.dp))
            val limit = subscription.limitBytes
            val traffic = if (limit != null && limit > 0) {
                val remaining = (limit - subscription.usedBytes).coerceAtLeast(0)
                "Осталось ${formatBytes(remaining)} из ${formatBytes(limit)}"
            } else null
            val parts = listOfNotNull(
                traffic,
                statusLabel(subscription.status).takeIf { subscription.status.uppercase() != "ACTIVE" },
            )
            Text(
                text = parts.joinToString(" · ").ifBlank { "Активна" },
                style = MaterialTheme.typography.bodySmall,
                color = JopesColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun splitModeSubtitle(mode: com.jopesvpn.network.SplitTunnelMode, selected: Int): String = when (mode) {
    com.jopesvpn.network.SplitTunnelMode.ALL -> "Все приложения"
    com.jopesvpn.network.SplitTunnelMode.ONLY_SELECTED -> "Только выбранные ($selected)"
    com.jopesvpn.network.SplitTunnelMode.EXCLUDE_SELECTED -> "Исключено приложений: $selected"
}

private fun updateSubtitle(state: AppUiState): String {
    state.updateError?.let { return it }
    if (state.updateChecking) return "Проверяем…"
    val update = state.update ?: return "Версия ${BuildConfig.VERSION_NAME}"
    val code = BuildConfig.VERSION_CODE
    return when {
        update.versionCode > code -> "Доступна версия ${update.versionName}"
        update.minVersionCode > code -> "Требуется обновление до ${update.versionName}"
        else -> "Версия ${BuildConfig.VERSION_NAME}"
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
        color = JopesColors.TextSecondary,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(JopesColors.Surface),
    ) {
        content()
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(JopesColors.Outline)
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    dangerous: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (dangerous) JopesColors.Error else JopesColors.TextPrimary,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = JopesColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = JopesColors.TextSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
    }
}
