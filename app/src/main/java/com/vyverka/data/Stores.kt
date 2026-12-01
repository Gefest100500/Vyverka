package com.vyverka.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

/**
 * РЎРѕСЃС‚РѕСЏРЅРёРµ СЌРєСЂР°РЅР° В«Р’С‹РІРµСЂРєР°В» СЃ Р·Р°РїРёСЃСЊСЋ РєР°Р¶РґРѕРіРѕ РёР·РјРµРЅРµРЅРёСЏ РІ SQLite.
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
            current.copy(missing = false, note = if (current.note == "РћР±РЅСѓР»РёС‚СЊ") "" else current.note)
        } else {
            current.copy(missing = true, checked = false, note = "РћР±РЅСѓР»РёС‚СЊ")
        }
    }

    /** РџСЂРѕРІРµСЂРµРЅРѕ = РµСЃС‚СЊ Р·РѕРЅР° Рё РѕС‚РјРµС‡РµРЅРѕ, Р»РёР±Рѕ Р°РґСЂРµСЃР° РЅРµС‚. */
    fun isDone(item: LocationItem): Boolean =
        item.missing || (item.checked && item.zone.isNotBlank())

    fun setZone(id: Long, zone: String) = update(id) {
        it.copy(zone = zone, checked = true, missing = false)
    }

    /** РћС‚РІСЏР·С‹РІР°РµС‚ Р°РЅР°Р»РёС‚РёС‡РµСЃРєСѓСЋ Р·РѕРЅСѓ, РѕСЃС‚Р°Р»СЊРЅС‹Рµ РѕС‚РјРµС‚РєРё РЅРµ С‚СЂРѕРіР°РµС‚. */
    fun clearZone(id: Long) = update(id) {
        it.copy(zone = "")
    }

    /** РћС‚РјРµС‚РєР° В«РїСЂРѕРІРµСЂРµРЅРѕВ». Р‘РµР· Р°РЅР°Р»РёС‚РёС‡РµСЃРєРѕР№ Р·РѕРЅС‹ РїСЂРѕРІРµСЂРµРЅРЅС‹Рј СЃС‚Р°С‚СЊ РЅРµР»СЊР·СЏ. */
    fun setChecked(id: Long, value: Boolean) = update(id) { current ->
        when {
            value && current.zone.isBlank() -> current
            value && current.note == "РћР±РЅСѓР»РёС‚СЊ" -> current.copy(checked = true, missing = false, note = "")
            else -> current.copy(checked = value, missing = false)
        }
    }

    fun markChecked(id: Long) = setChecked(id, true)

    fun setNote(id: Long, note: String) = update(id) { it.copy(note = note) }

    /** Р‘С‹СЃС‚СЂР°СЏ РѕС‚РјРµС‚РєР° В«РЅРµС‚ РЁРљВ» вЂ” Р°РґСЂРµСЃ РЅСѓР¶РЅРѕ РЅР°РїРµС‡Р°С‚Р°С‚СЊ. */
    fun toggleNoShk(id: Long) = update(id) { current ->
        if (current.note == "РЁРљ") {
            current.copy(note = "")
        } else {
            current.copy(note = "РЁРљ", missing = false)
        }
    }

    /** РћС‚РјРµС‚РёС‚СЊ РІСЃРµ Р°РґСЂРµСЃР° СЃС‚РµР»Р»Р°Р¶Р°, Сѓ РєРѕС‚РѕСЂС‹С… СѓР¶Рµ РµСЃС‚СЊ Р·РѕРЅР° (РєСЂРѕРјРµ РѕС‚СЃСѓС‚СЃС‚РІСѓСЋС‰РёС…). */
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

    /** РџСЂРѕСЃС‚Р°РІРёС‚СЊ В«РЅРµС‚ Р°РґСЂРµСЃР°В» (РћР±РЅСѓР»РёС‚СЊ) РЅРµРїСЂРѕРІРµСЂРµРЅРЅС‹Рј Р°РґСЂРµСЃР°Рј Р·РѕРЅС‹. */
    fun bulkZero(zone: String): Int {
        var count = 0
        for (index in items.indices) {
            val current = items[index]
            if (zoneCode(current.zone).equals(zone, ignoreCase = true) && !current.checked && !current.missing) {
                val updated = current.copy(missing = true, note = "РћР±РЅСѓР»РёС‚СЊ")
                items[index] = updated
                repo.saveLocation(updated)
                count++
            }
        }
        return count
    }

    /** Р—Р°РјРµРЅР° РІСЃРµР№ Р±Р°Р·С‹ Р°РґСЂРµСЃРѕРІ (РёРјРїРѕСЂС‚) + Р·Р°РїРѕРјРёРЅР°РЅРёРµ С€Р°РїРєРё С„Р°Р№Р»Р°. */
    fun replaceAll(newItems: List<LocationItem>, meta: ImportMeta) {
        repo.replaceLocations(newItems)
        repo.saveMeta("locations", meta)
        load()
    }

    val meta: ImportMeta get() = repo.loadMeta("locations")

    /** РџРѕР»РЅР°СЏ РѕС‡РёСЃС‚РєР° РІС‹РІРµСЂРєРё вЂ” РїРµСЂРµРґ Р·Р°РіСЂСѓР·РєРѕР№ РЅРѕРІРѕР№ РІС‹РіСЂСѓР·РєРё. */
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
            // РїРµСЂРµС‡РёС‚С‹РІР°РµРј, С‡С‚РѕР±С‹ РїРѕР»СѓС‡РёС‚СЊ РЅР°СЃС‚РѕСЏС‰РёР№ id РёР· Р±Р°Р·С‹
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

    /** РџРѕР»РЅР°СЏ РѕС‡РёСЃС‚РєР° РїР°Р»Р»РµС‚. */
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

    /** Р”РѕР·Р°РїРѕР»РЅСЏРµС‚ РєРѕРЅС‚СЂР°РіРµРЅС‚Р° Рё РґР°С‚Сѓ Сѓ Р·Р°РїРёСЃРµР№, РёРјРїРѕСЂС‚РёСЂРѕРІР°РЅРЅС‹С… РґРѕ 1.1.1. */
    private fun backfill() {
        val header = repo.loadMeta("waybills").header
        if (header.isEmpty()) return
        val contractorCol = header.indexOfFirst { it.contains("РєРѕРЅС‚СЂР°РіРµРЅС‚", ignoreCase = true) }
        val dateCol = header.indexOfFirst { it.contains("РґР°С‚Р° РѕРїРµСЂР°С†РёРё", ignoreCase = true) }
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

    /** РџСЂРѕСЃС‚Р°РІРёС‚СЊ РєРѕРјРјРµРЅС‚Р°СЂРёР№ РІСЃРµРј, Сѓ РєРѕРіРѕ РѕРЅ РµС‰С‘ РЅРµ РІС‹Р±СЂР°РЅ (РёР»Рё РїРѕ СѓСЃР»РѕРІРёСЋ). */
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