package com.jopesvpn.mobile.ui

import java.text.SimpleDateFormat
import java.util.Locale

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, secs)
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f КБ", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f МБ", mb)
    return String.format(Locale.US, "%.2f ГБ", mb / 1024.0)
}

fun formatSpeed(mbps: Double): String = String.format(Locale.US, "%.1f", mbps)

fun formatExpiry(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    if (iso.startsWith("2099")) return "∞"
    return runCatching {
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val date = parser.parse(iso.take(19)) ?: return null
        SimpleDateFormat("dd.MM.yyyy", Locale.US).format(date)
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

fun statusColor(status: String): androidx.compose.ui.graphics.Color = when (status.uppercase()) {
    "ACTIVE" -> com.jopesvpn.mobile.ui.theme.JopesColors.Success
    "EXPIRED", "DISABLED" -> com.jopesvpn.mobile.ui.theme.JopesColors.Error
    "LIMITED" -> com.jopesvpn.mobile.ui.theme.JopesColors.Warning
    else -> com.jopesvpn.mobile.ui.theme.JopesColors.TextSecondary
}

fun subscriptionError(status: String, fallback: String?): String? = when (status.uppercase()) {
    "DISABLED" -> "Подписка отключена. Напиши в бота для восстановления доступа."
    "EXPIRED" -> "Подписка истекла. Продли в боте, чтобы снова подключиться."
    "LIMITED" -> "Лимит трафика исчерпан. Продли или пополни в боте."
    else -> fallback
}

fun formatPlanTitle(title: String): String = title.substringBefore('·').trim().ifBlank { title }

fun formatMbps(value: Double): String = String.format(Locale.US, "%.1f Мбит/с", value)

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
