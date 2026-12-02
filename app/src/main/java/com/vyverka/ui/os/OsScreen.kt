package com.vyverka.ui.os

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.data.OsItem
import com.vyverka.data.OsStore
import com.vyverka.ui.theme.GlassCard
import com.vyverka.ui.theme.GlassRow
import com.vyverka.util.exportOsAll
import com.vyverka.util.shareFile

private data class OsTab(val title: String, val icon: ImageVector)

private val osTabs = listOf(
    OsTab("Ведомости", Icons.Outlined.Inventory2),
    OsTab("Документы", Icons.Outlined.Description),
    OsTab("Фото", Icons.Outlined.PhotoCamera),
)

private data class OsSheet(val kind: String, val title: String, val icon: ImageVector)

private val osSheets = listOf(
    OsSheet(OsItem.KIND_OS, "ОС", Icons.Outlined.Inventory2),
    OsSheet(OsItem.KIND_MBP, "МБП", Icons.Outlined.Inventory2),
    OsSheet(OsItem.KIND_OTHER, "Другое", Icons.Outlined.Build),
)

/**
 * «ОС и МБП»: вкладка «Ведомости» с тремя стеклянными карточками,
 * внутри каждой — поиск, ввод количества и автоотметка.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OsScreen(
    store: OsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var openKind by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (openKind != null) openKind = null else onBack()
    }

    if (openKind != null) {
        val sheet = osSheets.first { it.kind == openKind }
        OsSheetScreen(
            store = store,
            sheet = sheet,
            onBack = { openKind = null },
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
                0 -> SheetsHub(store = store, onOpen = { openKind = it })
                1 -> DocumentsTab()
                else -> PhotoTab()
            }
        }
    }
}

@Composable
private fun SheetsHub(store: OsStore, onOpen: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        osSheets.forEach { sheet ->
            val items = store.items(sheet.kind)
            val matched = items.count { it.state == 1 }
            GlassCard(onClick = { onOpen(sheet.kind) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        sheet.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sheet.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (items.isEmpty()) "ведомость пуста" else "отмечено $matched из ${items.size}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OsSheetScreen(
    store: OsStore,
    sheet: OsSheet,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val items = store.items(sheet.kind)
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }

    val filtered = remember(items.toList(), query) {
        val words = query.trim().lowercase().split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) items.toList()
        else items.filter { item ->
            val name = item.name.lowercase()
            words.any { name.contains(it) }
        }
    }
    val matched = items.count { it.state == 1 }
    val mismatched = items.count { it.state == 2 }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(sheet.title, fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { searchOpen = !searchOpen }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Поиск")
                    }
                    if (sheet.kind == OsItem.KIND_OTHER) {
                        IconButton(onClick = { addOpen = true }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Добавить строку")
                        }
                    }

                    IconButton(onClick = { clearOpen = true }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Очистить")
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Поиск по названию") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(6.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Отмечено $matched из ${items.size}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (mismatched > 0) {
                        Text("Не совпало: $mismatched", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
                Text(
                    if (items.isEmpty()) "" else "${matched * 100 / items.size}%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { if (items.isEmpty()) 0f else matched.toFloat() / items.size },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    OsRow(
                        item = item,
                        onEntered = { store.setEntered(item.id, sheet.kind, it) },
                        onDelete = if (sheet.kind == OsItem.KIND_OTHER) {
                            { store.deleteOther(item.id) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    if (addOpen) {
        AddRowDialog(
            onDismiss = { addOpen = false },
            onAdd = { name, qty ->
                store.addOther(name, qty)
                addOpen = false
            },
        )
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить «${sheet.title}»?") },
            text = { Text("Удалятся все позиции — ${items.size} строк.") },
            confirmButton = {
                TextButton(onClick = {
                    store.clear(sheet.kind)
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
private fun OsRow(item: OsItem, onEntered: (Double?) -> Unit, onDelete: (() -> Unit)? = null) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var value by remember(item.id) {
        mutableStateOf(TextFieldValue(item.entered?.let { qtyText(it) } ?: ""))
    }

    androidx.compose.runtime.LaunchedEffect(item.entered) {
        val text = item.entered?.let { qtyText(it) } ?: ""
        if (value.text != text) {
            value = TextFieldValue(text, selection = TextRange(text.length))
        }
    }

    fun openInput() {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    GlassRow(
        tint = when (item.state) {
            1 -> MaterialTheme.colorScheme.onSurface
            2 -> MaterialTheme.colorScheme.error
            else -> null
        },
        onClick = { openInput() },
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
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .height(38.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
                        androidx.compose.foundation.shape.RoundedCornerShape(50),
                    )
                    .focusRequester(focusRequester)
                    .onFocusChanged { state ->
                        if (state.isFocused) {
                            value = value.copy(selection = TextRange(value.text.length))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = value,
                    onValueChange = { updated ->
                        value = updated
                        val cleaned = updated.text.filter { it.isDigit() || it == '.' || it == ',' }
                        onEntered(cleaned.replace(',', '.').toDoubleOrNull())
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        if (value.text.isEmpty()) {
                            Text("шт", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        innerTextField()
                    },
                    modifier = Modifier.width(44.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (item.state == 2) Icons.Outlined.Close else Icons.Outlined.Check,
                contentDescription = null,
                tint = when (item.state) {
                    1 -> MaterialTheme.colorScheme.primary
                    2 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outline
                },
                modifier = Modifier.size(20.dp),
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Удалить строку",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
@Composable
private fun AddRowDialog(onDismiss: () -> Unit, onAdd: (String, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая строка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Наименование") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = qty,
                    onValueChange = { qty = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                    singleLine = true,
                    label = { Text("Количество") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onAdd(name, qty.replace(',', '.').toDoubleOrNull() ?: 0.0)
                },
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

private fun qtyText(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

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
