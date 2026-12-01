package com.vyverka.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Короткая вибро-отдача на действие. Возвращает функцию, которую
 * вызывают перед изменением отметки — чтобы срабатывало и на строке,
 * и на чекбоксе, и на кнопке «нет».
 */
@Composable
fun rememberHapticTap(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) {
        { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
}
