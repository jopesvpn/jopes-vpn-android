package com.jopesvpn.mobile.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jopesvpn.mobile.BuildConfig
import com.jopesvpn.mobile.ui.AppUiState
import com.jopesvpn.mobile.ui.formatBytes
import com.jopesvpn.mobile.ui.formatMbps
import com.jopesvpn.mobile.ui.sanitizeError
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.mobile.ui.theme.rememberGlassState
import com.jopesvpn.network.AppIconMode
import com.jopesvpn.network.AppLanguage
import com.jopesvpn.network.DnsPreset
import com.jopesvpn.network.ThemeMode
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnState
import com.jopesvpn.vpn.XrayCore
import com.jopesvpn.subscription.country
import com.jopesvpn.subscription.protocolLabel
import com.jopesvpn.subscription.roleBadge
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: AppUiState,
    vpnState: VpnState,
    onOpenSubscription: () -> Unit,
    onOpenSplitTunnel: () -> Unit,
    onOpenSpeed: () -> Unit,
    onSetCustomDns: (String, DnsPreset) -> Unit,
    onSetAutoRefresh: (Boolean) -> Unit,
    onSetRefreshInterval: (Int) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetAdBlock: (Boolean) -> Unit,
    onSetLanBypass: (Boolean) -> Unit,
    onSetIpv6Protection: (Boolean) -> Unit,
    onSetAutoConnectOnBoot: (Boolean) -> Unit,
    onSetNotificationSpeed: (Boolean) -> Unit,
    onSetAppIcon: (AppIconMode) -> Unit,
    onCheckUpdate: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = rememberGlassState()
    val prefs = state.preferences
    var dnsDialog by remember { mutableStateOf(false) }
    var themeDialog by remember { mutableStateOf(false) }
    var langDialog by remember { mutableStateOf(false) }
    var intervalDialog by remember { mutableStateOf(false) }
    var iconDialog by remember { mutableStateOf(false) }
    var logoutDialog by remember { mutableStateOf(false) }
    var copiedDiagnostics by remember { mutableStateOf(false) }
    var batteryIgnored by remember { mutableStateOf(isBatteryIgnored(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) batteryIgnored = isBatteryIgnored(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
            text = "Меню",
            style = MaterialTheme.typography.headlineMedium,
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(14.dp))

        AccountCard(state = state, glass = glass, onClick = onOpenSubscription)

        Spacer(Modifier.height(18.dp))
        GroupTitle("Подключение")
        SettingsGroup {
            SettingRow(
                title = "Автоподключение",
                subtitle = if (prefs.autoConnectOnBoot) "При запуске после перезагрузки" else "Выключено",
                trailing = {
                    Switch(
                        checked = prefs.autoConnectOnBoot,
                        onCheckedChange = onSetAutoConnectOnBoot,
                        colors = switchColors(),
                    )
                },
            )
            Divider()
            SettingRow(
                title = "Kill Switch (Always-on VPN)",
                subtitle = when {
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> "Проверьте в настройках системы"
                    vpnState.lockdown -> "Включён · блокировка трафика"
                    vpnState.alwaysOn -> "Always-on без блокировки"
                    else -> "Не настроен"
                },
                subtitleColor = if (vpnState.lockdown || vpnState.alwaysOn) palette.good else palette.textSecondary,
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = { openVpnSettings(context) },
            )
            Divider()
            SettingRow(
                title = "Работа в фоне (Батарея)",
                subtitle = if (batteryIgnored) "Без ограничений" else "Ограничения включены · нажмите для настройки",
                subtitleColor = if (batteryIgnored) palette.good else palette.warning,
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = { openBatterySettings(context) },
            )
            Divider()
            SettingRow(
                title = "Автообновление подписки",
                subtitle = if (prefs.autoRefresh) "Раз в ${prefs.refreshIntervalHours} ч" else "Выключено",
                trailing = {
                    Switch(
                        checked = prefs.autoRefresh,
                        onCheckedChange = onSetAutoRefresh,
                        colors = switchColors(),
                    )
                },
                onClick = { if (prefs.autoRefresh) intervalDialog = true },
            )
        }

        Spacer(Modifier.height(18.dp))
        GroupTitle("Маршрутизация")
        SettingsGroup {
            SettingRow(
                title = "Раздельный туннель",
                subtitle = splitModeSubtitle(prefs.splitMode, prefs.splitPackages.count { it != context.packageName }),
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = onOpenSplitTunnel,
            )
            Divider()
            SettingRow(
                title = "Блокировка рекламы (AdBlock)",
                subtitle = if (prefs.adBlock) "geosite:category-ads-all" else "Выключено",
                trailing = {
                    Switch(
                        checked = prefs.adBlock,
                        onCheckedChange = onSetAdBlock,
                        colors = switchColors(),
                    )
                },
            )
            Divider()
            SettingRow(
                title = "DNS-сервер",
                subtitle = if (prefs.customDns.isBlank()) "Авто" else "${prefs.dnsPreset.title} · ${prefs.customDns.take(28)}",
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = { dnsDialog = true },
            )
            Divider()
            SettingRow(
                title = "Обход локальной сети (LAN)",
                subtitle = if (prefs.lanBypass) "Роутер и LAN идут напрямую" else "Весь трафик через VPN",
                trailing = {
                    Switch(
                        checked = prefs.lanBypass,
                        onCheckedChange = onSetLanBypass,
                        colors = switchColors(),
                    )
                },
            )
            Divider()
            SettingRow(
                title = "Защита от утечек IPv6",
                subtitle = if (prefs.ipv6Protection) "IPv6 заблокирован в туннеле" else "Выключено",
                trailing = {
                    Switch(
                        checked = prefs.ipv6Protection,
                        onCheckedChange = onSetIpv6Protection,
                        colors = switchColors(),
                    )
                },
            )
        }

        Spacer(Modifier.height(18.dp))
        GroupTitle("Приложение")
        SettingsGroup {
            SettingRow(
                title = "Оформление",
                subtitle = themeLabel(prefs.theme),
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = { themeDialog = true },
            )
            Divider()
            SettingRow(
                title = "Язык",
                subtitle = languageLabel(prefs.language),
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = { langDialog = true },
            )
            Divider()
            SettingRow(
                title = "Скорость в уведомлении",
                subtitle = if (prefs.notificationSpeed) "Обновляется раз в секунду" else "Экономия батареи",
                trailing = {
                    Switch(
                        checked = prefs.notificationSpeed,
                        onCheckedChange = onSetNotificationSpeed,
                        colors = switchColors(),
                    )
                },
            )
        }

        Spacer(Modifier.height(18.dp))
        GroupTitle("Поддержка и о приложении")
        SettingsGroup {
            SettingRow(
                title = "Проверить обновления",
                subtitle = updateStatusLabel(state),
                trailing = {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                    )
                },
                onClick = onCheckUpdate,
            )
            Divider()
            SettingRow(
                title = "Диагностика и тест скорости",
                subtitle = "Проверить скорость и параметры",
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = onOpenSpeed,
            )
            Divider()
            SettingRow(
                title = if (copiedDiagnostics) "Диагностика скопирована" else "Скопировать диагностику",
                subtitle = "Версия, сеть, сервер, настройки и система",
                trailing = { RowIcon(Icons.Rounded.ContentCopy) },
                onClick = {
                    val text = buildDiagnostics(state, vpnState, batteryIgnored, context)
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
            SettingRow(
                title = "Бот поддержки",
                subtitle = "Помощь и продление",
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.OpenInNew) },
                onClick = { openUrl(context, state.botUrl ?: "https://t.me/JopesVPNBot?start=cabinet") },
            )
            Divider()
            SettingRow(
                title = "Мы в соцсетях",
                subtitle = "Telegram, VK, YouTube, Instagram",
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight) },
                onClick = { openUrl(context, "https://t.me/jopesvpn") },
            )
            Divider()
            SettingRow(
                title = "Политика конфиденциальности",
                subtitle = "Обработка данных",
                trailing = { RowIcon(Icons.AutoMirrored.Rounded.OpenInNew) },
                onClick = { openUrl(context, "https://arzhelper.tech/legal/privacy") },
            )
            Divider()
            SettingRow(
                title = "Выйти из аккаунта",
                subtitle = "VPN будет отключён, ключи удалены",
                dangerous = true,
                trailing = { Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = palette.danger, modifier = Modifier.size(20.dp)) },
                onClick = { logoutDialog = true },
            )
        }
        Spacer(Modifier.height(124.dp))
    }

    if (logoutDialog) {
        AlertDialog(
            onDismissRequest = { logoutDialog = false },
            containerColor = palette.surface1,
            title = { Text("Выйти из аккаунта?", color = palette.textPrimary) },
            text = { Text("VPN будет отключён, сессия и сохранённые данные удалены.", color = palette.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    logoutDialog = false
                    onLogout()
                }) { Text("Выйти", color = palette.danger) }
            },
            dismissButton = { TextButton(onClick = { logoutDialog = false }) { Text("Отмена", color = palette.textSecondary) } },
        )
    }
    if (dnsDialog) {
        DnsDialog(
            current = prefs.dnsPreset,
            currentValue = prefs.customDns,
            onDismiss = { dnsDialog = false },
            onSelect = { preset, value ->
                onSetCustomDns(value, preset)
                dnsDialog = false
            },
        )
    }
    if (themeDialog) {
        ChoiceDialog(
            title = "Оформление",
            options = listOf(
                ThemeMode.DARK to "Тёмная",
                ThemeMode.AMOLED to "AMOLED",
                ThemeMode.LIGHT to "Светлая",
                ThemeMode.SYSTEM to "Системная",
            ),
            selected = prefs.theme,
            onDismiss = { themeDialog = false },
            onSelect = { onSetTheme(it); themeDialog = false },
        )
    }
    if (langDialog) {
        ChoiceDialog(
            title = "Язык",
            options = listOf(
                AppLanguage.SYSTEM to "Системный",
                AppLanguage.RU to "Русский",
                AppLanguage.EN to "English",
            ),
            selected = prefs.language,
            onDismiss = { langDialog = false },
            onSelect = { onSetLanguage(it); langDialog = false },
        )
    }
    if (iconDialog) {
        ChoiceDialog(
            title = "Иконка приложения",
            options = listOf(
                AppIconMode.DEFAULT to "Jopes VPN",
                AppIconMode.NOTES to "Заметки",
                AppIconMode.CALCULATOR to "Калькулятор",
            ),
            selected = prefs.appIcon,
            onDismiss = { iconDialog = false },
            onSelect = { onSetAppIcon(it); applyAppIcon(context, it); iconDialog = false },
        )
    }
    if (intervalDialog) {
        ChoiceDialog(
            title = "Интервал обновления",
            options = listOf(1, 6, 12, 24).map { it to "Раз в $it ч" },
            selected = prefs.refreshIntervalHours,
            onDismiss = { intervalDialog = false },
            onSelect = { onSetRefreshInterval(it); intervalDialog = false },
        )
    }
}

