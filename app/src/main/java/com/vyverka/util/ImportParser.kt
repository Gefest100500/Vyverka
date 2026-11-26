package com.vyverka.util

import com.vyverka.data.LocationItem
import com.vyverka.data.PalletItem

/**
 * Разбор таблицы в модели приложения. Колонки ищутся по заголовкам,
 * если заголовка нет — берутся по порядку.
 */
object ImportParser {

    private val addressKeys = listOf("адрес", "местополож", "address", "location")
    private val zoneKeys = listOf("зон", "zone")
    private val quantityKeys = listOf("колич", "кол-во", "количество", "qty", "quantity", "товар")
    private val palletKeys = listOf("паллет", "pallet", "номер", "№")

    fun locations(rows: List<List<String>>): List<LocationItem> {
        if (rows.isEmpty()) return emptyList()
        val headerIndex = rows.indexOfFirst { row -> row.any { cell -> isAddressHeader(cell) } }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        val start = if (headerIndex >= 0) headerIndex + 1 else 0

        val addressCol = findColumn(header, addressKeys) ?: 0
        val zoneCol = findColumn(header, zoneKeys) ?: 1
        val qtyCol = findColumn(header, quantityKeys) ?: 2

        val result = LinkedHashMap<String, LocationItem>()
        for (index in start until rows.size) {
            val row = rows[index]
            val address = row.getOrNull(addressCol)?.trim().orEmpty()
            if (address.isEmpty()) continue
            val zone = row.getOrNull(zoneCol)?.trim().orEmpty()
            val quantity = parseQuantity(row.getOrNull(qtyCol))
            result[address.uppercase()] = LocationItem(
                id = 0L,
                address = address,
                zone = zone,
                originalZone = zone,
                quantity = quantity,
            )
        }
        return result.values.toList()
    }

    fun pallets(rows: List<List<String>>): List<PalletItem> {
        if (rows.isEmpty()) return emptyList()
        val headerIndex = rows.indexOfFirst { row -> row.any { cell -> isPalletHeader(cell) } }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        val start = if (headerIndex >= 0) headerIndex + 1 else 0

        val numberCol = findColumn(header, palletKeys) ?: 0
        val qtyCol = findColumn(header, quantityKeys) ?: 1

        val result = LinkedHashMap<String, PalletItem>()
        for (index in start until rows.size) {
            val row = rows[index]
            val number = row.getOrNull(numberCol)?.trim().orEmpty()
            if (number.isEmpty()) continue
            result[number.uppercase()] = PalletItem(
                id = 0L,
                number = number,
                quantity = parseQuantity(row.getOrNull(qtyCol)),
            )
        }
        return result.values.toList()
    }

    /** Человекочитаемое описание распознанных колонок — для предпросмотра. */
    fun describe(rows: List<List<String>>, forPallets: Boolean): String {
        if (rows.isEmpty()) return "Файл пустой"
        val headerIndex = rows.indexOfFirst { row ->
            row.any { cell -> if (forPallets) isPalletHeader(cell) else isAddressHeader(cell) }
        }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        return if (header.isEmpty()) {
            "Заголовок не найден — беру колонки по порядку"
        } else {
            "Колонки: " + header.joinToString(" | ") { it.ifBlank { "—" } }
        }
    }

    private fun isAddressHeader(cell: String): Boolean {
        val value = cell.lowercase()
        return addressKeys.any { value.contains(it) }
    }

    private fun isPalletHeader(cell: String): Boolean {
        val value = cell.lowercase()
        return palletKeys.any { value.contains(it) }
    }

    private fun findColumn(header: List<String>, keys: List<String>): Int? {
        val index = header.indexOfFirst { cell ->
            val value = cell.lowercase()
            keys.any { value.contains(it) }
        }
        return if (index >= 0) index else null
    }

    private fun parseQuantity(raw: String?): Double {
        val value = raw?.trim()?.replace(',', '.') ?: return 0.0
        return value.toDoubleOrNull() ?: value.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0
    }
}
