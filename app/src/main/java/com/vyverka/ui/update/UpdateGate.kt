package com.vyverka.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.BuildConfig
import com.vyverka.data.UpdateChecker
import com.vyverka.data.UpdatePrefs
import com.vyverka.requestNotificationPermission
import com.vyverka.util.ApkInstall
import com.vyverka.util.UpdateNotify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Проверка обновлений при запуске приложения — независимо от выбранного режима.
 * Показывает диалог, если на Яндекс.Диске есть версия новее.
 */
@Composable
fun UpdateGate() {
    val context = LocalContext.current
    val updatePrefs = remember { UpdatePrefs(context) }
    val scope = rememberCoroutineScope()

    var availableUpdate by remember { mutableStateOf<UpdateChecker.Update?>(null) }
    var updateVisible by remember { mutableStateOf(false) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableFloatStateOf(0f) }
    var updateError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!updatePrefs.autoCheck) return@LaunchedEffect
        requestNotificationPermission(context)
        val found = withContext(Dispatchers.IO) {
            runCatching { UpdateChecker.check() }.getOrNull()
        } ?: return@LaunchedEffect
        availableUpdate = found
        updateVisible = true
        UpdateNotify.show(context, found.version)
    }

    val update = availableUpdate ?: return
    if (!updateVisible) return

    AlertDialog(
        onDismissRequest = { if (!updateBusy) updateVisible = false },
        title = { Text("Доступна версия ${update.version}") },
        text = {
            Column {
                Text("Установлена ${BuildConfig.VERSION_NAME}. Скачать обновление?")
                if (updateBusy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { updateProgress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("${(updateProgress * 100).toInt()}%", fontSize = 12.sp)
                }
                updateError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !updateBusy,
                onClick = {
                    updateError = null
                    updateBusy = true
                    updateProgress = 0f
                    scope.launch {
                        val file = File(context.cacheDir, "updates/Vyverka-${update.version}.apk")
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                UpdateChecker.download(update.url, file) { value ->
                                    updateProgress = value
                                }
                            }
                            file
                        }
                        updateBusy = false
                        result.onSuccess { apk ->
                            if (!ApkInstall.install(context, apk)) {
                                updateError = "Разрешите установку из неизвестных источников и нажмите «Обновить» ещё раз"
                            }
                        }.onFailure {
                            updateError = it.message ?: "Не удалось скачать обновление"
                        }
                    }
                },
            ) { Text(if (updateBusy) "Скачивание…" else "Обновить") }
        },
        dismissButton = {
            TextButton(enabled = !updateBusy, onClick = { updateVisible = false }) {
                Text("Позже")
            }
        },
    )
}
