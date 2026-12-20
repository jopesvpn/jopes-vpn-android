package com.jopesvpn.mobile.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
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
import androidx.compose.foundation.shape.CircleShape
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val icon: ImageBitmap?,
)

private object AppListCache {
    @Volatile
    private var cached: List<InstalledApp>? = null

    suspend fun load(context: Context): List<InstalledApp> {
        cached?.let { return it }
        val apps = withContext(Dispatchers.IO) { query(context.applicationContext) }
        cached = apps
        return apps
    }

    private fun query(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
        }.getOrDefault(emptyList())
        val byPackage = LinkedHashMap<String, ApplicationInfo>()
        resolved.forEach { info ->
            val appInfo = info.activityInfo?.applicationInfo ?: return@forEach
            if (appInfo.packageName != context.packageName) {
                byPackage[appInfo.packageName] = appInfo
            }
        }
        if (byPackage.isEmpty()) {
            runCatching { pm.getInstalledApplications(PackageManager.GET_META_DATA) }
                .getOrDefault(emptyList())
                .forEach { appInfo ->
                    if (appInfo.packageName != context.packageName) {
                        byPackage[appInfo.packageName] = appInfo
                    }
                }
        }
        return byPackage.values
            .map { appInfo ->
                InstalledApp(
                    packageName = appInfo.packageName,
                    label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                        .getOrDefault(appInfo.packageName),
                    isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                    icon = runCatching { pm.getApplicationIcon(appInfo).toImageBitmap() }.getOrNull(),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun android.graphics.drawable.Drawable.toImageBitmap(): ImageBitmap {
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, size, size)
        draw(canvas)
        return bitmap.asImageBitmap()
    }
}

@Composable
fun SplitTunnelScreen(
    state: com.jopesvpn.mobile.ui.AppUiState,
    vpnState: JopesVpnService.VpnState,
    glass: GlassState,
    onBack: () -> Unit,
    onSetMode: (SplitTunnelMode) -> Unit,
    onSetPackages: (Set<String>) -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = state.preferences
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var selectedOnly by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apps = AppListCache.load(context)
    }

    val allApps = apps.orEmpty()
    val selected = prefs.splitPackages
    val filtered = remember(allApps, query, showSystem, selectedOnly, selected) {
        val needle = query.trim().lowercase()
        allApps.filter { app ->
            val matchesQuery = needle.isEmpty() ||
                app.label.lowercase().contains(needle) ||
                app.packageName.lowercase().contains(needle)
            val matchesSystem = showSystem || !app.isSystem
            val matchesSelected = !selectedOnly || app.packageName in selected
            matchesQuery && matchesSystem && matchesSelected
        }.sortedWith(
            compareBy<InstalledApp>(
                { it.packageName !in selected },
                { it.label.lowercase() },
            )
        )
    }

    val routingChanged = vpnState.active && (
        vpnState.splitMode != prefs.splitMode.name ||
            vpnState.splitPackages != prefs.splitPackages
        )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(JopesColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                text = "Раздельное туннелирование",
                style = MaterialTheme.typography.headlineMedium,
                color = JopesColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(18.dp))

        ModeSelector(mode = prefs.splitMode, onSelect = onSetMode)
        Spacer(Modifier.height(14.dp))

        if (routingChanged) {
            ReconnectHint(onReconnect = onReconnect)
            Spacer(Modifier.height(14.dp))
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
                onSelectVisible = {
                    onSetPackages(selected + filtered.map { it.packageName })
                },
            )
            Spacer(Modifier.height(10.dp))

