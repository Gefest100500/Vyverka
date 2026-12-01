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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.BuildConfig
import com.vyverka.data.OsItem
import com.vyverka.data.OsStore
import com.vyverka.data.UpdatePrefs
import com.vyverka.ui.imports.ImportKind
import com.vyverka.ui.imports.ImportScreen
import com.vyverka.util.ImportParser
import com.vyverka.util.LabelPrint
import com.vyverka.util.exportOs
import com.vyverka.util.shareFile

private data class OsTab(val title: String, val icon: ImageVector)

private val osTabs = listOf(
    OsTab("Ведомость", Icons.Outlined.Inventory2),
    OsTab("Документы", Icons.Outlined.Description),
    OsTab("Фото", Icons.Outlined.PhotoCamera),
    OsTab("Настройки", Icons.Outlined.Settings),
)

/**
 * «ОС и МБП»: отдельный режим со своей ведомостью, документами, фото и настройками.
 * Не связан с полным пересчётом.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OsScreen(
    store: OsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val items = store.items
    var tab by remember { mutableIntStateOf(0) }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(osTabs[tab].title, fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    if (tab == 0) {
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
                0 -> OsListTab(store = store, onImport = { importOpen = true })
                1 -> PlaceholderTab(
                    icon = Icons.Outlined.Description,
                    title = "Сканер документов",
                    text = "Здесь будет съёмка документов, автоматическое переименование, архив и отправка на почту. Пока раздел в разработке.",
                )
                2 -> PlaceholderTab(
                    icon = Icons.Outlined.PhotoCamera,
                    title = "Фото Хо",
                    text = "Съёмка на камеру и отправка всех снимков одним архивом. Пока раздел в разработке.",
                )
                else -> OsSettingsTab(store = store)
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
private fun OsListTab(store: OsStore, onImport: () -> Unit) {
    val items = store.items
    val checked = items.count { it.state == 1 }
    val missing = items.count { it.state == 2 }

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
                    "Отмечено $checked из ${items.size}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (missing > 0) {
                    Text("Нет: $missing", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                "${checked * 100 / items.size}%",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { checked.toFloat() / items.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))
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
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun OsSettingsTab(store: OsStore) {
    val context = LocalContext.current
    val updatePrefs = remember { UpdatePrefs(context) }
    var autoUpdate by remember { mutableStateOf(updatePrefs.autoCheck) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            "ПРИНТЕР",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Печать этикеток", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Проверка печати на принтере: штрихкод и адрес.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Print, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    TextButton(onClick = { LabelPrint.printLabel(context, "S10001", "ТЗ·СТ·Р07·07.1·03") }) {
                        Text("Тестовая этикетка")
                    }
                }
            }
        }

        Text(
            "ФАЙЛЫ",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Экспорт ведомости", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Excel с листом «Позиции» и листом «Расхождения».",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    TextButton(
                        enabled = store.items.isNotEmpty(),
                        onClick = {
                            shareFile(
                                context,
                                exportOs(context, store.items, store.meta),
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "ОС и МБП",
                            )
                        },
                    ) { Text("Экспортировать") }
                }
            }
        }

        Text(
            "ОБНОВЛЕНИЯ",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Автообновление", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Проверять новую версию при запуске",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoUpdate,
                    onCheckedChange = {
                        autoUpdate = it
                        updatePrefs.autoCheck = it
                    },
                )
            }
        }

        Text(
            "О ПРОГРАММЕ",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, contentDescription = null)
                Spacer(Modifier.size(10.dp))
                Text("Выверка ${BuildConfig.VERSION_NAME}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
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
