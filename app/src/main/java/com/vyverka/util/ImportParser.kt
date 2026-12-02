package com.vyverka.util

import com.vyverka.data.ImportMeta
import com.vyverka.data.LocationItem
import com.vyverka.data.OsItem
import com.vyverka.data.PalletItem
import com.vyverka.data.WaybillItem
import com.vyverka.data.contractorCity
import com.vyverka.data.excelDate

class LocationsImport(
    val meta: ImportMeta,
    val items: List<LocationItem>,
)

class WaybillsImport(
    val meta: ImportMeta,
    val items: List<WaybillItem>,
)

class PalletsImport(
    val meta: ImportMeta,
    val items: List<PalletItem>,
)

class OsImport(
    val meta: ImportMeta,
    val items: List<OsItem>,
)

/**
 * Разбор реальных выгрузок модуля инвентаризации.
 * Колонки ищутся по названиям заголовков, строки сохраняются целиком
 * (для обратной выгрузки «как было»).
 */
object ImportParser {

    private val addressKeys = listOf("наименование мп", "адрес", "местополож", "address")
    private val codeKeys = listOf("штрих код", "штрихкод", "barcode")
    private val analyticalZoneKeys = listOf("аналитическая зона")
    private val noteKeys = listOf("примечание")
    private val quantityKeys = listOf("тов. поз", "тов поз", "колич", "кол-во", "qty")
    private val palletKeys = listOf("№ паллеты", "паллет", "номер")

    fun locations(rows: List<List<String>>): LocationsImport {
        if (rows.isEmpty()) return LocationsImport(ImportMeta(), emptyList())
        val headerIndex = rows.indexOfFirst { row -> row.any { isAddressHeader(it) } }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        val start = if (headerIndex >= 0) headerIndex + 1 else 0

        val addressCol = findColumn(header, addressKeys) ?: 3
        val codeCol = findColumn(header, codeKeys) ?: 2
        val zoneCol = findColumn(header, analyticalZoneKeys) ?: -1
        val noteCol = findColumn(header, noteKeys) ?: -1
        val qtyCol = findColumn(header, quantityKeys) ?: 4

        val result = LinkedHashMap<String, LocationItem>()
        for (index in start until rows.size) {
            val row = rows[index]
            val address = row.getOrNull(addressCol)?.trim().orEmpty()
            if (address.isEmpty()) continue
            val zone = if (zoneCol >= 0) row.getOrNull(zoneCol)?.trim().orEmpty() else ""
            result[address.uppercase()] = LocationItem(
                id = 0L,
                code = row.getOrNull(codeCol)?.trim().orEmpty(),
                address = address,
                zone = zone,
                originalZone = zone,
                quantity = parseQuantity(row.getOrNull(qtyCol)),
                rowIndex = index,
                raw = row,
            )
        }
        return LocationsImport(
            ImportMeta(header = header, zoneCol = zoneCol, noteCol = noteCol),
            result.values.toList(),
        )
    }

    fun pallets(rows: List<List<String>>): PalletsImport {
        if (rows.isEmpty()) return PalletsImport(ImportMeta(), emptyList())
        val headerIndex = rows.indexOfFirst { row -> row.any { isPalletHeader(it) } }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        val start = if (headerIndex >= 0) headerIndex + 1 else 0

        val numberCol = findColumn(header, palletKeys) ?: 4
        val qtyCol = findColumn(header, quantityKeys) ?: 6
        val noteCol = findColumn(header, noteKeys) ?: -1

        val result = LinkedHashMap<String, PalletItem>()
        for (index in start until rows.size) {
            val row = rows[index]
            val number = row.getOrNull(numberCol)?.trim().orEmpty()
            if (number.isEmpty()) continue
            result[number.uppercase()] = PalletItem(
                id = 0L,
                number = number,
                quantity = parseQuantity(row.getOrNull(qtyCol)),
                rowIndex = index,
                raw = row,
            )
        }
        return PalletsImport(
            ImportMeta(header = header, zoneCol = -1, noteCol = noteCol),
            result.values.toList(),
        )
    }

    fun describe(rows: List<List<String>>, forPallets: Boolean, forWaybills: Boolean = false, forOs: Boolean = false): String {
        if (rows.isEmpty()) return "Файл пустой"
        val headerIndex = rows.indexOfFirst { row ->
            row.any { cell ->
                when {
                    forWaybills -> isWaybillHeader(cell)
                    forPallets -> isPalletHeader(cell)
                    forOs -> isOsHeader(cell)
                    else -> isAddressHeader(cell)
                }
            }
        }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        return if (header.isEmpty()) {
            "Заголовок не найден — беру колонки по порядку"
        } else {
            "Колонки: " + header.filter { it.isNotBlank() }.take(8).joinToString(" | ")
        }
    }

    private fun isAddressHeader(cell: String): Boolean {
        val value = cell.lowercase()
        return addressKeys.any { value.contains(it) } || value.contains("штрих код")
    }

    private fun isPalletHeader(cell: String): Boolean {
        val value = cell.lowercase()
        return palletKeys.any { value.contains(it) }
    }