private fun applyAppIcon(context: Context, mode: AppIconMode) {
    val aliases = listOf(
        AppIconMode.DEFAULT to "com.jopesvpn.mobile.NotesAlias",
        AppIconMode.NOTES to "com.jopesvpn.mobile.NotesAlias",
        AppIconMode.CALCULATOR to "com.jopesvpn.mobile.CalculatorAlias",
    )
    val target = when (mode) {
        AppIconMode.DEFAULT -> "com.jopesvpn.mobile.MainActivity"
        AppIconMode.NOTES -> "com.jopesvpn.mobile.NotesAlias"
        AppIconMode.CALCULATOR -> "com.jopesvpn.mobile.CalculatorAlias"
    }
    val pm = context.packageManager
    runCatching {
        pm.setComponentEnabledSetting(
            android.content.ComponentName(context, "com.jopesvpn.mobile.MainActivity"),
            if (target.endsWith("MainActivity")) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        listOf("com.jopesvpn.mobile.NotesAlias", "com.jopesvpn.mobile.CalculatorAlias").forEach { alias ->
            pm.setComponentEnabledSetting(
                android.content.ComponentName(context, alias),
                if (alias == target) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}

private fun isBatteryIgnored(context: Context): Boolean {
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return power.isIgnoringBatteryOptimizations(context.packageName)
}

private fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

private fun openVpnSettings(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun buildDiagnostics(state: AppUiState, vpnState: VpnState, batteryIgnored: Boolean, context: android.content.Context): String {
    val server = state.servers.firstOrNull { it.name == vpnState.serverName }
        ?: state.servers.getOrNull(state.selectedServer)
    val prefs = state.preferences
    val splitCount = prefs.splitPackages.count { it != BuildConfig.APPLICATION_ID }
    val routing = when (prefs.splitMode.name) {
        "ONLY_SELECTED" -> "Только выбранные ($splitCount)"
        "EXCLUDE_SELECTED" -> "Исключено приложений ($splitCount)"
        else -> "Все приложения"
    }
    val xrayVersion = runCatching { XrayCore().version }.getOrDefault("")
    val sub = state.subscription
    val ping = server?.let { state.pings[it.name] }
    val unreachable = server != null && server.name in state.pingUnreachable
    return buildString {
        appendLine("=== Jopes VPN diagnostics ===")
        appendLine("Версия: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}")
        if (xrayVersion.isNotBlank()) appendLine("Xray: $xrayVersion")
        appendLine("")
        appendLine("--- Подключение ---")
        appendLine("VPN: ${vpnState.phase.name}${if (vpnState.active) " · активно" else ""}")
        appendLine("Сервер: ${server?.country() ?: "—"} · ${server?.protocolLabel() ?: "—"} · ${server?.roleBadge() ?: "—"}")
        appendLine("Пинг: ${when { unreachable -> "таймаут"; ping != null -> "$ping мс"; else -> "—" }}")
        appendLine("Скорость: ↓ ${formatMbps(vpnState.downMbps)} · ↑ ${formatMbps(vpnState.upMbps)}")
        appendLine("Трафик сессии: ↓ ${formatBytes(vpnState.downBytes)} · ↑ ${formatBytes(vpnState.upBytes)}")
        appendLine("Всего серверов: ${state.servers.size}${if (state.skippedNodes > 0) " (пропущено ${state.skippedNodes})" else ""}")
        appendLine("Последняя ошибка: ${vpnState.error?.let(::sanitizeError) ?: state.error?.let(::sanitizeError) ?: "нет"}")
        appendLine("")
        appendLine("--- Настройки ---")
        appendLine("Маршрутизация: $routing")
        appendLine("DNS: ${prefs.dnsPreset.title}${if (prefs.customDns.isBlank()) "" else " · ${prefs.customDns}"}")
        appendLine("AdBlock: ${if (prefs.adBlock) "вкл" else "выкл"}")
        appendLine("Обход LAN: ${if (prefs.lanBypass) "вкл" else "выкл"}")
        appendLine("Защита IPv6: ${if (prefs.ipv6Protection) "вкл" else "выкл"}")
        appendLine("Автоподключение: ${if (prefs.autoConnectOnBoot) "вкл" else "выкл"}")
        appendLine("Автообновление подписки: ${if (prefs.autoRefresh) "раз в ${prefs.refreshIntervalHours} ч" else "выкл"}")
        appendLine("Скорость в уведомлении: ${if (prefs.notificationSpeed) "вкл" else "выкл"}")
        appendLine("Тема: ${prefs.theme.name} · Язык: ${prefs.language.name}")
        appendLine("")
        appendLine("--- Система ---")
        appendLine("Kill Switch: alwaysOn=${vpnState.alwaysOn} lockdown=${vpnState.lockdown}")
        appendLine("Батарея: ${if (batteryIgnored) "без ограничений" else "ограничения"}")
        if (sub != null) {
            appendLine("Подписка: ${sub.status}${if (sub.expiresAt != null) " · до ${com.jopesvpn.mobile.ui.formatExpiry(sub.expiresAt)}" else ""}")
        } else {
            appendLine("Подписка: нет данных")
        }
        val crash = runCatching {
            java.io.File(context.filesDir, "last_crash.txt").takeIf { it.exists() }?.readText()
        }.getOrNull()
        if (!crash.isNullOrBlank()) {
            appendLine("")
            appendLine("--- Последний сбой ---")
            appendLine(crash.trim())
        }
    }.trim()
}

@Composable
private fun switchColors(): androidx.compose.material3.SwitchColors {
    val palette = JopesColors.palette
    return SwitchDefaults.colors(
        checkedThumbColor = androidx.compose.ui.graphics.Color.White,
        checkedTrackColor = palette.brand,
        checkedBorderColor = palette.brand,
        uncheckedThumbColor = palette.textSecondary,
        uncheckedTrackColor = palette.surface2,
        uncheckedBorderColor = palette.border,
    )
}

@Composable
private fun RowIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Icon(icon, null, tint = JopesColors.palette.textTertiary, modifier = Modifier.size(20.dp))
}

@Composable
private fun AccountCard(state: AppUiState, glass: com.jopesvpn.mobile.ui.theme.GlassState, onClick: () -> Unit) {
    val palette = JopesColors.palette
    val subscription = state.subscription
    val label = com.jopesvpn.mobile.ui.screens.accountName(state)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(glass, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.jopesvpn.mobile.ui.components.AccountAvatar(
                name = state.displayName ?: state.username,
                avatarUrl = state.avatarUrl,
                size = 44.dp,
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val title = subscription?.title?.let(::formatPlanTitle)?.ifBlank { "Подписка" } ?: "Подписка"
                val expiry = com.jopesvpn.mobile.ui.formatExpiry(subscription?.expiresAt)
                Text(
                    text = if (expiry != null) "$title · до $expiry" else title,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.brand,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = palette.textTertiary)
        }
        val limit = subscription?.limitBytes
        if (subscription != null && limit != null && limit > 0) {
            Spacer(Modifier.height(10.dp))
            val fraction = (subscription.usedBytes.toFloat() / limit).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.surface2)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(if (subscription.usedBytes > 0) 0.015f else 0f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.brand)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatBytes(subscription.usedBytes)} из ${formatBytes(limit)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textTertiary,
            )
        }
    }
}

private fun splitModeSubtitle(mode: com.jopesvpn.network.SplitTunnelMode, selected: Int): String = when (mode) {
    com.jopesvpn.network.SplitTunnelMode.ALL -> "Все приложения"
    com.jopesvpn.network.SplitTunnelMode.ONLY_SELECTED -> "Только выбранные ($selected)"
    com.jopesvpn.network.SplitTunnelMode.EXCLUDE_SELECTED -> "Исключено приложений: $selected"
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.DARK -> "Тёмная"
    ThemeMode.AMOLED -> "AMOLED"
    ThemeMode.LIGHT -> "Светлая"
    ThemeMode.SYSTEM -> "Системная"
}

private fun iconLabel(mode: AppIconMode): String = when (mode) {
    AppIconMode.DEFAULT -> "Jopes VPN"
    AppIconMode.NOTES -> "Заметки"
    AppIconMode.CALCULATOR -> "Калькулятор"
}

private fun languageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.SYSTEM -> "Системный"
    AppLanguage.RU -> "Русский"
    AppLanguage.EN -> "English"
}

private fun updateStatusLabel(state: AppUiState): String {
    state.updateError?.let { return it }
    if (state.updateChecking) return "Проверяем…"
    val update = state.update ?: return "Актуальная версия"
    val code = BuildConfig.VERSION_CODE
    return when {
        update.versionCode > code -> "Доступно обновление ${update.versionName}"
        update.minVersionCode > code -> "Требуется обновление до ${update.versionName}"
        else -> "Актуальная версия"
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = JopesColors.palette.textSecondary,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(JopesColors.palette.surface1)
            .border(1.dp, JopesColors.palette.border, RoundedCornerShape(16.dp)),
    ) {
        content()
    }
}

@Composable
private fun Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(JopesColors.palette.border)
    )
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    subtitleColor: androidx.compose.ui.graphics.Color = JopesColors.palette.textSecondary,
    dangerous: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = JopesColors.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (dangerous) palette.danger else palette.textPrimary,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.size(8.dp))
            trailing()
        }
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    val palette = JopesColors.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        title = { Text(title, color = palette.textPrimary) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(value) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (value == selected) palette.brand else palette.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (value == selected) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = palette.brand, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = palette.textSecondary) } },
    )
}

