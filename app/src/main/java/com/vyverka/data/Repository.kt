package com.vyverka.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor

data class ImportMeta(
    val header: List<String> = emptyList(),
    val zoneCol: Int = -1,
    val noteCol: Int = -1,
)

class Repository(context: Context) {

    private val helper = DbHelper(context.applicationContext)

    private val db get() = helper.writableDatabase

    private fun encode(cells: List<String>): String = cells.joinToString("\u001F")

    private fun decode(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split("\u001F")

    // ── местоположения ───────────────────────────────────────────────────────

    fun loadLocations(): List<LocationItem> {
        val result = mutableListOf<LocationItem>()
        db.rawQuery(
            "SELECT id, code, address, zone, original_zone, quantity, checked, missing, note, row_index, raw " +
                "FROM locations ORDER BY row_index, id",
            null,
        ).use { c ->
            while (c.moveToNext()) result += c.toLocation()
        }
        return result
    }

    fun saveLocation(item: LocationItem) {
        db.update(
            "locations",
            ContentValues().apply {
                put("code", item.code)
                put("address", item.address)
                put("zone", item.zone)
                put("original_zone", item.originalZone)
                put("quantity", item.quantity)
                put("checked", if (item.checked) 1 else 0)
                put("missing", if (item.missing) 1 else 0)
                put("note", item.note)
                put("row_index", item.rowIndex)
                put("raw", encode(item.raw))
            },
            "id = ?",
            arrayOf(item.id.toString()),
        )
    }

    fun replaceLocations(items: List<LocationItem>) {        db.beginTransaction()
        try {
            db.delete("locations", null, null)
            items.forEach { item ->
                db.insertWithOnConflict(
                    "locations",
                    null,
                    ContentValues().apply {
                        put("code", item.code)
                        put("address", item.address)
                        put("zone", item.zone)
                        put("original_zone", item.originalZone)
                        put("quantity", item.quantity)
                        put("checked", if (item.checked) 1 else 0)
                        put("missing", if (item.missing) 1 else 0)
                        put("note", item.note)
                        put("row_index", item.rowIndex)
                        put("raw", encode(item.raw))
                    },
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ── ДМП ──────────────────────────────────────────────────────────────────

    fun loadDmp(): List<DmpItem> {
        val result = mutableListOf<DmpItem>()
        db.rawQuery("SELECT id, address, photo_path, scanned_at, code FROM dmp ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                result += DmpItem(
                    id = c.getLong(0),
                    address = c.getString(1),
                    photoPath = if (c.isNull(2)) null else c.getString(2),
                    scannedAt = c.getLong(3),
                    code = c.getString(4),
                )
            }
        }
        return result
    }

    fun saveDmp(item: DmpItem) {
        db.insertWithOnConflict(
            "dmp",
            null,
            ContentValues().apply {
                put("address", item.address)
                put("code", item.code)
                put("photo_path", item.photoPath)
                put("scanned_at", item.scannedAt)
            },
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    /** По отсканированному коду находит адрес в базе выверки. */
    fun resolveScan(raw: String): ScanMatch {
        val normalized = com.vyverka.util.ScanNormalizer.normalize(raw)
        if (normalized.isEmpty()) return ScanMatch("", "")
        val candidate = com.vyverka.util.ScanNormalizer.extractCode(normalized) ?: normalized

        db.rawQuery(
            "SELECT code, address FROM locations WHERE UPPER(code) = ? LIMIT 1",
            arrayOf(candidate),
        ).use { c ->
            if (c.moveToNext()) return ScanMatch(c.getString(0), c.getString(1))
        }
        db.rawQuery(
            "SELECT code, address FROM locations WHERE UPPER(code) = ? LIMIT 1",
            arrayOf(normalized),
        ).use { c ->
            if (c.moveToNext()) return ScanMatch(c.getString(0), c.getString(1))
        }
        db.rawQuery(
            "SELECT code, address FROM locations WHERE UPPER(address) = ? LIMIT 1",
            arrayOf(normalized),
        ).use { c ->
            if (c.moveToNext()) return ScanMatch(c.getString(0), c.getString(1))
        }
        return ScanMatch(candidate, candidate)
    }

    // ── паллеты ──────────────────────────────────────────────────────────────

    fun loadPallets(): List<PalletItem> {
        val result = mutableListOf<PalletItem>()
        db.rawQuery(
            "SELECT id, number, quantity, state, row_index, raw FROM pallets ORDER BY row_index, id",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                result += PalletItem(
                    id = c.getLong(0),
                    number = c.getString(1),
                    quantity = c.getDouble(2),
                    state = c.getInt(3),
                    rowIndex = c.getInt(4),
                    raw = decode(c.getString(5)),
                )
            }
        }
        return result
    }

    fun savePallet(item: PalletItem) {
        db.update(
            "pallets",
            ContentValues().apply {
                put("number", item.number)
                put("quantity", item.quantity)
                put("state", item.state)
                put("row_index", item.rowIndex)
                put("raw", encode(item.raw))
            },
            "id = ?",
            arrayOf(item.id.toString()),
        )
    }

    fun replacePallets(items: List<PalletItem>) {
        db.beginTransaction()
        try {
            db.delete("pallets", null, null)
            items.forEach { item ->
                db.insertWithOnConflict(
                    "pallets",
                    null,
                    ContentValues().apply {
                        put("number", item.number)
                        put("quantity", item.quantity)
                        put("state", item.state)
                        put("row_index", item.rowIndex)
                        put("raw", encode(item.raw))
                    },
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ── метаданные импорта (шапка и индексы колонок) ─────────────────────────

    fun saveMeta(kind: String, meta: ImportMeta) {
        db.insertWithOnConflict(
            "meta",
            null,
            ContentValues().apply {
                put("kind", kind)
                put("header", encode(meta.header))
                put("zone_col", meta.zoneCol)
                put("note_col", meta.noteCol)
            },
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun loadMeta(kind: String): ImportMeta {
        db.rawQuery("SELECT header, zone_col, note_col FROM meta WHERE kind = ?", arrayOf(kind)).use { c ->
            return if (c.moveToNext()) {
                ImportMeta(decode(c.getString(0)), c.getInt(1), c.getInt(2))
            } else {
                ImportMeta()
            }
        }
    }

    fun clearLocations() {
        db.delete("locations", null, null)
        db.delete("meta", "kind = ?", arrayOf("locations"))
    }

    fun clearPallets() {
        db.delete("pallets", null, null)
        db.delete("meta", "kind = ?", arrayOf("pallets"))
    }

    fun clearDmp() {
        db.delete("dmp", null, null)
    }


    // ── товар в пути ─────────────────────────────────────────────────────────

    fun loadWaybills(): List<WaybillItem> {
        val result = mutableListOf<WaybillItem>()
        db.rawQuery(
            "SELECT id, operation, cart, quantity, amount, comment, contractor, op_date, row_index, raw FROM waybills ORDER BY row_index, id",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                result += WaybillItem(
                    id = c.getLong(0),
                    operation = c.getString(1),
                    cart = c.getString(2),
                    quantity = c.getDouble(3),
                    amount = c.getDouble(4),
                    comment = c.getString(5),
                    contractor = c.getString(6),
                    opDate = c.getString(7),
                    rowIndex = c.getInt(8),
                    raw = decode(c.getString(9)),
                )
            }
        }
        return result
    }

    fun saveWaybill(item: WaybillItem) {
        db.update(
            "waybills",
            ContentValues().apply {
                put("operation", item.operation)
                put("cart", item.cart)
                put("quantity", item.quantity)
                put("amount", item.amount)
                put("comment", item.comment)
                put("contractor", item.contractor)
                put("op_date", item.opDate)
                put("row_index", item.rowIndex)
                put("raw", encode(item.raw))
            },
            "id = ?",
            arrayOf(item.id.toString()),
        )
    }

    fun replaceWaybills(items: List<WaybillItem>) {
        db.beginTransaction()
        try {
            db.delete("waybills", null, null)
            items.forEach { item ->
                db.insertWithOnConflict(
                    "waybills",
                    null,
                    ContentValues().apply {
                        put("operation", item.operation)
                        put("cart", item.cart)
                        put("quantity", item.quantity)
                        put("amount", item.amount)
                        put("comment", item.comment)
                        put("contractor", item.contractor)
                        put("op_date", item.opDate)
                        put("row_index", item.rowIndex)
                        put("raw", encode(item.raw))
                    },
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clearWaybills() {
        db.delete("waybills", null, null)
        db.delete("meta", "kind = ?", arrayOf("waybills"))
    }

    // ── ОС и МБП ─────────────────────────────────────────────────────────────

    fun loadOs(kind: String): List<OsItem> {
        val result = mutableListOf<OsItem>()
        db.rawQuery(
            "SELECT id, kind, category, name, quantity, entered, state, row_index, raw " +
                "FROM os_items WHERE kind = ? ORDER BY row_index, id",
            arrayOf(kind),
        ).use { c ->
            while (c.moveToNext()) {
                result += OsItem(
                    id = c.getLong(0),
                    kind = c.getString(1),
                    category = c.getString(2),
                    name = c.getString(3),
                    quantity = c.getDouble(4),
                    entered = if (c.isNull(5)) null else c.getDouble(5),
                    state = c.getInt(6),
                    rowIndex = c.getInt(7),
                    raw = decode(c.getString(8)),
                )
            }
        }
        return result
    }

    fun saveOs(item: OsItem) {
        db.update(
            "os_items",
            ContentValues().apply {
                put("kind", item.kind)
                put("category", item.category)
                put("name", item.name)
                put("quantity", item.quantity)
                if (item.entered == null) putNull("entered") else put("entered", item.entered)
                put("state", item.state)
                put("row_index", item.rowIndex)
                put("raw", encode(item.raw))
            },
            "id = ?",
            arrayOf(item.id.toString()),
        )
    }

    fun replaceOs(kind: String, items: List<OsItem>) {
        db.beginTransaction()
        try {
            db.delete("os_items", "kind = ?", arrayOf(kind))
            items.forEach { item ->
                db.insertWithOnConflict(
                    "os_items",
                    null,
                    ContentValues().apply {
                        put("kind", kind)
                        put("category", item.category)
                        put("name", item.name)
                        put("quantity", item.quantity)
                        if (item.entered == null) putNull("entered") else put("entered", item.entered)
                        put("state", item.state)
                        put("row_index", item.rowIndex)
                        put("raw", encode(item.raw))
                    },
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun addOs(item: OsItem): Long = db.insertWithOnConflict(
        "os_items",
        null,
        ContentValues().apply {
            put("kind", item.kind)
            put("category", item.category)
            put("name", item.name)
            put("quantity", item.quantity)
            if (item.entered == null) putNull("entered") else put("entered", item.entered)
            put("state", item.state)
            put("row_index", item.rowIndex)
            put("raw", encode(item.raw))
        },
        android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
    )
    fun deleteOs(id: Long) {
        db.delete("os_items", "id = ?", arrayOf(id.toString()))
    }

    fun clearOs(kind: String) {
        db.delete("os_items", "kind = ?", arrayOf(kind))
        db.delete("meta", "kind = ?", arrayOf("os:$kind"))
    }
    /** Чинит старые записи, сохранённые с испорченной кодировкой. */
    private fun normalizeNote(value: String): String = when (value) {
        "РћР±РЅСѓР»РёС‚СЊ" -> "Обнулить"
        else -> value
    }

    private fun Cursor.toLocation() = LocationItem(        id = getLong(0),
        code = getString(1),
        address = getString(2),
        zone = getString(3),
        originalZone = getString(4),
        quantity = getDouble(5),
        checked = getInt(6) != 0,
        missing = getInt(7) != 0,
        note = normalizeNote(getString(8)),
        rowIndex = getInt(9),
        raw = decode(getString(10)),
    )
}
