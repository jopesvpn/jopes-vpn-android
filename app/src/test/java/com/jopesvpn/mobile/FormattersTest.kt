package com.jopesvpn.mobile

import com.jopesvpn.mobile.ui.formatBytes
import com.jopesvpn.mobile.ui.formatDuration
import com.jopesvpn.mobile.ui.formatExpiry
import com.jopesvpn.mobile.ui.formatPlanTitle
import com.jopesvpn.mobile.ui.formatRub
import com.jopesvpn.mobile.ui.formatSpeed
import com.jopesvpn.mobile.ui.formatMbps
import com.jopesvpn.mobile.ui.formatUpdateNotes
import com.jopesvpn.mobile.ui.statusColor
import com.jopesvpn.mobile.ui.statusLabel
import com.jopesvpn.mobile.ui.subscriptionError
import com.jopesvpn.mobile.ui.theme.JopesColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {
    private val defaultLocale = java.util.Locale.getDefault()

    @org.junit.After
    fun restoreLocale() {
        java.util.Locale.setDefault(defaultLocale)
    }

    @Test
    fun durationUsesTabularClockFormat() {
        assertEquals("00:00:00", formatDuration(0))
        assertEquals("01:02:03", formatDuration(3723))
    }

    @Test
    fun bytesScale() {
        java.util.Locale.setDefault(java.util.Locale.US)
        assertEquals("512 Б", formatBytes(512))
        assertEquals("1.0 КБ", formatBytes(1024))
        assertEquals("2.00 ГБ", formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun speedHasOneDecimal() {
        java.util.Locale.setDefault(java.util.Locale.US)
        assertEquals("12.5", formatSpeed(12.5))
    }

    @Test
    fun russianLocaleUsesComma() {
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ru-RU"))
        assertEquals("12,5", formatSpeed(12.5))
        assertEquals("97,8 Мбит/с", formatMbps(97.8))
    }

    @Test
    fun sensitiveDataIsMasked() {
        val masked = com.jopesvpn.mobile.ui.sanitizeError("connect to 203.0.113.10:2443 failed")
        assertEquals(false, masked.contains("203.0.113.10"))
        assertEquals(false, masked.contains("2443"))
    }

    @Test
    fun expiryFormatsIsoAndInfinity() {
        assertEquals("05.01.2027", formatExpiry("2027-01-05T12:30:00+00:00"))
        assertEquals("∞", formatExpiry("2099-01-01T00:00:00+00:00"))
        assertNull(formatExpiry(null))
    }

    @Test
    fun rubSplitsThousands() {
        assertEquals("1 299 ₽", formatRub(129900))
        assertEquals("299 ₽", formatRub(29900))
    }

    @Test
    fun statusesAreMappedToRussian() {
        assertEquals("Активна", statusLabel("ACTIVE"))
        assertEquals("Истекла", statusLabel("EXPIRED"))
        assertEquals("Лимит", statusLabel("LIMITED"))
        assertEquals("Отключена", statusLabel("DISABLED"))
    }

    @Test
    fun subscriptionErrorsAreSpecific() {
        assertEquals(true, subscriptionError("DISABLED", null)?.contains("отключена"))
        assertEquals(true, subscriptionError("EXPIRED", null)?.contains("истекла"))
        assertEquals(true, subscriptionError("LIMITED", null)?.contains("Лимит"))
        assertNull(subscriptionError("ACTIVE", null))
    }

    @Test
    fun updateNotesUseOnlyChangesSection() {
        val notes = "# Jopes VPN 0.1.0-beta.3\n\nВерсия: `0.1.0-beta.3`\n\n## Изменения\n\n- Исправлена кнопка питания\n- Остановка VPN\n\n## APK\n\n| Файл |"
        assertEquals("Исправлена кнопка питания\nОстановка VPN", formatUpdateNotes(notes))
        assertEquals("", formatUpdateNotes(""))
    }

    @Test
    fun planTitleKeepsOnlyPlanName() {
        assertEquals("PREMIUM", formatPlanTitle("PREMIUM · безлимит"))
        assertEquals("Подписка", formatPlanTitle("Подписка"))
    }
}
