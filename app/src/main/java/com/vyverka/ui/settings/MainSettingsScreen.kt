package com.vyverka.ui.settings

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
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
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
import com.vyverka.data.PalletStore
import com.vyverka.data.UpdatePrefs
import com.vyverka.data.VyverkaStore
import com.vyverka.data.WaybillStore
import com.vyverka.ui.imports.ImportKind
import com.vyverka.ui.imports.ImportScreen
import com.vyverka.ui.sync.SyncScreen
import com.vyverka.ui.theme.GlassCard
import com.vyverka.util.ImportParser
import com.vyverka.util.LabelPrint
import com.vyverka.util.exportOs
import com.vyverka.util.exportPallets
import com.vyverka.util.exportVyverka
import com.vyverka.util.exportWaybills
import com.vyverka.util.shareFile

/**
 * Настройки с главного экрана. Снизу — две вкладки:
 * «Полный пересчёт» и «ОС и МБП» со своими наборами настроек.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainSettingsScreen(
    vyverkaStore: VyverkaStore,
    palletStore: PalletStore,
    waybillStore: WaybillStore,
    osStore: OsStore,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var importKind by remember { mutableStateOf<ImportKind?>(null) }
    var syncOpen by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    if (syncOpen) {
        SyncScreen(
            vyverkaStore = vyverkaStore,
            palletStore = palletStore,
            waybillStore = waybillStore,
            osStore = osStore,
            onClose = { syncOpen = false },
            onManualImport = {
                syncOpen = false
                importKind = ImportKind.LOCATIONS
            },
        )
        return
    }

    importKind?.let { kind ->
        ImportScreen(
            title = when (kind) {
                ImportKind.LOCATIONS -> "Импорт адресов"
                ImportKind.PALLETS -> "Импорт паллет"
                ImportKind.WAYBILLS -> "Импорт товара в пути"
                ImportKind.OS -> "Импорт ОС и МБП"
            },
            kind = kind,
            onCancel = { importKind = null },
            onImport = { rows ->
                when (kind) {
                    ImportKind.LOCATIONS -> {
                        val parsed = ImportParser.locations(rows)
                        vyverkaStore.replaceAll(parsed.items, parsed.meta)
                    }
                    ImportKind.PALLETS -> {
                        val parsed = ImportParser.pallets(rows)
                        palletStore.replaceAll(parsed.items, parsed.meta)
                    }
                    ImportKind.WAYBILLS -> {
                        val parsed = ImportParser.waybills(rows)
                        waybillStore.replaceAll(parsed.items, parsed.meta)
                    }
                    ImportKind.OS -> Unit
                }
                importKind = null
            },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Настройки", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    label = { Text("Общие") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Outlined.Checklist, contentDescription = null) },
                    label = { Text("Полный пересчёт") },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Outlined.Inventory2, contentDescription = null) },
                    label = { Text("ОС и МБП") },
                )
            }
        },
    ) { padding ->
        if (tab == 0) {
            GeneralSettings(modifier = Modifier.padding(padding))
        } else if (tab == 1) {
            FullRecountSettings(
                modifier = Modifier.padding(padding),
                store = vyverkaStore,
                palletStore = palletStore,
                waybillStore = waybillStore,
                onOpenSync = { syncOpen = true },
                onImport = { importKind = it },
            )
        } else {
            OsSettings(
                modifier = Modifier.padding(padding),
                store = osStore,
            )
        }
    }
}

@Composable
private fun FullRecountSettings(
    modifier: Modifier,
    store: VyverkaStore,
    palletStore: PalletStore,
    waybillStore: WaybillStore,
    onOpenSync: () -> Unit,
    onImport: (ImportKind) -> Unit,
) {
    val context = LocalContext.current
    val updatePrefs = remember { UpdatePrefs(context) }
    var autoUpdate by remember { mutableStateOf(updatePrefs.autoCheck) }
    var clearOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Принтер")

        GlassCard() {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Печать этикеток", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Печать идёт через системное окно Android: можно отправить на принтер или сохранить в PDF.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = { LabelPrint.printLabel(context, "S10001", "ТЗ·СТ·Р07·07.1·03") },
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null)
                    Text("  Тест печати")
                }
            }
        }

        SectionTitle("Файлы")

        SettingsRow(
            icon = Icons.Outlined.UploadFile,
            title = "Импорт адресов",
            subtitle = "Загрузить выгрузку из модуля инвентаризации",
            onClick = { onImport(ImportKind.LOCATIONS) },
        )
        SettingsRow(
            icon = Icons.Outlined.UploadFile,
            title = "Импорт паллет",
            subtitle = "Выгрузка по паллетам",
            onClick = { onImport(ImportKind.PALLETS) },
        )
        SettingsRow(
            icon = Icons.Outlined.UploadFile,
            title = "Импорт товара в пути",
            subtitle = "Выгрузка по товару в пути",
            onClick = { onImport(ImportKind.WAYBILLS) },
        )
        SettingsRow(
            icon = Icons.Outlined.FileDownload,
            title = "Экспорт выверки",
            subtitle = "Сохранить адреса в исходном формате",
            onClick = {
                shareFile(
                    context,
                    exportVyverka(context, store.items, store.meta),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Выгрузить выверку",
                )
            },
        )
        SettingsRow(
            icon = Icons.Outlined.FileDownload,
            title = "Экспорт паллет",
            subtitle = "Сохранить паллеты в Excel",
            onClick = {
                shareFile(
                    context,
                    exportPallets(context, palletStore.items, palletStore.meta),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Выгрузить паллеты",
                )
            },
        )
        SettingsRow(
            icon = Icons.Outlined.FileDownload,
            title = "Экспорт товара в пути",
            subtitle = "Сохранить товар в пути в Excel",
            onClick = {
                shareFile(
                    context,
                    exportWaybills(context, waybillStore.items, waybillStore.meta),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Выгрузить товар в пути",
                )
            },
        )
        SettingsRow(
            icon = Icons.Outlined.CloudDownload,
            title = "Обмен с GitHub",
            subtitle = "Забрать выгрузку и отправить результат",
            onClick = onOpenSync,
        )

        SectionTitle("Данные")

        SettingsRow(
            icon = Icons.Outlined.DeleteOutline,
            title = "Очистить данные",
            subtitle = "Удалить адреса, паллеты, товар в пути и ДМП",
            onClick = { clearOpen = true },
            tint = MaterialTheme.colorScheme.error,
        )

        Spacer(Modifier.height(12.dp))
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить данные?") },
            text = { Text("Будут удалены все загруженные адреса, паллеты, товар в пути и фото ДМП. Отменить нельзя.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        clearOpen = false
                        store.clear()
                        palletStore.clear()
                        waybillStore.clear()
                    },
                ) { Text("Очистить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { clearOpen = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun OsSettings(
    modifier: Modifier,
    store: OsStore,
) {
    val context = LocalContext.current
    val updatePrefs = remember { UpdatePrefs(context) }
    var autoUpdate by remember { mutableStateOf(updatePrefs.autoCheck) }
    var clearOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Файлы")

        SettingsRow(
            icon = Icons.Outlined.FileDownload,
            title = "Экспорт ОС",
            subtitle = "Excel с листом «Ведомость» и «Расхождения»",
            onClick = {
                if (store.osItems.isNotEmpty()) {
                    shareFile(
                        context,
                        exportOs(context, store.osItems, store.meta(OsItem.KIND_OS), OsItem.KIND_OS),
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "ОС",
                    )
                }
            },
        )
        SettingsRow(
            icon = Icons.Outlined.FileDownload,
            title = "Экспорт МБП",
            subtitle = "Excel с листом «Ведомость» и «Расхождения»",
            onClick = {
                if (store.mbpItems.isNotEmpty()) {
                    shareFile(
                        context,
                        exportOs(context, store.mbpItems, store.meta(OsItem.KIND_MBP), OsItem.KIND_MBP),
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "МБП",
                    )
                }
            },
        )

        SectionTitle("Данные")

        SettingsRow(
            icon = Icons.Outlined.DeleteOutline,
            title = "Очистить ведомость",
            subtitle = "Удалить обе ведомости — ОС и МБП",
            onClick = { clearOpen = true },
            tint = MaterialTheme.colorScheme.error,
        )

        Spacer(Modifier.height(12.dp))
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить ведомость?") },
            text = { Text("Удалятся все позиции ОС и МБП.") },
            confirmButton = {
                TextButton(onClick = {
                    store.clear(OsItem.KIND_OS)
                    store.clear(OsItem.KIND_MBP)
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
private fun GeneralSettings(modifier: Modifier) {
    val context = LocalContext.current
    val updatePrefs = remember { UpdatePrefs(context) }
    var autoUpdate by remember { mutableStateOf(updatePrefs.autoCheck) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Обновления")

        GlassCard() {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Автообновление", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Проверять новую версию при запуске приложения",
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

        SectionTitle("О программе")

        GlassCard() {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null)
                    Text(
                        "  Выверка ${BuildConfig.VERSION_NAME}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Выверка местоположений: адреса, паллеты, товар в пути, ДМП и ОС/МБП.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}
@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint)
            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(title, fontSize = 15.sp, color = tint, fontWeight = FontWeight.Medium)
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
