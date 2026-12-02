package com.vyverka.ui.waybills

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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.AppNavBar
import com.vyverka.data.ImportMeta
import com.vyverka.data.WAYBILL_COMMENTS
import com.vyverka.data.WaybillItem
import com.vyverka.ui.theme.GlassRow
import com.vyverka.data.WaybillStore
import com.vyverka.data.matchesTail
import com.vyverka.util.exportWaybills
import com.vyverka.util.shareFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.outlined.MoreVert

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaybillsScreen(
    store: WaybillStore,
    tab: Int,
    onTab: (Int) -> Unit,
) {
    val context = LocalContext.current
    val items = store.items

    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var onlyBlank by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<WaybillItem?>(null) }
    var bulkOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val visible = remember(items.toList(), query, onlyBlank) {
        items.filter { item ->
            matchesTail(item.cart, query) && (!onlyBlank || item.comment.isBlank())
        }
    }

    val done = items.count { it.comment.isNotBlank() }
    val total = items.size
    val blankVisible = visible.count { it.comment.isBlank() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Товар в пути", fontWeight = FontWeight.SemiBold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    actions = {
                        IconButton(onClick = { searchOpen = !searchOpen }) {
                            Icon(Icons.Outlined.Search, contentDescription = "Поиск")
                        }
                        Text(
                            "$done / $total",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    },
                )
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else done.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        },
        bottomBar = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Без комментария: $blankVisible",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { bulkOpen = true },
                        enabled = blankVisible > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) { Text("Проставить всем", fontSize = 12.sp) }
                }
                AppNavBar(selected = tab, onSelect = onTab)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    placeholder = { Text("Поиск по последним 4 цифрам тележки") },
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
                FilterChip(
                    selected = !onlyBlank,
                    onClick = { onlyBlank = false },
                    label = { Text("Все", fontSize = 13.sp) },
                )
                FilterChip(
                    selected = onlyBlank,
                    onClick = { onlyBlank = true },
                    label = { Text("Без комментария", fontSize = 13.sp) },
                )
            }
            Spacer(Modifier.height(4.dp))

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                        Icon(
                            Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Товаров в пути нет", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Загрузите выгрузку «Товар в пути» — здесь появятся операции приёмки.",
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
                        WaybillRow(item = item, onClick = { target = item })
                    }
                }
            }
        }
    }

    target?.let { item ->
        AlertDialog(
            onDismissRequest = { target = null },
            title = {
                Column {
                    Text(
                        item.contractor.ifBlank { item.operation },
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${item.opDate.ifBlank { "—" }}   ·   ${money(item.amount)} ₽",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            text = {
                Column {
                    Text(
                        "Тележка: ${item.cart.ifBlank { "—" }}   ·   поз: " +
                            if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString(),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    WAYBILL_COMMENTS.forEach { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                comment,
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp,
                                fontWeight = if (item.comment == comment) FontWeight.Bold else FontWeight.Normal,
                                color = if (item.comment == comment) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                            TextButton(onClick = {
                                store.setComment(item.id, comment)
                                target = null
                            }) { Text("Выбрать") }
                        }
                    }
                    if (item.comment.isNotBlank()) {
                        TextButton(onClick = {
                            store.setComment(item.id, "")
                            target = null
                        }) { Text("Снять комментарий") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { target = null }) { Text("Закрыть") }
            },
        )
    }

    if (bulkOpen) {
        AlertDialog(
            onDismissRequest = { bulkOpen = false },
            title = { Text("Проставить комментарий") },
            text = {
                Column {
                    Text(
                        "Проставится $blankVisible записям без комментария:",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    WAYBILL_COMMENTS.forEach { comment ->
                        TextButton(onClick = {
                            val ids = visible.filter { it.comment.isBlank() }.map { it.id }.toSet()
                            store.bulkComment(comment) { it.id in ids }
                            bulkOpen = false
                        }) { Text(comment, fontSize = 13.sp) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { bulkOpen = false }) { Text("Отмена") } },
        )
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить «Товар в пути»?") },
            text = { Text("Удалятся все записи и комментарии — ${items.size} строк.") },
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
private fun WaybillRow(item: WaybillItem, onClick: () -> Unit) {
    val filled = item.comment.isNotBlank()
    GlassRow(
        tint = if (filled) MaterialTheme.colorScheme.onSurface else null,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                item.contractor.ifBlank { item.operation },
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${item.opDate.ifBlank { "—" }}   ·   ${money(item.amount)} ₽   ·   ${formatQty(item.quantity)} поз.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "тележка ${item.cart.ifBlank { "—" }}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (filled) {
                Spacer(Modifier.height(6.dp))
                Text(
                    item.comment,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun formatQty(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

private fun money(value: Double): String {
    val format = java.text.NumberFormat.getNumberInstance(java.util.Locale("ru", "RU"))
    format.minimumFractionDigits = 2
    format.maximumFractionDigits = 2
    return format.format(value)
}
