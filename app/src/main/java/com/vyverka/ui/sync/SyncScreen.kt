package com.vyverka.ui.sync

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.vyverka.data.GitHubClient
import com.vyverka.data.OsItem
import com.vyverka.data.OsStore
import com.vyverka.data.PalletStore
import com.vyverka.data.SyncSettings
import com.vyverka.data.VyverkaStore
import com.vyverka.data.WaybillStore
import com.vyverka.util.ImportParser
import com.vyverka.util.TableReader
import com.vyverka.util.exportPallets
import com.vyverka.util.exportVyverka
import com.vyverka.util.exportWaybills
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncScreen(
    vyverkaStore: VyverkaStore,
    palletStore: PalletStore,
    waybillStore: WaybillStore,
    osStore: OsStore,
    onClose: () -> Unit,
    onManualImport: () -> Unit,
) {
    val context = LocalContext.current
    val settings = remember { SyncSettings(context) }
    val scope = rememberCoroutineScope()

    var repo by remember { mutableStateOf(settings.repo) }
    var path by remember { mutableStateOf(settings.path) }
    var mail by remember { mutableStateOf(settings.mail) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    BackHandler { if (!busy) onClose() }

    fun saveSettings() {
        settings.repo = repo
        settings.path = path
        settings.mail = mail
    }

    fun pull() {
        if (busy) return
        saveSettings()
        busy = true
        status = "Смотрю репозиторий…"
        scope.launch {
            runCatching {
                if (settings.token.isBlank()) error("В сборке нет токена GitHub")
                if (repo.isBlank()) error("Укажи репозиторий вида owner/repo")

                val files = withContext(Dispatchers.IO) {
                    GitHubClient.listFiles(repo, path, settings.branch, settings.token)
                }
                val targets = files.filter {
                    it.name.endsWith(".xlsx", true) || it.name.endsWith(".xls", true) ||
                        it.name.endsWith(".csv", true)
                }
                if (targets.isEmpty()) error("В папке /${path.ifBlank { "корень" }} нет файлов xls, xlsx или csv")

                var locations = 0
                var pallets = 0
                var waybills = 0
                var osCount = 0
                var mbpCount = 0
                for (file in targets) {
                    status = "Скачиваю ${file.name}…"
                    val bytes = withContext(Dispatchers.IO) {
                        GitHubClient.download(file.downloadUrl, settings.token)
                    }
                    val rows = withContext(Dispatchers.IO) {
                        TableReader.read(file.name, ByteArrayInputStream(bytes))
                    }
                    when {
                        isOsFile(rows) -> {
                            val kind = if (file.name.contains("мбп", true) || rows.any { row ->
                                    row.any { it.contains("мбп", true) || it.contains("забаланс", true) }
                                }
                            ) OsItem.KIND_MBP else OsItem.KIND_OS
                            val parsed = ImportParser.os(rows, kind)
                            withContext(Dispatchers.Main) {
                                osStore.replaceAll(kind, parsed.items, parsed.meta)
                            }
                            if (kind == OsItem.KIND_MBP) mbpCount += parsed.items.size else osCount += parsed.items.size
                        }
                        isWaybillFile(rows) -> {
                            val parsed = ImportParser.waybills(rows)
                            withContext(Dispatchers.Main) {
                                waybillStore.replaceAll(parsed.items, parsed.meta)
                            }
                            waybills += parsed.items.size
                        }
                        isPalletFile(rows) -> {
                            val parsed = ImportParser.pallets(rows)
                            withContext(Dispatchers.Main) {
                                palletStore.replaceAll(parsed.items, parsed.meta)
                            }
                            pallets += parsed.items.size
                        }
                        else -> {
                            val parsed = ImportParser.locations(rows)
                            withContext(Dispatchers.Main) {
                                vyverkaStore.replaceAll(parsed.items, parsed.meta)
                            }
                            locations += parsed.items.size
                        }
                    }
                }
                status = "Готово: адреса $locations, паллеты $pallets, в пути $waybills, ОС $osCount, МБП $mbpCount"
            }.onFailure {
                status = "Ошибка: ${it.message}"
            }
            busy = false
        }
    }

    fun send() {
        saveSettings()
        if (mail.isBlank()) {
            status = "Укажи почту для отправки"
            return
        }
        runCatching {
            val locations = exportVyverka(context, vyverkaStore.items.toList(), vyverkaStore.meta)
            val pallets = exportPallets(context, palletStore.items.toList(), palletStore.meta)
            val waybills = exportWaybills(context, waybillStore.items.toList(), waybillStore.meta)
            val uris = arrayListOf(
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", locations),
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pallets),
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", waybills),
            )
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(mail))
                putExtra(Intent.EXTRA_SUBJECT, "Выверка ${LocalDate.now()}")
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, "Отправить выверку на почту")
            )
            status = "Файлы подготовлены — выбери почту в списке"
        }.onFailure {
            status = "Ошибка: ${it.message}"
            Toast.makeText(context, "Не удалось собрать файлы", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Обмен", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = { if (!busy) onClose() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Файлы выверки забираются из репозитория GitHub, результат отправляется письмом.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = repo,
                onValueChange = { repo = it },
                singleLine = true,
                label = { Text("Репозиторий (owner/repo)") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                singleLine = true,
                label = { Text("Папка в репозитории") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = mail,
                onValueChange = { mail = it },
                singleLine = true,
                label = { Text("Почта для отправки") },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { pull() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Забрать выгрузку из GitHub") }

            OutlinedButton(
                onClick = { send() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Отправить результат на почту") }

            OutlinedButton(
                onClick = onManualImport,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Загрузить файл вручную") }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp).padding(end = 8.dp), strokeWidth = 2.dp)
                    Text("Работаю…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (status.isNotEmpty()) {
                Text(
                    status,
                    fontSize = 13.sp,
                    color = if (status.startsWith("Ошибка")) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
    private fun isOsFile(rows: List<List<String>>): Boolean {
        val header = rows.firstOrNull { row ->
            row.any { it.contains("категория", true) } &&
                row.any { it.contains("наименование", true) } &&
                row.any { it.contains("количество", true) }
        } ?: return false
        return header.isNotEmpty()
    }
private fun isPalletFile(rows: List<List<String>>): Boolean {
    val header = rows.firstOrNull { it.any { cell -> cell.isNotBlank() } } ?: return false
    return header.any { it.contains("паллет", ignoreCase = true) }
}

private fun isWaybillFile(rows: List<List<String>>): Boolean {
    val header = rows.firstOrNull { it.any { cell -> cell.isNotBlank() } } ?: return false
    return header.any { it.contains("№ операции", ignoreCase = true) } ||
        header.any { it.contains("номер тележки", ignoreCase = true) }
}