@Composable
private fun DnsDialog(
    current: DnsPreset,
    currentValue: String,
    onDismiss: () -> Unit,
    onSelect: (DnsPreset, String) -> Unit,
) {
    val palette = JopesColors.palette
    var draft by remember(currentValue) { mutableStateOf(if (current == DnsPreset.CUSTOM) currentValue else "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        title = { Text("DNS-сервер", color = palette.textPrimary) },
        text = {
            Column {
                DnsPreset.entries.filter { it != DnsPreset.CUSTOM }.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(preset, preset.value) }
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (preset == current) palette.brand else palette.textPrimary,
                            )
                            if (preset.value.isNotBlank()) {
                                Text(
                                    text = preset.value,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Свой IP или DoH", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(6.dp))
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(128); error = null },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.brand),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface2)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
                if (error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(error!!, style = MaterialTheme.typography.labelSmall, color = palette.danger)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Сохранить",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.brand,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            if (isValidDns(draft)) onSelect(DnsPreset.CUSTOM, draft.trim())
                            else error = "Введите корректный IPv4/IPv6 или https:// DoH URL"
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = palette.textSecondary) } },
    )
}

private fun isValidDns(value: String): Boolean {
    val clean = value.trim()
    if (clean.isEmpty()) return false
    if (clean.startsWith("https://")) return clean.length > 10 && !clean.contains(' ')
    val ipv4 = Regex("^(\\d{1,3}\\.){3}\\d{1,3}$")
    if (ipv4.matches(clean)) return clean.split('.').all { it.toIntOrNull()?.let { n -> n in 0..255 } == true }
    val ipv6 = Regex("^[0-9a-fA-F:]{2,39}$")
    return ipv6.matches(clean) && clean.contains(':')
}
