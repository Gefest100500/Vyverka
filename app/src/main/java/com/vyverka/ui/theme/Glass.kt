package com.vyverka.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Фон приложения: глубокая графитовая подложка с мягким красным свечением
 * сверху — под «стеклянные» карточки в стиле «Кор».
 */
@Composable
fun GlassBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF242424), Color(0xFF1B1B1B), Color(0xFF141414)),
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            CoreColors.Accent.copy(alpha = 0.22f),
                            CoreColors.Accent.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        content()
    }
}

/**
 * «Стеклянная» карточка: полупрозрачная заливка, светлая грань по краю
 * и мягкая тень. Подходит и как кликабельная, и как обычный контейнер.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val base = modifier
        .shadow(14.dp, shape, clip = false)
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.04f),
                ),
            ),
        )
        .border(
            BorderStroke(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.08f),
                    ),
                ),
            ),
            shape,
        )

    val clickable = if (onClick != null) base.clickable(onClick = onClick) else base

    Box(modifier = clickable) {
        if (tint != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(tint.copy(alpha = 0.22f)),
            )
        }
        content()
    }
}

/** Стеклянная панель для строк списка — чуть плотнее карточек. */
@Composable
fun GlassRow(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tint = tint,
        onClick = onClick,
        content = content,
    )
}
