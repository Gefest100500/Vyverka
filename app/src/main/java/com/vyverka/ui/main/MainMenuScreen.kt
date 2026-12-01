package com.vyverka.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.BuildConfig
import com.vyverka.ui.theme.CoreColors
import com.vyverka.ui.theme.GlassBackground
import com.vyverka.ui.theme.GlassCard

/** Главный экран: выбор режима работы — полный пересчёт, ОС и МБП, настройки. */
@Composable
fun MainMenuScreen(
    onFullRecount: () -> Unit,
    onOs: () -> Unit,
    onSettings: () -> Unit,
) {
    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(56.dp))
            Text(
                "Core Mobile",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = CoreColors.Text,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Выберите, с чем работаем",
                fontSize = 14.sp,
                color = CoreColors.TextDim,
            )
            Spacer(Modifier.height(30.dp))

            GlassModeCard(
                icon = Icons.Outlined.Checklist,
                title = "Полный пересчёт",
                subtitle = "Адреса, паллеты, товар в пути и ДМП",
                accent = CoreColors.Accent,
                onClick = onFullRecount,
            )
            Spacer(Modifier.height(14.dp))
            GlassModeCard(
                icon = Icons.Outlined.Inventory2,
                title = "ОС и МБП",
                subtitle = "Ведомость основных средств и МБП",
                accent = Color(0xFFE0A040),
                onClick = onOs,
            )
            Spacer(Modifier.height(14.dp))
            GlassModeCard(
                icon = Icons.Outlined.Settings,
                title = "Настройки",
                subtitle = "Общие, полный пересчёт и ОС и МБП",
                accent = CoreColors.TextDim,
                onClick = onSettings,
            )

            Spacer(Modifier.height(36.dp))
            Text(
                "Версия ${BuildConfig.VERSION_NAME}",
                fontSize = 12.sp,
                color = CoreColors.TextDim,
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun GlassModeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    GlassCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = 0.32f),
                                accent.copy(alpha = 0.12f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
