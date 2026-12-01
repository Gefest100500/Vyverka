package com.vyverka.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/**
 * Состояние экрана «Выверка» с записью каждого изменения в SQLite.
 */
class VyverkaStore(private val repo: Repository) {

    val items: SnapshotStateList<LocationItem> = mutableStateListOf()

    fun load() {
        items.clear()
        items.addAll(repo.loadLocations())
    }

    fun update(id: Long, transform: (LocationItem) -> LocationItem) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = transform(items[index])
        items[index] = updated
        repo.saveLocation(updated)
    }

    fun toggleMissing(id: Long) = update(id) { current ->
        if (current.missing) {
            current.copy(missing = false, note = if (current.note == "Обнулить") "" else current.note)
        } else {
            current.copy(missing = true, checked = false, note = "Обнулить")
        }
    }

    /** Проверено = есть зона и отмечено, либо адреса нет. */
    fun isDone(item: LocationItem): Boolean =
        item.missing || (item.checked && item.zone.isNotBlank())

    fun setZone(id: Long, zone: String) = update(id) {
        it.copy(zone = zone, checked = true, missing = false)
    }

    /** Отвязывает аналитическую зону, остальные отметки не трогает. */
    fun clearZone(id: Long) = update(id) {
        it.copy(zone = "")
    }

    /** Отметка «проверено». Без аналитической зоны проверенным стать нельзя. */
    fun setChecked(id: Long, value: Boolean) = update(id) { current ->
        when {
            value && current.zone.isBlank() -> current
            value && current.note == "Обнулить" -> current.copy(checked = true, missing = false, note = "")
            else -> current.copy(checked = value, missing = false)
        }
    }

    fun markChecked(id: Long) = setChecked(id, true)

    fun setNote(id: Long, note: String) = update(id) { it.copy(note = note) }

    /** Быстрая отметка «нет ШК» — адрес нужно напечатать. */
    fun toggleNoShk(id: Long) = update(id) { current ->
        if (current.note == "ШК") {
            current.copy(note = "")
        } else {
            current.copy(note = "ШК", missing = false)
        }
    }

    /** Отметить все адреса стеллажа, у которых уже есть зона (кроме отсутствующих). */
    fun markAllInRack(rackKey: String) {
        for (index in items.indices) {
            val current = items[index]
            if (AddressParts.of(current.address).rackKey == rackKey &&
                !current.missing && !current.checked && current.zone.isNotBlank()
            ) {
                val updated = current.copy(checked = true)
                items[index] = updated
                repo.saveLocation(updated)
            }
        }
    }

    /** Проставить «нет адреса» (Обнулить) непроверенным адресам зоны. */
    fun bulkZero(zone: String): Int {
        var count = 0
        for (index in items.indices) {
            val current = items[index]
            if (zoneCode(current.zone).equals(zone, ignoreCase = true) && !current.checked && !current.missing) {
                val updated = current.copy(missing = true, note = "Обнулить")
                items[index] = updated
                repo.saveLocation(updated)
                count++
            }
        }
        return count
    }

    /** Замена всей базы адресов (импорт) + запоминание шапки файла. */
    fun replaceAll(newItems: List<LocationItem>, meta: ImportMeta) {
        repo.replaceLocations(newItems)
        repo.saveMeta("locations", meta)
        load()
    }

    val meta: ImportMeta get() = repo.loadMeta("locations")

    /** Полная очистка выверки — перед загрузкой новой выгрузки. */
    fun clear() {
        repo.clearLocations()
        load()
    }
}

class DmpStore(private val repo: Repository) {
    val items: SnapshotStateList<DmpItem> = mutableStateListOf()

    fun load() {
        items.clear()
        items.addAll(repo.loadDmp())
    }

    fun upsert(scanned: String, photoPath: String) {        val match = repo.resolveScan(scanned)
        val key = match.code.ifBlank { match.address }
        val index = items.indexOfFirst {
            it.code.equals(key, ignoreCase = true) || it.address.equals(match.address, ignoreCase = true)
        }
        if (index >= 0) {
            val updated = items[index].copy(
                address = match.address,
                code = key,
                photoPath = photoPath,
                scannedAt = System.currentTimeMillis(),
            )
            items[index] = updated
            repo.saveDmp(updated)
        } else {
            repo.saveDmp(DmpItem(id = 0L, address = match.address, photoPath = photoPath, code = key))
            // перечитываем, чтобы получить настоящий id из базы
            load()
        }
    }

    fun clear() {
        repo.clearDmp()
        load()
    }
}

class PalletStore(private val repo: Repository) {

    val items: SnapshotStateList<PalletItem> = mutableStateListOf()

    fun load() {
        items.clear()
        items.addAll(repo.loadPallets())
    }

    fun setState(id: Long, state: Int) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = items[index].copy(state = state)
        items[index] = updated
        repo.savePallet(updated)
    }

    fun replaceAll(newItems: List<PalletItem>, meta: ImportMeta) {
        repo.replacePallets(newItems)
        repo.saveMeta("pallets", meta)
        load()
    }

    val meta: ImportMeta get() = repo.loadMeta("pallets")

    /** Полная очистка паллет. */
    fun clear() {
        repo.clearPallets()
        load()
    }
}

class WaybillStore(private val repo: Repository) {

    val items: SnapshotStateList<WaybillItem> = mutableStateListOf()

    fun load() {
        items.clear()
        items.addAll(repo.loadWaybills())
        backfill()
    }

