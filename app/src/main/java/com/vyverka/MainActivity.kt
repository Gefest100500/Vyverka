package com.vyverka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.vyverka.data.DmpItem
import com.vyverka.data.LocationItem
import com.vyverka.data.ZONES
import com.vyverka.data.demoDmp
import com.vyverka.data.naturalAddressCompare
import com.vyverka.ui.dmp.DmpScreen
import com.vyverka.ui.theme.VyverkaTheme
import com.vyverka.util.exportVyverka
import com.vyverka.util.shareFile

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

// ── демо-данные до импорта файла ────────────────────────────────────────────

private fun demoItems(): List<LocationItem> {
    val result = mutableListOf<LocationItem>()
    var id = 1L
    for (row in 1..4) {
        for (shelf in 1..3) {
            for (place in 1..3) {
                val address = "ТЗ*СТ*Р0$row*0$shelf*0$place"
                val zone = ZONES[(row * 5 + shelf * 3 + place) % ZONES.size]
                result += LocationItem(
                    id = id++,
                    address = address,
                    zone = zone,
                    originalZone = zone,
                    quantity = if (place % 2 == 0) 12.0 else 0.0,
                )
            }
        }
    }
    return result.sortedWith { a, b -> naturalAddressCompare(a.address, b.address) }
}

// ── экран ───────────────────────────────────────────────────────────────────

private enum class Filter(val title: String) {
    ALL("Все"),
    PENDING("Не проверено"),
    CHANGED("Зона изменена"),
    MISSING("Нет адреса"),
}

@Composable
fun VyverkaApp() {
    var tab by remember { mutableIntStateOf(0) }
    val vyverkaItems = remember { mutableStateListOf<LocationItem>().apply { addAll(demoItems()) } }
    val dmpItems = remember { mutableStateListOf<DmpItem>().apply { addAll(demoDmp()) } }

    when (tab) {
        0 -> VyverkaScreen(items = vyverkaItems, tab = tab, onTab = { tab = it })
        else -> DmpScreen(items = dmpItems, tab = tab, onTab = { tab = it })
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
            icon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
            label = { Text("ДМП") },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VyverkaScreen(
    items: SnapshotStateList<LocationItem>,
    tab: Int,
    onTab: (Int) -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(Filter.ALL) }
    var zoneTarget by remember { mutableStateOf<LocationItem?>(null) }
    var noteTarget by remember { mutableStateOf<LocationItem?>(null) }
    var bulkOpen by remember { mutableStateOf(false) }

    val total = items.size
    val checkedCount = items.count { it.checked }
    val changedCount = items.count { it.zone != it.originalZone }

    val visible = remember(items.toList(), filter) {
        val list = items.toList()
        when (filter) {
            Filter.ALL -> list
            Filter.PENDING -> list.filter { !it.checked && !it.missing }
            Filter.CHANGED -> list.filter { it.zone != it.originalZone }
            Filter.MISSING -> list.filter { it.missing }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Выверка", fontWeight = FontWeight.SemiBold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    actions = {
                        IconButton(onClick = {
                            val file = exportVyverka(context, items.toList())
                            shareFile(
                                context,
                                file,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "Выгрузить выверку",
                            )
                        }) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = "Выгрузить в Excel")
                        }
                        Text(
                            "$checkedCount / $total",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 16.dp),
                        )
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
                        label = { Text(f.title) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val racks = visible.groupBy { AddressParts.of(it.address).rackKey }
                racks.forEach { (rack, rackItems) ->
                    item(key = "rack_$rack") {
                        RackHeader(
                            rack = rack,
                            items = rackItems,
                            onMarkAll = {
                                for (index in items.indices) {
                                    val current = items[index]
                                    if (AddressParts.of(current.address).rackKey == rack && !current.missing && !current.checked) {
                                        items[index] = current.copy(checked = true)
                                    }
                                }
                            },
                        )
                    }
                    items(rackItems, key = { it.id }) { item ->
                        LocationRow(
                            item = item,
                            onCheck = { value ->
                                val index = items.indexOfFirst { it.id == item.id }
                                if (index >= 0) items[index] = items[index].copy(checked = value, missing = false)
                            },
                            onZoneClick = { zoneTarget = item },
                            onMissing = {
                                val index = items.indexOfFirst { it.id == item.id }
                                if (index >= 0) {
                                    val current = items[index]
                                    items[index] = if (current.missing) {
                                        current.copy(missing = false, note = if (current.note == "Обнулить") "" else current.note)
                                    } else {
                                        current.copy(missing = true, checked = false, note = "Обнулить")
                                    }
                                }
                            },
                            onMore = { noteTarget = item },
                        )
                    }
                }
            }
        }
    }

    zoneTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { zoneTarget = null },
            title = { Text(item.address, fontFamily = FontFamily.Monospace) },
            text = {
                Column {
                    Text("Аналитическая зона", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(360.dp)) {
                        items(ZONES) { zone ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    zone,
                                    modifier = Modifier.weight(1f),
                                    fontWeight = if (zone == item.zone) FontWeight.Bold else FontWeight.Normal,
                                    color = if (zone == item.zone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                TextButton(onClick = {
                                    val index = items.indexOfFirst { it.id == item.id }
                                    if (index >= 0) {
                                        items[index] = items[index].copy(zone = zone, checked = true, missing = false)
                                    }
                                    zoneTarget = null
                                }) { Text("Выбрать") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { zoneTarget = null }) { Text("Отмена") } },
        )
    }

    noteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            title = { Text("Примечание", fontFamily = FontFamily.Monospace) },
            text = {
                Column {
                    listOf("Обнулить", "ШК").forEach { note ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(note, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val index = items.indexOfFirst { it.id == item.id }
                                if (index >= 0) items[index] = items[index].copy(note = note)
                                noteTarget = null
                            }) { Text("Поставить") }
                        }
                    }
                    if (item.note.isNotEmpty()) {
                        TextButton(onClick = {
                            val index = items.indexOfFirst { it.id == item.id }
                            if (index >= 0) items[index] = items[index].copy(note = "")
                            noteTarget = null
                        }) { Text("Снять примечание") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { noteTarget = null }) { Text("Закрыть") } },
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
                            val count = items.count { it.zone == zone && !it.checked && !it.missing && it.quantity > 0 }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(zone, modifier = Modifier.weight(1f))
                                Text("$count", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                TextButton(
                                    enabled = count > 0,
                                    onClick = {
                                        for (index in items.indices) {
                                            val it0 = items[index]
                                            if (it0.zone == zone && !it0.checked && !it0.missing && it0.quantity > 0) {
                                                items[index] = it0.copy(note = "Обнулить")
                                            }
                                        }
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
    onCheck: (Boolean) -> Unit,
    onZoneClick: () -> Unit,
    onMissing: () -> Unit,
    onMore: () -> Unit,
) {
    val changed = item.zone != item.originalZone
    val background = when {
        item.missing -> MaterialTheme.colorScheme.errorContainer
        changed -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(color = background, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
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
                    if (item.quantity > 0) {
                        Text(
                            "товар: ${if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.note.isNotEmpty()) {
                        Text(
                            "  · ${item.note}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            AssistChip(
                onClick = onZoneClick,
                label = { Text(item.zone, fontSize = 12.sp) },
            )
            IconButton(onClick = onMissing, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Outlined.Block,
                    contentDescription = "Нет адреса",
                    tint = if (item.missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "Ещё", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
