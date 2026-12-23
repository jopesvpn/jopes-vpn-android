package com.jopesvpn.mobile.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.components.SkeletonBox
import com.jopesvpn.mobile.ui.theme.GlassState
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.glass
import com.jopesvpn.network.SplitTunnelMode
import com.jopesvpn.vpn.JopesVpnService
import com.jopesvpn.vpn.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val icon: ImageBitmap?,
)

private object AppListCache {
    private val iconCache = LruCache<String, Bitmap>(120)
    @Volatile
    private var cached: List<InstalledApp>? = null

    suspend fun load(context: Context, force: Boolean = false): List<InstalledApp> {
        if (!force) cached?.let { return it }
        val apps = withContext(Dispatchers.IO) { query(context.applicationContext) }
        cached = apps
        return apps
    }

    private fun query(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching { pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL) }.getOrDefault(emptyList())
        val byPackage = LinkedHashMap<String, ApplicationInfo>()
        resolved.forEach { info ->
            val appInfo = info.activityInfo?.applicationInfo ?: return@forEach
            if (appInfo.packageName != context.packageName) byPackage[appInfo.packageName] = appInfo
        }
        if (byPackage.isEmpty()) {
            runCatching { pm.getInstalledApplications(PackageManager.GET_META_DATA) }
                .getOrDefault(emptyList())
                .forEach { appInfo ->
                    if (appInfo.packageName != context.packageName) byPackage[appInfo.packageName] = appInfo
                }
        }
        return byPackage.values.map { appInfo ->
            InstalledApp(
                packageName = appInfo.packageName,
                label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(appInfo.packageName),
                isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                icon = iconCache.get(appInfo.packageName)?.asImageBitmap() ?: runCatching {
                    pm.getApplicationIcon(appInfo).toBitmap(appInfo.packageName)
                }.getOrNull(),
            )
        }.sortedBy { it.label.lowercase() }
    }

    private fun android.graphics.drawable.Drawable.toBitmap(key: String): ImageBitmap? {
        val size = 72
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, size, size)
        draw(canvas)
        iconCache.put(key, bitmap)
        return bitmap.asImageBitmap()
    }
}

private val presets: Map<String, Set<String>> = mapOf(
    "Банки" to setOf("ru.sberbankmobile", "ru.tinkoff.invest", "com.idamob.tinkoff.android", "ru.vtb24.mobilebanking.android", "com.alfabank.mobile.android", "ru.raiffeisennews", "com.psbank", "ru.otkritie", "ru.gazprombank.android.mobilebank", "uz.kapitalbank.mobile", "uz.hamkorbank.app", "uz.asakabank.mobile"),
    "Мессенджеры" to setOf("org.telegram.messenger", "org.telegram.messenger.web", "com.whatsapp", "com.whatsapp.w4b", "com.viber.voip", "ru.ok.android", "com.vkontakte.android", "com.discord", "com.instagram.android"),
    "Госсервисы" to setOf("ru.gosuslugi", "ru.gosuslugi2", "ru.nalog.lk", "ru.mvd", "ru.mos", "ru.gov.mos", "com.mosgor.transport"),
    "Браузеры" to setOf("com.android.chrome", "org.mozilla.firefox", "com.yandex.browser", "ru.yandex.searchplugin", "com.opera.browser", "com.brave.browser"),
    "Образование" to setOf("uz.kundalik.mobile", "com.vk.im", "ru.mos.edu.mesh", "com.school.mosreg", "ru.dnevnik.app"),
    "Такси и доставка" to setOf("ru.yandex.taxi", "ru.foodfox.client", "com.deliveryclub.mobile", "uz.yandex.go", "com.ubercab"),
)

