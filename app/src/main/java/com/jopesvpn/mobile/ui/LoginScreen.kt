package com.jopesvpn.mobile.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jopesvpn.mobile.ui.components.JopesLogo
import com.jopesvpn.mobile.ui.theme.JopesColors
import com.jopesvpn.mobile.ui.theme.rememberGlassState
import com.jopesvpn.mobile.ui.theme.glass

private const val KEY_PATTERN = "^[a-f0-9]{32}\\.[A-Za-z0-9_-]{43}$"
private const val BOT_URL = "https://t.me/JopesVPNBot?start=cabinet"

@Composable
fun LoginScreen(
    loading: Boolean,
    error: String?,
    initialKey: String? = null,
    onInitialKeyConsumed: () -> Unit = {},
    onLogin: (String) -> Unit,
) {
    var key by remember { mutableStateOf("") }
    LaunchedEffect(initialKey) {
        if (!initialKey.isNullOrBlank()) {
            key = initialKey
            onInitialKeyConsumed()
        }
    }
    val trimmed = key.trim()
    val keyValid = remember(trimmed) { Regex(KEY_PATTERN).matches(trimmed) }
    val context = LocalContext.current
    val glass = rememberGlassState(blur = false)
    val palette = JopesColors.palette

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(palette.surface1)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                JopesLogo(size = 52.dp)
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Jopes VPN",
                style = MaterialTheme.typography.headlineLarge,
                color = palette.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Быстрый и приватный доступ\nбез лишних настроек",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(glass, RoundedCornerShape(22.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = "Вход по ключу",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Получи одноразовый ключ в Telegram-боте и вставь его сюда.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { value ->
                        key = value.trim().filterNot(Char::isWhitespace)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Ключ из сообщения бота") },
                    singleLine = true,
                    enabled = !loading,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.brand,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                        focusedContainerColor = Color(0xFF141416),
                        unfocusedContainerColor = Color(0xFF141416),
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.brand,
                        focusedPlaceholderColor = palette.textSecondary,
                        unfocusedPlaceholderColor = palette.textSecondary,
                    ),
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (!keyValid && trimmed.isNotEmpty() && !loading) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Ключ неполный. Скопируй его целиком из сообщения бота.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (!loading && keyValid) SolidColor(palette.brand)
                            else androidx.compose.ui.graphics.SolidColor(palette.surface2)
                        )
                        .clickable(enabled = !loading && keyValid) { onLogin(trimmed) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.textSecondary,
                            )
                            Spacer(Modifier.size(10.dp))
                            Text("Входим…", style = MaterialTheme.typography.labelLarge.copy(color = palette.textSecondary))
                        }
                    } else {
                        Text(
                            text = "Войти",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (keyValid) Color.White else palette.textSecondary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .glass(glass, RoundedCornerShape(16.dp))
                    .clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BOT_URL))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.jopesvpn.mobile.R.drawable.ic_telegram),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Получить ключ в Telegram",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Ключ действует 5 минут и подходит для одного входа.\nНе пересылай его другим людям.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