    private fun findColumn(header: List<String>, keys: List<String>): Int? {
        val index = header.indexOfFirst { cell ->
            val value = cell.lowercase().replace('\u00A0', ' ')
            keys.any { value.contains(it) }
        }
        return if (index >= 0) index else null
    }

    private val operationKeys = listOf("№ операции", "номер операции")
    private val cartKeys = listOf("номер тележки")
    private val waybillCommentKeys = listOf("станд комментарий", "стандартный комментарий", "комментарий")

    fun waybills(rows: List<List<String>>): WaybillsImport {
        if (rows.isEmpty()) return WaybillsImport(ImportMeta(), emptyList())
        val headerIndex = rows.indexOfFirst { row -> row.any { isWaybillHeader(it) } }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        val start = if (headerIndex >= 0) headerIndex + 1 else 0

        val operationCol = findColumn(header, operationKeys) ?: 4
        val cartCol = findColumn(header, cartKeys) ?: 6
        val qtyCol = findColumn(header, listOf("кол-во товаров", "количество товаров")) ?: 9
        val amountCol = findColumn(header, listOf("сумма операции")) ?: 10
        val commentCol = findColumn(header, waybillCommentKeys) ?: 7
        val contractorCol = findColumn(header, listOf("контрагент")) ?: 12
        val dateCol = findColumn(header, listOf("дата операции")) ?: 5

        val result = LinkedHashMap<String, WaybillItem>()
        for (index in start until rows.size) {
            val row = rows[index]
            val operation = row.getOrNull(operationCol)?.trim().orEmpty()
            if (operation.isEmpty()) continue
            result[operation.uppercase()] = WaybillItem(
                id = 0L,
                operation = operation,
                cart = row.getOrNull(cartCol)?.trim().orEmpty(),
                quantity = parseQuantity(row.getOrNull(qtyCol)),
                amount = parseQuantity(row.getOrNull(amountCol)),
                comment = row.getOrNull(commentCol)?.trim().orEmpty(),
                contractor = contractorCity(row.getOrNull(contractorCol).orEmpty()),
                opDate = excelDate(row.getOrNull(dateCol).orEmpty()),
                rowIndex = index,
                raw = row,
            )
        }
        return WaybillsImport(
            ImportMeta(header = header, zoneCol = -1, noteCol = commentCol),
            result.values.toList(),
        )
    }

    private fun isWaybillHeader(cell: String): Boolean {
        val value = cell.lowercase()
        return operationKeys.any { value.contains(it) } || cartKeys.any { value.contains(it) }
    }

    private val osNameKeys = listOf("наименование", "позиция", "объект", "инвентар")
    private val osQuantityKeys = listOf("количество", "кол-во", "кол.", "qty", "шт")
    private val osCategoryKeys = listOf("категория")

    /** Ведомость ОС или МБП: категория, наименование позиции и количество. */
    fun os(rows: List<List<String>>, kind: String = OsItem.KIND_OS): OsImport {
        if (rows.isEmpty()) return OsImport(ImportMeta(), emptyList())
        val headerIndex = rows.indexOfFirst { row -> isOsHeaderRow(row) }
        val header = if (headerIndex >= 0) rows[headerIndex] else emptyList()
        val start = if (headerIndex >= 0) headerIndex + 1 else 0

        val categoryCol = findColumn(header, osCategoryKeys) ?: 0
        val nameCol = findColumn(header, osNameKeys) ?: 1
        val qtyCol = findColumn(header, osQuantityKeys) ?: 2

        val result = mutableListOf<OsItem>()
        for (index in start until rows.size) {
            val row = rows[index]
            val name = row.getOrNull(nameCol)?.trim().orEmpty()
            if (name.isEmpty()) continue
            val category = row.getOrNull(categoryCol)?.trim().orEmpty()
            result += OsItem(
                id = 0L,
                kind = kind,
                category = category,
                name = name,
                quantity = parseQuantity(row.getOrNull(qtyCol)),
                rowIndex = index,
                raw = row,
            )
        }
        return OsImport(
            ImportMeta(header = header, zoneCol = -1, noteCol = -1),
            result,
        )
    }

    /** Заголовок ведомости — строка, где есть и «категория», и «наименование», и «количество». */
    private fun isOsHeaderRow(row: List<String>): Boolean {
        val cells = row.map { it.lowercase() }
        return cells.any { it.contains("категория") } &&
            cells.any { it.contains("наименование") } &&
            cells.any { it.contains("количество") }
    }
    private fun isOsHeader(cell: String): Boolean {
        val value = cell.lowercase()
        return osNameKeys.any { value.contains(it) } && osQuantityKeys.any { value.contains(it) }
    }

    private fun parseQuantity(raw: String?): Double {
        val value = raw?.trim()?.replace(',', '.') ?: return 0.0
        return value.toDoubleOrNull()
            ?: value.filter { it.isDigit() || it == '.' }.toDoubleOrNull()
            ?: 0.0
    }
}
