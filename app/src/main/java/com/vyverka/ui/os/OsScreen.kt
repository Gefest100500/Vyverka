package com.vyverka.ui.os

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.data.OsItem
import com.vyverka.data.OsStore
import com.vyverka.ui.imports.ImportKind
import com.vyverka.ui.imports.ImportScreen
import com.vyverka.util.ImportParser
import com.vyverka.util.exportOs
import com.vyverka.util.shareFile

/**
 * «ОС и МБП»: отдельная ведомость со своими данными, не связанная
 * с полным пересчётом. Импорт, отметки «есть/нет», экспорт расхождений.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OsScreen(
    store: OsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val items = store.items
    var importOpen by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    if (importOpen) {
        ImportScreen(
            title = "Импорт ОС и МБП",
            kind = ImportKind.OS,
            onCancel = { importOpen = false },
            onImport = { rows ->
                val parsed = ImportParser.os(rows)
                store.replaceAll(parsed.items, parsed.meta)
                importOpen = false
            },
        )
        return
    }

    val checked = items.count { it.state == 1 }
    val missing = items.count { it.state == 2 }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("ОС и МБП", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { importOpen = true }) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = "Импорт")
                    }
                    IconButton(
                        onClick = {
                            if (items.isNotEmpty()) {
                                shareFile(
                                    context,
                                    exportOs(context, items, store.meta),
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "ОС и МБП",
                                )
                            }
                        },
                        enabled = items.isNotEmpty(),
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = "Экспорт")
                    }
                    IconButton(onClick = { clearOpen = true }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Очистить")
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (items.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Отмечено $checked из ${items.size}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (missing > 0) {
                            Text(
                                "Нет: $missing",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Text(
                        if (items.isEmpty()) "" else "${checked * 100 / items.size}%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { if (items.isEmpty()) 0f else checked.toFloat() / items.size },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(8.dp))
            }

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("Ведомость не загружена", fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Загрузите файл с наименованиями позиций и количеством.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { importOpen = true }) { Text("Загрузить файл") }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        OsRow(item = item, onChange = { store.setState(item.id, it) })
                    }
                }
            }
        }
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить ведомость?") },
            text = { Text("Удалятся все позиции ОС и МБП — ${items.size} строк.") },
            confirmButton = {
                TextButton(onClick = {
                    store.clear()
                    clearOpen = false
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { clearOpen = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun OsRow(item: OsItem, onChange: (Int) -> Unit) {
    val background = when (item.state) {
        1 -> MaterialTheme.colorScheme.tertiaryContainer
        2 -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        onClick = { onChange(if (item.state == 1) 0 else 1) },
        color = background,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.state == 1,
                onCheckedChange = { checked -> onChange(if (checked) 1 else 0) },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "кол-во: " + if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onChange(if (item.state == 2) 0 else 2) }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Block,
                    contentDescription = "Нет позиции",
                    tint = if (item.state == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