    /** Дозаполняет контрагента и дату у записей, импортированных до 1.1.1. */
    private fun backfill() {
        val header = repo.loadMeta("waybills").header
        if (header.isEmpty()) return
        val contractorCol = header.indexOfFirst { it.contains("контрагент", ignoreCase = true) }
        val dateCol = header.indexOfFirst { it.contains("дата операции", ignoreCase = true) }
        if (contractorCol < 0 && dateCol < 0) return

        for (index in items.indices) {
            val item = items[index]
            val contractor = if (contractorCol in item.raw.indices) {
                contractorCity(item.raw[contractorCol]).ifBlank { item.contractor }
            } else {
                item.contractor
            }
            val opDate = if (dateCol in item.raw.indices) {
                excelDate(item.raw[dateCol]).ifBlank { item.opDate }
            } else {
                item.opDate
            }
            if (contractor != item.contractor || opDate != item.opDate) {
                val updated = item.copy(contractor = contractor, opDate = opDate)
                items[index] = updated
                repo.saveWaybill(updated)
            }
        }
    }

    fun setComment(id: Long, comment: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = items[index].copy(comment = comment)
        items[index] = updated
        repo.saveWaybill(updated)
    }

    /** Проставить комментарий всем, у кого он ещё не выбран (или по условию). */
    fun bulkComment(comment: String, predicate: (WaybillItem) -> Boolean = { it.comment.isBlank() }): Int {
        var count = 0
        for (index in items.indices) {
            val current = items[index]
            if (predicate(current)) {
                val updated = current.copy(comment = comment)
                items[index] = updated
                repo.saveWaybill(updated)
                count++
            }
        }
        return count
    }

    fun replaceAll(newItems: List<WaybillItem>, meta: ImportMeta) {
        repo.replaceWaybills(newItems)
        repo.saveMeta("waybills", meta)
        load()
    }

    val meta: ImportMeta get() = repo.loadMeta("waybills")

    fun clear() {
        repo.clearWaybills()
        load()
    }
}

/** Состояние экрана «ОС и МБП» — отдельные ведомости, не связанные с пересчётом. */
class OsStore(private val repo: Repository, context: android.content.Context) {

    val osItems: SnapshotStateList<OsItem> = mutableStateListOf()
    val mbpItems: SnapshotStateList<OsItem> = mutableStateListOf()
    val otherItems: SnapshotStateList<OsItem> = mutableStateListOf()

    private val prefs = context.getSharedPreferences("os", android.content.Context.MODE_PRIVATE)

    /** Захардкоженный стартовый список «Другое производство». */
    private val otherDefaults = listOf(
        "Водонагреватель",
        "Мухи",
        "Ножи",
        "Душ",
        "Весы",
        "ОБН",
        "Водоумягчитель",
    )

    fun load() {
        osItems.clear()
        osItems.addAll(repo.loadOs(OsItem.KIND_OS))
        mbpItems.clear()
        mbpItems.addAll(repo.loadOs(OsItem.KIND_MBP))
        loadOther()
        seedOtherOnce()
    }

    private fun loadOther() {
        otherItems.clear()
        otherItems.addAll(repo.loadOs(OsItem.KIND_OTHER))
    }

    private fun seedOtherOnce() {
        if (prefs.getBoolean("other_seeded", false)) return
        if (otherItems.isEmpty()) {
            val items = otherDefaults.mapIndexed { index, name ->
                OsItem(id = 0L, kind = OsItem.KIND_OTHER, name = name, rowIndex = index)
            }
            repo.replaceOs(OsItem.KIND_OTHER, items)
            repo.saveMeta("os:${OsItem.KIND_OTHER}", ImportMeta(header = listOf("Категория", "Наименование", "Количество")))
            loadOther()
        }
        prefs.edit().putBoolean("other_seeded", true).apply()
    }

    fun items(kind: String): SnapshotStateList<OsItem> = when (kind) {
        OsItem.KIND_MBP -> mbpItems
        OsItem.KIND_OTHER -> otherItems
        else -> osItems
    }

    /** Ввод количества: отметка ставится, только если совпало с ведомостью. */
    fun setEntered(id: Long, kind: String, value: Double?) {
        val list = items(kind)
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val current = list[index]
        val state = when {
            kind == OsItem.KIND_OTHER -> if (value != null) 1 else 0
            value == null -> 0
            kotlin.math.abs(value - current.quantity) < 0.0001 -> 1
            else -> 2
        }
        val updated = current.copy(entered = value, state = state)
        list[index] = updated
        repo.saveOs(updated)
    }

    /** Отметка «есть/нет» для «Другого производства» (без количества). */
    fun toggleOther(id: Long) {
        val index = otherItems.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = otherItems[index].copy(state = if (otherItems[index].state == 1) 0 else 1)
        otherItems[index] = updated
        repo.saveOs(updated)
    }

    fun addOther(name: String, quantity: Double) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        repo.addOs(
            OsItem(
                id = 0L,
                kind = OsItem.KIND_OTHER,
                name = trimmed,
                quantity = quantity,
                rowIndex = otherItems.size,
            ),
        )
        loadOther()
    }

    fun deleteOther(id: Long) {
        repo.deleteOs(id)
        loadOther()
    }

    fun replaceAll(kind: String, newItems: List<OsItem>, meta: ImportMeta) {
        repo.replaceOs(kind, newItems)
        repo.saveMeta("os:$kind", meta)
        load()
    }

    fun meta(kind: String): ImportMeta = repo.loadMeta("os:$kind")

    fun clear(kind: String) {
        if (kind == OsItem.KIND_OTHER) {
            prefs.edit().putBoolean("other_seeded", true).apply()
        }
        repo.clearOs(kind)
        load()
    }
}