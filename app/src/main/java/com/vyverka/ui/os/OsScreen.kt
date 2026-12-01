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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.data.OsItem
import com.vyverka.data.OsStore
import com.vyverka.ui.imports.ImportKind
import com.vyverka.ui.imports.ImportScreen
import com.vyverka.ui.theme.GlassRow
import com.vyverka.util.ImportParser
import com.vyverka.util.exportOs
import com.vyverka.util.shareFile

private data class OsTab(val title: String, val icon: ImageVector)

private val osTabs = listOf(
    OsTab("ОС", Icons.Outlined.Inventory2),
    OsTab("МБП", Icons.Outlined.Inventory2),
    OsTab("Другое", Icons.Outlined.Build),
    OsTab("Документы", Icons.Outlined.Description),
    OsTab("Фото", Icons.Outlined.PhotoCamera),
)

/** Вкладка-ведомость: 0 — ОС, 1 — МБП, 2 — Другое производство. */
private fun kindOf(tab: Int): String = when (tab) {
    1 -> OsItem.KIND_MBP
    2 -> OsItem.KIND_OTHER
    else -> OsItem.KIND_OS
}

/**
 * «ОС и МБП»: две отдельные ведомости со своими данными.
 * Количество вводится вручную; отметка ставится при совпадении с ведомостью.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OsScreen(
    store: OsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var importTarget by remember { mutableStateOf<String?>(null) }
    var clearOpen by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    importTarget?.let { target ->
        ImportScreen(
            title = if (target == OsItem.KIND_MBP) "Импорт МБП" else "Импорт ОС",
            kind = ImportKind.OS,
            onCancel = { importTarget = null },
            onImport = { rows ->
                val parsed = ImportParser.os(rows, target)
                store.replaceAll(target, parsed.items, parsed.meta)
                importTarget = null
            },
        )
        return
    }

    val kind = kindOf(tab)
    val items = when (tab) {
        0 -> store.osItems
        1 -> store.mbpItems
        2 -> store.otherItems
        else -> store.osItems
    }
    val matched = items.count { it.state == 1 }
    val mismatched = items.count { it.state == 2 }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (tab == 2) "Другое производство" else osTabs[tab].title,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (tab <= 1) {
                        IconButton(onClick = { importTarget = kind }) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = "Импорт")
                        }
                    }
                    if (tab == 2) {
                        IconButton(onClick = { addOpen = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Добавить строку")
                        }
                    }
                    if (tab <= 2) {
                        IconButton(
                            onClick = {
                                if (items.isNotEmpty()) {
                                    shareFile(
                                        context,
                                        exportOs(context, items, store.meta(kind), kind),
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        osTabs[tab].title,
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
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                osTabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.title) },
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0, 1 -> OsListTab(
                    items = items,
                    matched = matched,
                    mismatched = mismatched,
                    onImport = { importTarget = kind },
                    onEntered = { id, value -> store.setEntered(id, kind, value) },
                )
                2 -> OtherListTab(items = items, onToggle = { store.toggleOther(it) }, onAdd = { addOpen = true })
                else -> PlaceholderTab(
                    icon = if (tab == 3) Icons.Outlined.Description else Icons.Outlined.PhotoCamera,
                    title = if (tab == 3) "Сканер документов" else "Фото Хо",
                    text = if (tab == 3) {
                        "Здесь будет съёмка документов, переименование, архив и отправка на почту."
                    } else {
                        "Съёмка на камеру и отправка всех снимков одним архивом."
                    },
                )
            }
        }
    }

    if (addOpen) {
        AddOtherDialog(
            onDismiss = { addOpen = false },
            onAdd = { store.addOther(it) },
        )
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить «${osTabs[tab].title}»?") },
            text = { Text("Удалятся все позиции — ${items.size} строк.") },
            confirmButton = {
                TextButton(onClick = {
                    store.clear(kind)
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
private fun OsListTab(
    items: List<OsItem>,
    matched: Int,
    mismatched: Int,
    onImport: () -> Unit,
    onEntered: (Long, Double?) -> Unit,
) {
    if (items.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Ведомость не загружена", fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Загрузите файл или обновитесь через GitHub.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onImport) { Text("Загрузить файл") }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Совпало $matched из ${items.size}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (mismatched > 0) {
                    Text("Не совпало: $mismatched", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                if (items.isEmpty()) "" else "${matched * 100 / items.size}%",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (items.isEmpty()) 0f else matched.toFloat() / items.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items, key = { it.id }) { item ->
                OsRow(item = item, onEntered = { onEntered(item.id, it) })
            }
        }
    }
}

@Composable
private fun OsRow(item: OsItem, onEntered: (Double?) -> Unit) {
    GlassRow(
        tint = when (item.state) {
            1 -> MaterialTheme.colorScheme.onSurface
            2 -> MaterialTheme.colorScheme.error
            else -> null
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                )
                Text(
                    (if (item.category.isNotBlank()) item.category + " · " else "") +
                        "в ведомости: ${qtyText(item.quantity)}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = item.entered?.let { qtyText(it) } ?: "",
                onValueChange = { text ->
                    val cleaned = text.filter { it.isDigit() || it == '.' || it == ',' }
                    onEntered(cleaned.replace(',', '.').toDoubleOrNull())
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                placeholder = { Text("кол-во", fontSize = 12.sp) },
                modifier = Modifier.width(92.dp),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, textAlign = TextAlign.End),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = when (item.state) {
                    1 -> Icons.Outlined.Check
                    2 -> Icons.Outlined.Close
                    else -> Icons.Outlined.Check
                },
                contentDescription = null,
                tint = when (item.state) {
                    1 -> MaterialTheme.colorScheme.primary
                    2 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outline
                },
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun qtyText(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

@Composable
private fun OtherListTab(
    items: List<OsItem>,
    onToggle: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    if (items.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Список пуст", fontSize = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Добавьте первую строку кнопкой «+».",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onAdd) { Text("Добавить строку") }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "Отмечено ${items.count { it.state == 1 }} из ${items.size}",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items, key = { it.id }) { item ->
                GlassRow(
                    tint = if (item.state == 1) MaterialTheme.colorScheme.onSurface else null,
                    onClick = { onToggle(item.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = item.state == 1,
                            onCheckedChange = { onToggle(item.id) },
                        )
                        Text(
                            item.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddOtherDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая строка") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Наименование") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    onAdd(text)
                    onDismiss()
                },
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}
@Composable
private fun PlaceholderTab(icon: ImageVector, title: String, text: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
