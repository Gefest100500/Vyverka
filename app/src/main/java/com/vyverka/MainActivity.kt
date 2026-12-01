package com.vyverka

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vyverka.data.AddressParts
import com.vyverka.data.DmpStore
import com.vyverka.data.LocationItem
import com.vyverka.data.PalletStore
import com.vyverka.data.OsStore
import com.vyverka.data.Repository
import com.vyverka.data.VyverkaStore
import com.vyverka.data.WaybillStore
import com.vyverka.data.UpdateChecker
import com.vyverka.data.UpdatePrefs
import com.vyverka.data.ZONES
import com.vyverka.data.zoneCode
import com.vyverka.ui.dmp.DmpScreen
import com.vyverka.ui.pallets.PalletsScreen
import com.vyverka.ui.theme.VyverkaTheme
import com.vyverka.util.ApkInstall
import com.vyverka.util.UpdateNotify
import com.vyverka.util.exportVyverka
import com.vyverka.util.shareFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VyverkaTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    VyverkaApp()
                }
            }
        }
    }
}

// ── экран ───────────────────────────────────────────────────────────────────

private enum class Filter(val title: String) {
    ALL("Все"),
    PENDING("Не проверено"),
    CHANGED("Зона изменена"),
    MISSING("Нет адреса"),
    ZEROED("Обнулено"),
    JUNK("Мусор"),
}

@Composable
fun VyverkaApp() {
    val context = LocalContext.current
    val repo = remember { Repository(context) }
    val osStore = remember { OsStore(repo).apply { load() } }
    var mode by remember { mutableStateOf<AppMode?>(null) }

    when (mode) {
        null -> com.vyverka.ui.main.MainMenuScreen(
            onFullRecount = { mode = AppMode.FULL },
            onOs = { mode = AppMode.OS },
        )
        AppMode.FULL -> FullRecountApp(onExit = { mode = null })
        AppMode.OS -> com.vyverka.ui.os.OsScreen(store = osStore, onBack = { mode = null })
    }
}

private enum class AppMode { FULL, OS }

@Composable
private fun FullRecountApp(onExit: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Repository(context) }
    BackHandler(onBack = onExit)
    val vyverkaStore = remember { VyverkaStore(repo).apply { load() } }
    val palletStore = remember { PalletStore(repo).apply { load() } }
    val waybillStore = remember { WaybillStore(repo).apply { load() } }
    val dmpStore = remember { DmpStore(repo).apply { load() } }
    var tab by remember { mutableIntStateOf(0) }
    var syncOpen by remember { mutableStateOf(false) }
    var importKind by remember { mutableStateOf<com.vyverka.ui.imports.ImportKind?>(null) }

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

    availableUpdate?.let { update ->
        if (updateVisible) {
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
    }

    if (syncOpen) {
        com.vyverka.ui.sync.SyncScreen(
            vyverkaStore = vyverkaStore,
            palletStore = palletStore,
            waybillStore = waybillStore,
            onClose = { syncOpen = false },
            onManualImport = {
                syncOpen = false
                importKind = com.vyverka.ui.imports.ImportKind.LOCATIONS
            },
        )
        return
    }

    importKind?.let { kind ->
        com.vyverka.ui.imports.ImportScreen(
            title = when (kind) {
                com.vyverka.ui.imports.ImportKind.LOCATIONS -> "Импорт адресов"
                com.vyverka.ui.imports.ImportKind.PALLETS -> "Импорт паллет"
                com.vyverka.ui.imports.ImportKind.WAYBILLS -> "Импорт товара в пути"
                com.vyverka.ui.imports.ImportKind.OS -> "Импорт ОС и МБП"
            },
            kind = kind,
            onCancel = { importKind = null },
            onImport = { rows ->
                when (kind) {
                    com.vyverka.ui.imports.ImportKind.LOCATIONS -> {
                        val parsed = com.vyverka.util.ImportParser.locations(rows)
                        vyverkaStore.replaceAll(parsed.items, parsed.meta)
                    }
                    com.vyverka.ui.imports.ImportKind.PALLETS -> {
                        val parsed = com.vyverka.util.ImportParser.pallets(rows)
                        palletStore.replaceAll(parsed.items, parsed.meta)
                    }
                    com.vyverka.ui.imports.ImportKind.WAYBILLS -> {
                        val parsed = com.vyverka.util.ImportParser.waybills(rows)
                        waybillStore.replaceAll(parsed.items, parsed.meta)
                    }
                    com.vyverka.ui.imports.ImportKind.OS -> Unit
                }
                importKind = null
            },
        )
        return
    }

    when (tab) {
        0 -> VyverkaScreen(store = vyverkaStore, tab = tab, onTab = { tab = it }, onOpenSync = { syncOpen = true })
        1 -> PalletsScreen(store = palletStore, tab = tab, onTab = { tab = it })
        2 -> com.vyverka.ui.waybills.WaybillsScreen(store = waybillStore, tab = tab, onTab = { tab = it })
        3 -> DmpScreen(store = dmpStore, tab = tab, onTab = { tab = it })
        else -> com.vyverka.ui.settings.SettingsScreen(
            store = vyverkaStore,
            palletStore = palletStore,
            waybillStore = waybillStore,
            tab = tab,
            onTab = { tab = it },
            onOpenSync = { syncOpen = true },
            onImport = { kind -> importKind = kind },
            onClearAll = {
                vyverkaStore.clear()
                palletStore.clear()
                waybillStore.clear()
                dmpStore.clear()
            },
        )
    }
}

