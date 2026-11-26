package com.vyverka.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor

class Repository(context: Context) {

    private val helper = DbHelper(context.applicationContext)

    private val db get() = helper.writableDatabase

    // ── местоположения ───────────────────────────────────────────────────────

    fun loadLocations(): List<LocationItem> {
        val result = mutableListOf<LocationItem>()
        db.rawQuery(
            "SELECT id, address, zone, original_zone, quantity, checked, missing, note FROM locations ORDER BY id",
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
                put("address", item.address)
                put("zone", item.zone)
                put("original_zone", item.originalZone)
                put("quantity", item.quantity)
                put("checked", if (item.checked) 1 else 0)
                put("missing", if (item.missing) 1 else 0)
                put("note", item.note)
            },
            "id = ?",
            arrayOf(item.id.toString()),
        )
    }

    /** Полная замена базы адресов — для импорта файла. */
    fun replaceLocations(items: List<LocationItem>) {
        db.beginTransaction()
        try {
            db.delete("locations", null, null)
            items.forEach { item ->
                db.insertWithOnConflict(
                    "locations",
                    null,
                    ContentValues().apply {
                        put("address", item.address)
                        put("zone", item.zone)
                        put("original_zone", item.originalZone)
                        put("quantity", item.quantity)
                        put("checked", if (item.checked) 1 else 0)
                        put("missing", if (item.missing) 1 else 0)
                        put("note", item.note)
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
        db.rawQuery("SELECT id, address, photo_path, scanned_at FROM dmp ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                result += DmpItem(
                    id = c.getLong(0),
                    address = c.getString(1),
                    photoPath = if (c.isNull(2)) null else c.getString(2),
                    scannedAt = c.getLong(3),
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
                put("photo_path", item.photoPath)
                put("scanned_at", item.scannedAt)
            },
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun deleteDmp(id: Long) {
        db.delete("dmp", "id = ?", arrayOf(id.toString()))
    }

    // ── паллеты ──────────────────────────────────────────────────────────────

    fun loadPallets(): List<PalletItem> {
        val result = mutableListOf<PalletItem>()
        db.rawQuery("SELECT id, number, quantity, state FROM pallets ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                result += PalletItem(
                    id = c.getLong(0),
                    number = c.getString(1),
                    quantity = c.getDouble(2),
                    state = c.getInt(3),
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
                    },
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun Cursor.toLocation() = LocationItem(
        id = getLong(0),
        address = getString(1),
        zone = getString(2),
        originalZone = getString(3),
        quantity = getDouble(4),
        checked = getInt(5) != 0,
        missing = getInt(6) != 0,
        note = getString(7),
    )
}