@Composable
fun SplitTunnelScreen(
    state: com.jopesvpn.mobile.ui.AppUiState,
    vpnState: VpnState,
    glass: GlassState,
    onBack: () -> Unit,
    onSetMode: (SplitTunnelMode) -> Unit,
    onSetPackages: (Set<String>) -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = JopesColors.palette
    val context = LocalContext.current
    val prefs = state.preferences
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var selectedOnly by remember { mutableStateOf(false) }
    var applied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apps = AppListCache.load(context, force = true)
    }

    val allApps = apps.orEmpty()
    val ownPackage = context.packageName
    val selected = prefs.splitPackages - ownPackage
    val visibleSelected = remember(allApps, query, showSystem, selected) {
        val needle = query.trim().lowercase()
        allApps.filter { app ->
            val matchesQuery = needle.isEmpty() ||
                app.label.lowercase().contains(needle) ||
                app.packageName.lowercase().contains(needle)
            val matchesSystem = showSystem || !app.isSystem
            app.packageName in selected && matchesQuery && matchesSystem
        }.sortedBy { it.label.lowercase() }
    }
    val others = remember(allApps, query, showSystem, selected) {
        val needle = query.trim().lowercase()
        allApps.filter { app ->
            val matchesQuery = needle.isEmpty() ||
                app.label.lowercase().contains(needle) ||
                app.packageName.lowercase().contains(needle)
            val matchesSystem = showSystem || !app.isSystem
            app.packageName !in selected && matchesQuery && matchesSystem
        }.sortedBy { it.label.lowercase() }
    }
    val routingChanged = vpnState.active && (
        vpnState.splitMode != prefs.splitMode.name ||
            vpnState.splitPackages != prefs.splitPackages
        )
    val presetMatches = remember(allApps, prefs.splitMode) {
        presets.mapValues { (_, pkgs) -> allApps.map { it.packageName }.filter { it in pkgs } }
            .filterValues { it.isNotEmpty() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .glass(glass, RoundedCornerShape(12.dp), blurRadius = 16.dp)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", tint = palette.textPrimary)
            }
            Spacer(Modifier.size(10.dp))
            Text(
                text = "Раздельный туннель",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(14.dp))

        ModeSelector(mode = prefs.splitMode, onSelect = onSetMode)
        Spacer(Modifier.height(10.dp))

        if (prefs.splitMode == SplitTunnelMode.ONLY_SELECTED && selected.isEmpty()) {
            WarningBanner("Выберите хотя бы одно приложение для туннеля")
            Spacer(Modifier.height(10.dp))
        }
        if (routingChanged) {
            ReconnectHint(onReconnect = onReconnect)
            Spacer(Modifier.height(10.dp))
        }

        if (prefs.splitMode != SplitTunnelMode.ALL) {
            AppPickerHeader(
                query = query,
                onQueryChange = { query = it },
                showSystem = showSystem,
                onShowSystemChange = { showSystem = it },
                selectedOnly = selectedOnly,
                onSelectedOnlyChange = { selectedOnly = it },
                selectedCount = selected.size,
                onClear = { onSetPackages(emptySet()) },
                onSelectVisible = { onSetPackages(selected + others.map { it.packageName }) },
            )
            if (presetMatches.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presetMatches.forEach { (name, packages) ->
                        val active = packages.all { it in selected }
                        PresetChip("$name (${packages.size})", active) {
                            onSetPackages(if (active) selected - packages.toSet() else selected + packages)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            when {
                apps == null -> AppListSkeleton()
                visibleSelected.isEmpty() && others.isEmpty() -> EmptyApps(
                    text = if (selectedOnly && selected.isEmpty()) "Приложения не выбраны" else "Ничего не найдено"
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = if (routingChanged) 76.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!selectedOnly && visibleSelected.isNotEmpty()) {
                        item(key = "selectedHeader") {
                            Text(
                                text = "Выбранные (${visibleSelected.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                            )
                        }
                        items(visibleSelected, key = { "sel:${it.packageName}" }) { app ->
                            AppRow(
                                app = app,
                                selected = true,
                                showPackage = query.contains('.'),
                                onToggle = { onSetPackages(selected - app.packageName) },
                            )
                        }
                        if (others.isNotEmpty()) {
                            item(key = "allHeader") {
                                Text(
                                    text = "Все приложения",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                                )
                            }
                        }
                    }
                    items(others, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            selected = false,
                            showPackage = query.contains('.') || showSystem,
                            onToggle = { onSetPackages(selected + app.packageName) },
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Весь трафик идёт через VPN, кроме самого приложения Jopes VPN.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
            )
        }
    }
}

@Composable
private fun PresetChip(label: String, active: Boolean, onClick: () -> Unit) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(if (active) palette.brandTint else palette.surface1)
            .border(1.dp, if (active) palette.brandBorder else palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) palette.brand else palette.textPrimary, maxLines = 1)
    }
}

@Composable
private fun ModeSelector(mode: SplitTunnelMode, onSelect: (SplitTunnelMode) -> Unit) {
    val palette = JopesColors.palette
    val items = listOf(
        Triple(SplitTunnelMode.ALL, "Все", "Весь трафик"),
        Triple(SplitTunnelMode.ONLY_SELECTED, "Только эти", "VPN для выбранных"),
        Triple(SplitTunnelMode.EXCLUDE_SELECTED, "Кроме этих", "Выбранные напрямую"),
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface1)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { (item, title, _) ->
                val active = mode == item
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) palette.brandTint else Color.Transparent)
                        .border(1.dp, if (active) palette.brandBorder else Color.Transparent, RoundedCornerShape(9.dp))
                        .clickable { onSelect(item) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) palette.brand else palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val hint = items.first { it.first == mode }.third
        Text(hint, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun WarningBanner(text: String) {
    val palette = JopesColors.palette
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = palette.warning,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.warningTint)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun ReconnectHint(onReconnect: () -> Unit) {
    val palette = JopesColors.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.warningTint)
            .border(1.dp, palette.warning.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Изменения не применены",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = "Применить",
            style = MaterialTheme.typography.labelMedium,
            color = palette.warning,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onReconnect)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AppPickerHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    showSystem: Boolean,
    onShowSystemChange: (Boolean) -> Unit,
    selectedOnly: Boolean,
    onSelectedOnlyChange: (Boolean) -> Unit,
    selectedCount: Int,
    onClear: () -> Unit,
    onSelectVisible: () -> Unit,
) {
    val palette = JopesColors.palette
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface1)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Поиск приложения или пакета", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.brand),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Очистить",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill("Все", !selectedOnly) { onSelectedOnlyChange(false) }
            FilterPill("Выбранные $selectedCount", selectedOnly) { onSelectedOnlyChange(true) }
            Spacer(Modifier.weight(1f))
            FilterPill("Системные", showSystem) { onShowSystemChange(!showSystem) }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Выбрать все",
                style = MaterialTheme.typography.labelMedium,
                color = palette.brand,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSelectVisible).padding(vertical = 4.dp),
            )
            if (selectedCount > 0) {
                Text(
                    text = "Очистить",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.danger,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClear).padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, active: Boolean, onClick: () -> Unit) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (active) palette.brandTint else palette.surface1)
            .border(1.dp, if (active) palette.brandBorder else palette.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (active) {
            Icon(Icons.Rounded.Check, null, tint = palette.brand, modifier = Modifier.size(14.dp))
            Spacer(Modifier.size(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) palette.brand else palette.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun AppRow(app: InstalledApp, selected: Boolean, showPackage: Boolean, onToggle: () -> Unit) {
    val palette = JopesColors.palette
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.brandTint.copy(alpha = 0.35f) else palette.surface1)
            .border(1.dp, if (selected) palette.brandBorder else palette.border, shape)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(palette.surface2),
            contentAlignment = Alignment.Center,
        ) {
            val icon = app.icon
            if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(30.dp))
            } else {
                Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showPackage) {
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (selected) palette.brand else Color.Transparent)
                .border(1.5.dp, if (selected) palette.brand else palette.textSecondary, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, null, tint = palette.brandInk, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun AppListSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(JopesColors.palette.surface1)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(Modifier.size(36.dp))
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    SkeletonBox(Modifier.fillMaxWidth(0.55f).height(13.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyApps(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = JopesColors.palette.textSecondary)
    }
}
