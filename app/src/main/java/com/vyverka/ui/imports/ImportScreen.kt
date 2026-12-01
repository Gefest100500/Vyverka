package com.vyverka.ui.imports

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.util.ImportParser
import com.vyverka.util.TableReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ImportKind { LOCATIONS, PALLETS, WAYBILLS, OS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    title: String,
    kind: ImportKind,
    onCancel: () -> Unit,
    onImport: (List<List<String>>) -> Unit,
) {
    val context = LocalContext.current
    var fileName by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler { onCancel() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        error = null
        scope.launch {
            runCatching {
                val name = withContext(Dispatchers.IO) {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "файл"
                }
                val table = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { TableReader.read(name, it) }
                        ?: error("Не удалось открыть файл")
                }
                fileName = name
                rows = table
                error = if (table.isEmpty()) "Не удалось прочитать ни одной строки" else null
            }.onFailure {
                error = it.message ?: "Ошибка чтения файла"
            }
            loading = false
        }
    }

    val parsedCount = remember(rows, kind) {
        when {
            rows.isEmpty() -> 0
            kind == ImportKind.WAYBILLS -> ImportParser.waybills(rows).items.size
            kind == ImportKind.PALLETS -> ImportParser.pallets(rows).items.size
            kind == ImportKind.OS -> ImportParser.os(rows).items.size
            else -> ImportParser.locations(rows).items.size
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Button(
                    onClick = { onImport(rows) },
                    enabled = parsedCount > 0 && !loading,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) { Text(if (loading) "Читаю файл…" else "Загрузить $parsedCount позиций") }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/*", "application/octet-stream", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null)
                    Spacer(Modifier.padding(4.dp))
                    Text("Выбрать файл Excel или CSV")
                }
            }
            item {
                Text(
                    when (kind) {
                        ImportKind.WAYBILLS -> "Ожидаю номер операции, тележку и количество. Заголовки ищутся автоматически."
                        ImportKind.PALLETS -> "Ожидаю номер паллеты и количество товара. Заголовки ищутся автоматически."
                        ImportKind.OS -> "Ожидаю наименование позиции и количество. Заголовки ищутся автоматически."
                        ImportKind.LOCATIONS -> "Ожидаю адрес, аналитическую зону и количество. Заголовки ищутся автоматически."
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (loading) {
                item {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.height(20.dp).padding(end = 8.dp),
                            strokeWidth = 2.dp,
                        )
                        Text("Читаю файл…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (fileName.isNotEmpty()) {
                item { Text("Файл: $fileName", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface) }
            }
            error?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            }
            if (rows.isNotEmpty()) {
                item {
                    Text(
                        ImportParser.describe(rows, kind == ImportKind.PALLETS, kind == ImportKind.WAYBILLS, kind == ImportKind.OS),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Text("Первые строки:", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                itemsIndexed(rows.take(5)) { index, row ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            (index + 1).toString().padStart(2) + ".  " + row.joinToString("  ·  ") { it.ifBlank { "—" } },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }
    }
}