            when {
                apps == null -> AppListSkeleton()
                filtered.isEmpty() -> EmptyApps(
                    text = if (selectedOnly && selected.isEmpty()) "Приложения не выбраны"
                    else "Ничего не найдено"
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = filtered,
                        key = { it.packageName },
                        contentType = { "app" },
                    ) { app ->
                        AppRow(
                            app = app,
                            selected = app.packageName in selected,
                            onToggle = {
                                val next = if (app.packageName in selected) {
                                    selected - app.packageName
                                } else {
                                    selected + app.packageName
                                }
                                onSetPackages(next)
                            },
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Весь трафик идёт через VPN, кроме самого приложения Jopes VPN.",
                style = MaterialTheme.typography.bodyMedium,
                color = JopesColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ModeSelector(mode: SplitTunnelMode, onSelect: (SplitTunnelMode) -> Unit) {
    val items = listOf(
        Triple(SplitTunnelMode.ALL, "Все приложения", "VPN для всего трафика"),
        Triple(SplitTunnelMode.ONLY_SELECTED, "Только выбранные", "VPN только для выбранных приложений"),
        Triple(SplitTunnelMode.EXCLUDE_SELECTED, "Исключить выбранные", "Выбранные приложения идут напрямую"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (item, title, subtitle) ->
            val active = mode == item
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (active) JopesColors.SurfaceRaised else JopesColors.Surface)
                    .then(
                        if (active) Modifier.border(1.dp, JopesColors.AccentStart.copy(alpha = 0.5f), shape)
                        else Modifier.border(1.dp, JopesColors.Outline, shape)
                    )
                    .clickable { onSelect(item) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = JopesColors.TextPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = JopesColors.TextSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (active) JopesColors.AccentStart else Color.Transparent)
                        .then(
                            if (!active) Modifier.border(1.5.dp, JopesColors.Outline, CircleShape)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReconnectHint(onReconnect: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(JopesColors.Warning.copy(alpha = 0.12f))
            .border(1.dp, JopesColors.Warning.copy(alpha = 0.35f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Настройки изменены. Переподключите VPN.",
            style = MaterialTheme.typography.bodySmall,
            color = JopesColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(10.dp))
        Text(
            text = "Переподключить",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = JopesColors.Warning,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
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
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141416))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = JopesColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Поиск приложения или пакета",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JopesColors.TextSecondary,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = JopesColors.TextPrimary),
                    cursorBrush = SolidColor(JopesColors.AccentStart),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Очистить",
                    tint = JopesColors.TextSecondary,
                    modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterPill("Все", !selectedOnly, { onSelectedOnlyChange(false) })
            FilterPill("Выбранные $selectedCount", selectedOnly, { onSelectedOnlyChange(true) })
            Spacer(Modifier.weight(1f))
            SmallAction("Системные", showSystem, { onShowSystemChange(!showSystem) })
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Выбрать все",
                style = MaterialTheme.typography.labelMedium,
                color = JopesColors.AccentStart,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSelectVisible).padding(vertical = 4.dp),
            )
            if (selectedCount > 0) {
                Text(
                    text = "Очистить",
                    style = MaterialTheme.typography.labelMedium,
                    color = JopesColors.TextSecondary,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClear).padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (active) JopesColors.AccentDeepGradient else SolidColor(JopesColors.SurfaceRaised))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) Color.White else JopesColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun SmallAction(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (active) JopesColors.AccentStart else JopesColors.TextSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

@Composable
private fun AppRow(app: InstalledApp, selected: Boolean, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Color(0xFF1F1712) else JopesColors.Surface)
            .then(
                if (selected) Modifier.border(1.dp, JopesColors.AccentStart.copy(alpha = 0.4f), shape)
                else Modifier.border(1.dp, JopesColors.Outline, shape)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(JopesColors.SurfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            val icon = app.icon
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
            } else {
                Text(
                    text = app.label.take(1).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = JopesColors.TextPrimary,
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = JopesColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = JopesColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) JopesColors.AccentStart else Color.Transparent)
                .then(
                    if (!selected) Modifier.border(1.5.dp, JopesColors.Outline, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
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
                    .clip(RoundedCornerShape(14.dp))
                    .background(JopesColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(Modifier.size(38.dp))
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    SkeletonBox(Modifier.fillMaxWidth(0.55f).height(13.dp))
                    Spacer(Modifier.height(6.dp))
                    SkeletonBox(Modifier.fillMaxWidth(0.35f).height(10.dp))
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
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = JopesColors.TextSecondary,
        )
    }
}