private fun requestNotificationPermission(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val activity = context as? Activity ?: return
    val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
    if (!granted) {
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            101,
        )
    }
}

@Composable
fun AppNavBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationBarItem(
            selected = selected == 0,
            onClick = { onSelect(0) },
            icon = { Icon(Icons.Outlined.Checklist, contentDescription = null) },
            label = { Text("Выверка") },
        )
        NavigationBarItem(
            selected = selected == 1,
            onClick = { onSelect(1) },
            icon = { Icon(Icons.Outlined.Inventory2, contentDescription = null) },
            label = { Text("Паллеты") },
        )
        NavigationBarItem(
            selected = selected == 2,
            onClick = { onSelect(2) },
            icon = { Icon(Icons.Outlined.LocalShipping, contentDescription = null) },
            label = { Text("В пути") },
        )
        NavigationBarItem(
            selected = selected == 3,
            onClick = { onSelect(3) },
            icon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
            label = { Text("ДМП") },
        )
        NavigationBarItem(
            selected = selected == 4,
            onClick = { onSelect(4) },
            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            label = { Text("Настройки") },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VyverkaScreen(
    store: VyverkaStore,
    tab: Int,
    onTab: (Int) -> Unit,
    onOpenSync: () -> Unit,
) {
    val context = LocalContext.current
    val items = store.items

    var filter by remember { mutableStateOf(Filter.ALL) }
    var zoneTarget by remember { mutableStateOf<LocationItem?>(null) }
    var bulkOpen by remember { mutableStateOf(false) }
    var clearOpen by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var scannedId by remember { mutableStateOf<Long?>(null) }
    var notFoundScan by remember { mutableStateOf<String?>(null) }
    var pendingScrollId by remember { mutableStateOf<Long?>(null) }
    var highlightedId by remember { mutableStateOf<Long?>(null) }
    var zoneFromScan by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(highlightedId) {
        if (highlightedId != null) {
            kotlinx.coroutines.delay(2500)
            highlightedId = null
        }
    }

    if (scanning) {
        com.vyverka.ui.scanner.BarcodeScannerScreen(
            onCode = { code ->
                scanning = false
                val normalized = com.vyverka.util.ScanNormalizer.normalize(code)
                val extracted = com.vyverka.util.ScanNormalizer.extractCode(normalized) ?: normalized
                val found = items.firstOrNull { it.code.equals(extracted, true) }
                    ?: items.firstOrNull { it.code.equals(normalized, true) }
                    ?: items.firstOrNull { com.vyverka.util.ScanNormalizer.sameAddress(it.address, normalized) }
                    ?: items.firstOrNull { it.code.isNotBlank() && normalized.endsWith(it.code, true) }
                if (found != null) {
                    scannedId = found.id
                } else {
                    notFoundScan = normalized
                }
            },
            onBack = { scanning = false },
        )
        return
    }

    val workItems = items.filter { AddressParts.of(it.address).isWork }
    val junkItems = items.filterNot { AddressParts.of(it.address).isWork }

    val total = workItems.size
    val checkedCount = workItems.count { store.isDone(it) }
    val changedCount = workItems.count { it.zone.isNotBlank() && it.zone != it.originalZone }

    val visible = remember(items.toList(), filter) {
        val list = items.toList()
        val work = list.filter { AddressParts.of(it.address).isWork }
        when (filter) {
            Filter.ALL -> work
            Filter.PENDING -> work.filter { !store.isDone(it) }
            Filter.CHANGED -> work.filter { it.zone.isNotBlank() && it.zone != it.originalZone }
            Filter.MISSING -> work.filter { it.missing }
            Filter.ZEROED -> work.filter { it.note == "Обнулить" }
            Filter.JUNK -> list.filterNot { AddressParts.of(it.address).isWork }
        }
    }

    LaunchedEffect(pendingScrollId, filter, visible) {
        val target = pendingScrollId ?: return@LaunchedEffect
        if (filter != Filter.ALL) {
            filter = Filter.ALL
            return@LaunchedEffect
        }
        var index = 0
        var found = -1
        outer@ for ((_, rackItems) in visible.groupBy { AddressParts.of(it.address).rackKey }) {
            val position = rackItems.indexOfFirst { it.id == target }
            if (position >= 0) {
                found = index + 1 + position
                break@outer
            }
            index += 1 + rackItems.size
        }
        if (found >= 0) {
            listState.animateScrollToItem(found)
            highlightedId = target
        }
        pendingScrollId = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Выверка", fontWeight = FontWeight.SemiBold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    actions = {
                        Text(
                            "$checkedCount / $total",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        Box {
                            IconButton(onClick = { scanning = true }) {
                                Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Сканировать адрес")
                            }
                        }
                    },
                )
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else checkedCount.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        },
        bottomBar = {
            Column {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Изменено зон: $changedCount", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$checkedCount из $total проверено", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        TextButton(onClick = { bulkOpen = true }) { Text("Обнулить по зоне") }
                    }
                }
                AppNavBar(selected = tab, onSelect = onTab)
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Filter.entries) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = {
                            Text(
                                if (f == Filter.JUNK && junkItems.isNotEmpty()) "${f.title} ${junkItems.size}"
                                else f.title
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (visible.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillParentMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                if (filter == Filter.JUNK) "Мусорных адресов нет" else "Адресов пока нет",
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (filter == Filter.JUNK) {
                                    "Все адреса прошли фильтр по рядам."
                                } else {
                                    "Загрузите выгрузку из модуля инвентаризации — список появится здесь."
                                },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val racks = visible.groupBy { AddressParts.of(it.address).rackKey }
                racks.forEach { (rack, rackItems) ->
                    item(key = "rack_$rack") {
                        RackHeader(
                            rack = rack,
                            items = rackItems,
                            onMarkAll = { store.markAllInRack(rack) },
                        )
                    }
                    items(rackItems, key = { it.id }) { item ->
                        LocationRow(
                            item = item,
                            highlighted = item.id == highlightedId,
                            onCheck = { value ->
                                if (value && item.zone.isBlank()) {
                                    zoneTarget = item
                                } else {
                                    store.setChecked(item.id, value)
                                }
                            },
                            onZoneClick = { zoneTarget = item },
                            onMissing = { store.toggleMissing(item.id) },
                            onPrint = {
                                if (item.code.isNotBlank() && !item.missing) {
                                    com.vyverka.util.LabelPrint.printLabel(context, item.code, item.address)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    fun closeZonePicker() {
        val target = zoneTarget
        if (target != null && target.checked && target.zone.isBlank()) {
            store.update(target.id) { it.copy(checked = false) }
        }
        zoneTarget = null
    }

    zoneTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { closeZonePicker() },
            title = { Text(item.address, fontFamily = FontFamily.Monospace) },
            text = {
                Column {
                    Text("Аналитическая зона", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Очистить зону",
                            modifier = Modifier.weight(1f),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = {
                                store.clearZone(item.id)
                                zoneTarget = null
                                if (zoneFromScan) {
                                    zoneFromScan = false
                                    pendingScrollId = item.id
                                }
                            },
                            enabled = item.zone.isNotBlank(),
                        ) { Text("Очистить") }
                    }
                    LazyColumn(modifier = Modifier.height(360.dp)) {
                        items(ZONES) { zone ->
                            val chooseZone = {
                                store.setZone(item.id, zone.code)
                                zoneTarget = null
                                if (zoneFromScan) {
                                    zoneFromScan = false
                                    pendingScrollId = item.id
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = chooseZone)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    zone.title,
                                    modifier = Modifier.weight(1f),
                                    fontWeight = if (zone.code.equals(zoneCode(item.zone), true)) FontWeight.Bold else FontWeight.Normal,
                                    color = if (zone.code.equals(zoneCode(item.zone), true)) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                )
                                TextButton(onClick = chooseZone) { Text("Выбрать") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { closeZonePicker() }) { Text("Отмена") } },
        )
    }

    notFoundScan?.let { value ->
        AlertDialog(
            onDismissRequest = { notFoundScan = null },
            title = { Text("ШК не найден") },
            text = {
                Column {
                    Text(value, fontFamily = FontFamily.Monospace, fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Такого штрихкода нет в загруженной выгрузке. Возможно, этикетка новая " +
                            "или данные устарели — попробуй обновить выгрузку из GitHub.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    notFoundScan = null
                    scanning = true
                }) { Text("Сканировать снова") }
            },
            dismissButton = {
                TextButton(onClick = { notFoundScan = null }) { Text("Закрыть") }
            },
        )
    }

    items.firstOrNull { it.id == scannedId }?.let { item ->
        AlertDialog(
            onDismissRequest = { scannedId = null },
            title = { Text(item.address, fontFamily = FontFamily.Monospace, fontSize = 17.sp) },
            text = {
                Column {
                    Text("ШК ${item.code}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Зона: ${zoneCode(item.zone).ifBlank { "—" }}   ·   поз: " +
                            if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString(),
                        fontSize = 13.sp,
                    )
                    if (item.note.isNotEmpty()) {
                        Text("Примечание: ${item.note}", fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(onClick = {
                            store.markChecked(item.id)
                            if (item.zone.isBlank()) {
                                zoneFromScan = true
                                zoneTarget = item
                                scannedId = null
                            } else {
                                scannedId = null
                                pendingScrollId = item.id
                            }
                        }) { Text("Верно") }
                        OutlinedButton(onClick = {
                            store.toggleNoShk(item.id)
                            scannedId = null
                            pendingScrollId = item.id
                        }) { Text("Нет ШК") }
                        IconButton(
                            onClick = {
                                store.toggleMissing(item.id)
                                scannedId = null
                                pendingScrollId = item.id
                            },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Нет адреса",
                                tint = if (item.missing) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = {
                        zoneFromScan = true
                        zoneTarget = item
                        scannedId = null
                    }) { Text("Сменить зону") }
                    TextButton(onClick = {
                        scannedId = null
                        pendingScrollId = item.id
                    }) { Text("Показать в списке") }
                }
            },
            confirmButton = {
                TextButton(onClick = { scannedId = null }) { Text("Закрыть") }
            },
        )
    }

    if (clearOpen) {
        AlertDialog(
            onDismissRequest = { clearOpen = false },
            title = { Text("Очистить выверку?") },
            text = {
                Text(
                    "Удалятся все адреса, отметки, зоны и примечания — ${items.size} строк. " +
                        "После этого можно загрузить новую выгрузку."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    store.clear()
                    filter = Filter.ALL
                    clearOpen = false
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { clearOpen = false }) { Text("Отмена") }
            },
        )
    }

    if (bulkOpen) {
        AlertDialog(
            onDismissRequest = { bulkOpen = false },
            title = { Text("Обнулить остаток по зоне") },
            text = {
                Column {
                    Text(
                        "Проставит примечание «Обнулить» всем непроверенным адресам выбранной зоны, где числится товар.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(360.dp)) {
                        items(ZONES) { zone ->
                            val count = items.count { zoneCode(it.zone).equals(zone.code, true) && !it.checked && !it.missing }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(zone.title, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                Text("$count", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                TextButton(
                                    enabled = count > 0,
                                    onClick = {
                                        store.bulkZero(zone.code)
                                        bulkOpen = false
                                    },
                                ) { Text("Обнулить") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { bulkOpen = false }) { Text("Закрыть") } },
        )
    }
}

@Composable
private fun RackHeader(rack: String, items: List<LocationItem>, onMarkAll: () -> Unit) {
    val done = items.count { it.checked }
    val pending = items.any { !it.checked && !it.missing }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rack,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text("$done/${items.size}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onMarkAll, enabled = pending) {
            Text("Всё", fontSize = 12.sp)
        }
    }
}

@Composable
private fun LocationRow(
    item: LocationItem,
    highlighted: Boolean,
    onCheck: (Boolean) -> Unit,
    onZoneClick: () -> Unit,
    onMissing: () -> Unit,
    onPrint: () -> Unit,
) {
    val background = when {
        item.missing -> MaterialTheme.colorScheme.errorContainer
        highlighted -> MaterialTheme.colorScheme.secondaryContainer
        item.checked && item.zone.isNotBlank() -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        onClick = { if (!item.missing) onCheck(!item.checked) },
        color = background,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.checked, onCheckedChange = onCheck)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.address,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.code.isNotBlank()) {
                        Text(
                            "ШК ${item.code}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.quantity > 0) {
                        Text(
                            "  · поз: ${if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.note.isNotEmpty()) {
                        Text(
                            "  ·",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        when (item.note) {
                            "Обнулить" -> Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Нет адреса",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp).padding(start = 2.dp),
                            )
                            else -> Text(
                                " ${item.note}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            AssistChip(
                onClick = onZoneClick,
                label = { Text(zoneCode(item.zone).ifBlank { "—" }, fontSize = 12.sp) },
            )
            IconButton(onClick = onPrint, enabled = !item.missing, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Print,
                    contentDescription = "Напечатать адрес",
                    tint = when {
                        item.missing -> MaterialTheme.colorScheme.outline
                        item.note == "ШК" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = onMissing, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Block,
                    contentDescription = "Нет адреса",
                    tint = if (item.missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
