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

/** Состояние экрана «ОС и МБП» — отдельно от полного пересчёта. */
class OsStore(private val repo: Repository) {

    val items: SnapshotStateList<OsItem> = mutableStateListOf()

    fun load() {
        items.clear()
        items.addAll(repo.loadOs())
    }

    fun setState(id: Long, state: Int) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        val updated = items[index].copy(state = state)
        items[index] = updated
        repo.saveOs(updated)
    }

    fun replaceAll(newItems: List<OsItem>, meta: ImportMeta) {
        repo.replaceOs(newItems)
        repo.saveMeta("os", meta)
        load()
    }

    val meta: ImportMeta get() = repo.loadMeta("os")

    fun clear() {
        repo.clearOs()
        load()
    }
}