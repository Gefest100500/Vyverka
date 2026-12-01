package com.vyverka.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE locations (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                code TEXT NOT NULL DEFAULT '',
                address TEXT NOT NULL,
                zone TEXT NOT NULL DEFAULT '',
                original_zone TEXT NOT NULL DEFAULT '',
                quantity REAL NOT NULL DEFAULT 0,
                checked INTEGER NOT NULL DEFAULT 0,
                missing INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                row_index INTEGER NOT NULL DEFAULT 0,
                raw TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX idx_locations_address ON locations(address)")

        db.execSQL(
            """
            CREATE TABLE dmp (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                address TEXT NOT NULL,
                code TEXT NOT NULL DEFAULT '',
                photo_path TEXT,
                scanned_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX idx_dmp_address ON dmp(address)")
        db.execSQL("CREATE INDEX idx_dmp_code ON dmp(code)")

        db.execSQL(
            """
            CREATE TABLE pallets (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                number TEXT NOT NULL,
                quantity REAL NOT NULL DEFAULT 0,
                state INTEGER NOT NULL DEFAULT 0,
                row_index INTEGER NOT NULL DEFAULT 0,
                raw TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX idx_pallets_number ON pallets(number)")

        db.execSQL(
            """
            CREATE TABLE waybills (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                operation TEXT NOT NULL,
                cart TEXT NOT NULL DEFAULT '',
                quantity REAL NOT NULL DEFAULT 0,
                amount REAL NOT NULL DEFAULT 0,
                comment TEXT NOT NULL DEFAULT '',
                contractor TEXT NOT NULL DEFAULT '',
                op_date TEXT NOT NULL DEFAULT '',
                row_index INTEGER NOT NULL DEFAULT 0,
                raw TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX idx_waybills_operation ON waybills(operation)")

        db.execSQL(
            """
            CREATE TABLE meta (
                kind TEXT PRIMARY KEY,
                header TEXT NOT NULL DEFAULT '',
                zone_col INTEGER NOT NULL DEFAULT -1,
                note_col INTEGER NOT NULL DEFAULT -1
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE os_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                kind TEXT NOT NULL DEFAULT 'os',
                category TEXT NOT NULL DEFAULT '',
                name TEXT NOT NULL,
                quantity REAL NOT NULL DEFAULT 0,
                entered REAL,
                state INTEGER NOT NULL DEFAULT 0,
                row_index INTEGER NOT NULL DEFAULT 0,
                raw TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS pallets (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    number TEXT NOT NULL,
                    quantity REAL NOT NULL DEFAULT 0,
                    state INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_pallets_number ON pallets(number)")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE locations ADD COLUMN code TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE locations ADD COLUMN row_index INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE locations ADD COLUMN raw TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE pallets ADD COLUMN row_index INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE pallets ADD COLUMN raw TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS meta (
                    kind TEXT PRIMARY KEY,
                    header TEXT NOT NULL DEFAULT '',
                    zone_col INTEGER NOT NULL DEFAULT -1,
                    note_col INTEGER NOT NULL DEFAULT -1
                )
                """.trimIndent()
            )
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE dmp ADD COLUMN code TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE dmp SET code = address WHERE code = ''")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_dmp_code ON dmp(code)")
        }
        if (oldVersion < 5) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS waybills (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    operation TEXT NOT NULL,
                    cart TEXT NOT NULL DEFAULT '',
                    quantity REAL NOT NULL DEFAULT 0,
                    amount REAL NOT NULL DEFAULT 0,
                    comment TEXT NOT NULL DEFAULT '',
                    contractor TEXT NOT NULL DEFAULT '',
                    op_date TEXT NOT NULL DEFAULT '',
                    row_index INTEGER NOT NULL DEFAULT 0,
                    raw TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_waybills_operation ON waybills(operation)")
        }
        if (oldVersion in 5..5) {
            db.execSQL("ALTER TABLE waybills ADD COLUMN contractor TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE waybills ADD COLUMN op_date TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 7) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS os_items (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    kind TEXT NOT NULL DEFAULT 'os',
                    category TEXT NOT NULL DEFAULT '',
                    name TEXT NOT NULL,
                    quantity REAL NOT NULL DEFAULT 0,
                    entered REAL,
                    state INTEGER NOT NULL DEFAULT 0,
                    row_index INTEGER NOT NULL DEFAULT 0,
                    raw TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent()
            )
        }
        if (oldVersion < 8) {
            db.execSQL("ALTER TABLE os_items ADD COLUMN kind TEXT NOT NULL DEFAULT 'os'")
            db.execSQL("ALTER TABLE os_items ADD COLUMN category TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE os_items ADD COLUMN entered REAL")
        }
    }

    companion object {
        const val DB_NAME = "vyverka.db"
        const val DB_VERSION = 8
    }
}
