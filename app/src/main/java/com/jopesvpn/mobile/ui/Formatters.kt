package com.jopesvpn.mobile.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, secs)
}

fun formatBytes(bytes: Long): String {
    val locale = Locale.getDefault()
    if (bytes < 1024) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(locale, "%.1f КБ", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(locale, "%.1f МБ", mb)
    return String.format(locale, "%.2f ГБ", mb / 1024.0)
}

fun formatSpeed(mbps: Double): String = String.format(Locale.getDefault(), "%.1f", mbps)

fun formatMbps(value: Double): String = String.format(Locale.getDefault(), "%.1f Мбит/с", value)

fun formatExpiry(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    if (iso.startsWith("2099")) return "∞"
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val date = parser.parse(iso.take(19)) ?: return null
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(date)
    }.getOrNull()
}

fun formatRub(minor: Int): String {
    val major = minor / 100
    return "${major.toString().reversed().chunked(3).joinToString(" ").reversed()} ₽"
}

fun statusLabel(status: String): String = when (status.uppercase()) {
    "ACTIVE" -> "Активна"
    "EXPIRED" -> "Истекла"
    "LIMITED" -> "Лимит"
    "DISABLED" -> "Отключена"
    else -> status.ifBlank { "—" }
}

@androidx.compose.runtime.Composable
fun statusColor(status: String): androidx.compose.ui.graphics.Color {
    val palette = com.jopesvpn.mobile.ui.theme.LocalJopesPalette.current
    return when (status.uppercase()) {
        "ACTIVE" -> palette.good
        "EXPIRED", "DISABLED" -> palette.danger
        "LIMITED" -> palette.warning
        else -> palette.textSecondary
    }
}

fun subscriptionError(status: String, fallback: String?): String? = when (status.uppercase()) {
    "DISABLED" -> "Подписка отключена. Напиши в бота для восстановления доступа."
    "EXPIRED" -> "Подписка истекла. Продли в боте, чтобы снова подключиться."
    "LIMITED" -> "Лимит трафика исчерпан. Продли или пополни в боте."
    else -> fallback
}

fun formatPlanTitle(title: String): String = title.substringBefore('·').trim().ifBlank { title }

fun formatFileSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes Б"
    bytes < 1024 * 1024 -> String.format(Locale.getDefault(), "%.0f КБ", bytes / 1024.0)
    else -> String.format(Locale.getDefault(), "%.1f МБ", bytes / (1024.0 * 1024.0))
}

fun daysUntil(iso: String?): Int? {
    if (iso.isNullOrBlank() || iso.startsWith("2099")) return null
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val date = parser.parse(iso.take(19)) ?: return null
        val diff = date.time - System.currentTimeMillis()
        kotlin.math.ceil(diff / 86_400_000.0).toInt().coerceAtLeast(0)
    }.getOrNull()
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "—"
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(millis))
}

fun maskIp(ip: String): String {
    val parts = ip.split('.')
    if (parts.size == 4) return "${parts[0]}.•••.•••.${parts[3]}"
    if (ip.contains(':')) return ip.take(4) + "••••"
    return "•••"
}

fun sanitizeError(message: String): String {
    val lower = message.lowercase()
    return when {
        lower.contains("timeout") || lower.contains("таймаут") || lower.contains("timed out") -> "Сервер не отвечает. Таймаут."
        lower.contains("unable to resolve") || lower.contains("unknown host") || lower.contains("resolve") -> "Нет сети или сервер не найден."
        lower.contains("network is unreachable") || lower.contains("no route") || lower.contains("нет соединения") -> "Нет интернета."
        lower.contains("refused") || lower.contains("unreachable") || lower.contains("недоступ") -> "Сервер недоступен."
        lower.contains("permission") || lower.contains("denied") -> "Нет разрешения на VPN."
        lower.contains("выберите хотя бы одно") -> "Выберите хотя бы одно приложение для раздельного туннеля."
        lower.contains("failed to listen") || lower.contains("address already in use") -> "Порт VPN занят. Нажмите «Повторить» ещё раз."
        lower.contains("did not start") || lower.contains("failed to start") || lower.contains("config error") || lower.contains("infra/conf") || lower.contains("parse json") || lower.contains("failed to parse") -> "Не удалось запустить VPN-ядро. Попробуйте другой сервер."
        else -> com.jopesvpn.network.ServerSpeedTester.maskSensitive(message) ?: "Ошибка подключения."
    }
}

