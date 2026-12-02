package com.vyverka.ui.pallets

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.AppNavBar
import com.vyverka.data.PalletItem
import com.vyverka.ui.theme.GlassRow
import com.vyverka.data.PalletStore
import com.vyverka.ui.imports.ImportKind
import com.vyverka.ui.imports.ImportScreen
import com.vyverka.util.ImportParser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.outlined.MoreVert

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PalletsScreen(
    store: PalletStore,
    tab: Int,
    onTab: (Int) -> Unit,
) {
    val items = store.items
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(PalletFilter.ALL) }
    var importOpen by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    if (importOpen) {
        ImportScreen(
            title = "Импорт паллет",
            kind = ImportKind.PALLETS,
            onCancel = { importOpen = false },
            onImport = { rows ->
                val parsed = ImportParser.pallets(rows)
                store.replaceAll(parsed.items, parsed.meta)
                importOpen = false
            },
        )
        return
    }

    val visible = items
        .filter { item ->
            (query.isBlank() || item.number.contains(query.trim(), ignoreCase = true)) &&
                when (filter) {
                    PalletFilter.ALL -> true
                    PalletFilter.NOT_FOUND -> item.state == 0
                }
        }
        .sortedWith(
            compareBy(
                { it.number.trim().toLongOrNull() ?: Long.MAX_VALUE },
                { it.number },
            )
        )
    val done = items.count { it.state != 0 }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Выверка паллет", fontWeight = FontWeight.SemiBold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    actions = {
                        IconButton(onClick = { searchOpen = !searchOpen }) {
                            Icon(Icons.Outlined.Search, contentDescription = "Поиск")
                        }
                        Text(
                            "$done / ${items.size}",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    },
                )
                LinearProgressIndicator(
                    progress = { if (items.isEmpty()) 0f else done.toFloat() / items.size },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        },
        bottomBar = { AppNavBar(selected = tab, onSelect = onTab) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    placeholder = { Text("Поиск по номеру паллеты") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                )
                Spacer(Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PalletFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label, fontSize = 13.sp) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Icon(
                            Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Паллет пока нет", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Загрузите файл с паллетами — появится список: номер, количество товара, отметка есть/нет.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(visible, key = { it.id }) { item ->
                        PalletRow(item = item, onChange = { store.setState(item.id, it) })
                    }
                }
            }
        }
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить паллеты?") },
            text = { Text("Удалятся все паллеты и отметки — ${items.size} строк.") },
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

private enum class PalletFilter(val label: String) {
    ALL("Все"),
    NOT_FOUND("Не найдено"),
}

@Composable
private fun PalletRow(item: PalletItem, onChange: (Int) -> Unit) {
    val haptic = com.vyverka.util.rememberHapticTap()
    fun tap(action: () -> Unit) {
        haptic()
        action()
    }

    val tint = when (item.state) {
        1 -> MaterialTheme.colorScheme.onSurface
        2 -> MaterialTheme.colorScheme.error
        else -> null
    }
    GlassRow(
        tint = tint,
        onClick = { tap { onChange(if (item.state == 1) 0 else 1) } },
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.state == 1,
                onCheckedChange = { checked -> tap { onChange(if (checked) 1 else 0) } },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Паллета ${item.number}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "поз: " + if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { tap { onChange(if (item.state == 2) 0 else 2) } }, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Block,
                    contentDescription = "Нет паллеты",
                    tint = if (item.state == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