data class UpdateSection(val title: String, val bullets: List<String>)

data class UpdateReport(
    val date: String?,
    val sizeBytes: Long?,
    val sections: List<UpdateSection>,
)

fun parseUpdateReport(notes: String, abiHint: String = ""): UpdateReport {
    val normalized = notes.replace("\r\n", "\n").trim()
    if (normalized.isEmpty()) return UpdateReport(null, null, emptyList())
    val lines = normalized.lines()
    val date = lines.firstOrNull { it.trim().startsWith("Дата:") }
        ?.substringAfter("Дата:")?.trim()?.takeIf { it.isNotBlank() }
    val sizeBytes = Regex("([\\w.-]+\\.apk)[^\\n]*\\|\\s*([\\d\\s]+?)\\s*Б")
        .findAll(normalized)
        .mapNotNull { m ->
            val name = m.groupValues[1].lowercase()
            val size = m.groupValues[2].filter { it.isDigit() }.toLongOrNull()
            if (size == null) null else name to size
        }
        .let { matches ->
            val hint = abiHint.lowercase()
            matches.firstOrNull { hint.isNotEmpty() && it.first.contains(hint) }?.second
                ?: matches.firstOrNull { it.first.contains("arm64") }?.second
                ?: matches.firstOrNull()?.second
        }
    val sections = mutableListOf<UpdateSection>()
    var title: String? = null
    val bullets = mutableListOf<String>()
    fun flush() {
        val currentTitle = title
        if (currentTitle != null && bullets.isNotEmpty()) {
            sections += UpdateSection(currentTitle, bullets.toList())
        }
        bullets.clear()
    }
    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("## ")) {
            flush()
            title = trimmed.removePrefix("## ").trim()
            continue
        }
        if (title == null) continue
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            val bullet = cleanMarkdown(trimmed.removePrefix("- ").removePrefix("* "))
            if (bullet.isNotBlank()) bullets += bullet
        }
    }
    flush()
    val filtered = sections.filter { section ->
        section.title.contains("измен", ignoreCase = true) ||
            section.title.contains("нового", ignoreCase = true) ||
            section.title.contains("changes", ignoreCase = true)
    }
    if (filtered.isNotEmpty()) return UpdateReport(date, sizeBytes, filtered)
    val fallback = formatUpdateNotes(notes).lines().filter { it.isNotBlank() }
    if (fallback.isEmpty()) return UpdateReport(date, sizeBytes, emptyList())
    return UpdateReport(date, sizeBytes, listOf(UpdateSection("Изменения", fallback)))
}

private fun cleanMarkdown(line: String): String =
    line.replace("`", "").replace(Regex("\\*\\*"), "").trim()

fun formatUpdateNotes(notes: String): String {
    val normalized = notes.replace("\r\n", "\n").trim()
    if (normalized.isEmpty()) return ""
    val section = extractSection(normalized, listOf("## Изменения", "## Что нового", "## Changes"))
    val body = section.ifBlank {
        normalized.lineSequence()
            .dropWhile { line -> line.startsWith("#") || line.isBlank() || line.contains("Версия:") || line.contains("versionCode:") || line.contains("Дата:") }
            .takeWhile { line -> !line.startsWith("## ") }
            .joinToString("\n")
            .trim()
    }
    val cleaned = body.lineSequence()
        .map { line ->
            line.trim()
                .removePrefix("- ").removePrefix("* ")
                .replace("`", "")
                .replace(Regex("\\*\\*"), "")
        }
        .filter { it.isNotBlank() }
        .take(6)
        .joinToString("\n")
    return cleaned.take(600)
}

private fun extractSection(notes: String, headings: List<String>): String {
    val lines = notes.lines()
    val start = lines.indexOfFirst { line -> headings.any { line.trim().equals(it, ignoreCase = true) } }
    if (start < 0) return ""
    val collected = mutableListOf<String>()
    for (index in start + 1 until lines.size) {
        val line = lines[index]
        if (line.trim().startsWith("## ")) break
        collected += line
    }
    return collected.joinToString("\n").trim()
}
