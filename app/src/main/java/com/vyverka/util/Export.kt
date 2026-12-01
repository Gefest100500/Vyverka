package com.vyverka.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.vyverka.data.ImportMeta
import com.vyverka.data.LocationItem
import com.vyverka.data.OsItem
import com.vyverka.data.PalletItem
import com.vyverka.data.WaybillItem
import com.vyverka.data.zoneTitle
import java.io.File
import java.time.LocalDate

private val locationHeader = listOf(
    "Ст", "Статус МП", "Штрих код", "Наименование МП", "Тов. поз",
    "Кол-во тов.поз. по мерчендайзингу", "Наличие", "Аналитическая зона", "Примечание",
    "Зона", "Ряд", "Секция", "Уровень", "Тип МП", "Ст пересчета",
    "Дата пересчета", "Считал", "Ед. тов.", "Стоим. товара", "Макс стоим",
)

private val palletHeader = listOf(
    "Ст", "№", "Штрих код", "Наименование МП", "№ Паллеты", "Тип паллета", "Тов. поз",
    "Приоритет пересчета", "Тип МП", "Дата пересчета", "Кем посчитано", "Примечание",
    "Задание на спуск", "Ед. тов.", "Зона", "Ряд", "Секция",
    "Дата создания паллеты", "Последнее действие с паллетой",
)

private fun cellValue(raw: String): Xlsx.Cell {
    val value = raw.trim()
    val number = value.replace(',', '.').toDoubleOrNull()
    return if (number != null && value.isNotEmpty() && value.none { it.isLetter() }) {
        Xlsx.Cell(number)
    } else {
        Xlsx.Cell(value)
    }
}

/**
 * Выгрузка «как было»: исходные колонки, в которые подставляются
 * аналитическая зона и примечание. Строки с обнулением — красные,
 * с ШК — жёлтые, изменённая зона — зелёная.
 */
fun exportVyverka(context: Context, items: List<LocationItem>, meta: ImportMeta): File {
    val header = if (meta.header.isNotEmpty()) meta.header else locationHeader
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += header.map { Xlsx.Cell(it) }

    items.sortedWith(compareBy({ it.rowIndex }, { it.address })).forEach { item ->
        val style = when {
            item.missing || item.note == "Обнулить" -> 1
            item.note == "ШК" -> 3
            item.zone.isNotBlank() && item.zone != item.originalZone -> 2
            else -> 0
        }
        val cells = MutableList(maxOf(header.size, item.raw.size)) { index ->
            item.raw.getOrNull(index) ?: ""
        }
        if (meta.zoneCol in cells.indices) {
            cells[meta.zoneCol] = if (item.zone.isBlank()) "" else zoneTitle(item.zone)
        }
        if (meta.noteCol in cells.indices) {
            cells[meta.noteCol] = item.note
        }
        rows += cells.map { cellValue(it).copy(style = style) }
    }

    val file = File(context.cacheDir, "exports/vyverka-${LocalDate.now()}.xlsx")
    Xlsx.write(file, listOf(Xlsx.Sheet("Выверка", rows)))
    return file
}

/** Выгрузка паллет «как было»: исходные колонки без изменений. */
fun exportPallets(context: Context, items: List<PalletItem>, meta: ImportMeta): File {
    val header = if (meta.header.isNotEmpty()) meta.header else palletHeader
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += header.map { Xlsx.Cell(it) }

    items.sortedWith(compareBy({ it.rowIndex }, { it.number })).forEach { item ->
        val cells = MutableList(maxOf(header.size, item.raw.size)) { index ->
            item.raw.getOrNull(index) ?: ""
        }
        rows += cells.map { cellValue(it) }
    }

    val file = File(context.cacheDir, "exports/pallets-${LocalDate.now()}.xlsx")
    Xlsx.write(file, listOf(Xlsx.Sheet("Паллеты", rows)))
    return file
}

private val waybillHeader = listOf(
    "№", "Ст", "Ст", "Статус", "№ операции", "Дата операции", "Номер тележки",
    "Станд комментарий", "Возраст, дн", "Кол-во товаров", "Сумма операции", "Тип",
    "Контрагент", "МХ операции", "Приемка по ТСД", "ВПА", "Дней на МХ", "Дата расслед",
    "Расследовал сотрудник", "Комментарий", "Тип ошибки", "ФИО виновного", "Дата док-та",
    "Дата поступл. на МХ", "Пользователь",
)

/** Выгрузка «Товар в пути»: те же колонки, заполнен «Станд комментарий». */
fun exportWaybills(context: Context, items: List<WaybillItem>, meta: ImportMeta): File {
    val header = if (meta.header.isNotEmpty()) meta.header else waybillHeader
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += header.map { Xlsx.Cell(it) }

    items.sortedWith(compareBy({ it.rowIndex }, { it.operation })).forEach { item ->
        val style = if (item.comment.isNotBlank()) 2 else 0
        val cells = MutableList(maxOf(header.size, item.raw.size)) { index ->
            item.raw.getOrNull(index) ?: ""
        }
        if (meta.noteCol in cells.indices) {
            cells[meta.noteCol] = item.comment
        }
        rows += cells.map { cellValue(it).copy(style = style) }
    }

    val file = File(context.cacheDir, "exports/waybills-${LocalDate.now()}.xlsx")
    Xlsx.write(file, listOf(Xlsx.Sheet("Товар в пути", rows)))
    return file
}
fun shareFile(context: Context, file: File, mime: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

private val osHeader = listOf("Наименование позиции", "Количество", "Наличие")

/**
 * Выгрузка ОС и МБП: лист «Позиции» с отметками и лист «Расхождения»,
 * куда автоматически попадает всё, что не отмечено как «есть».
 */
fun exportOs(context: Context, items: List<OsItem>, meta: ImportMeta, kind: String): File {
    val header = if (meta.header.isNotEmpty()) meta.header else listOf("Категория", "Наименование", "Количество")
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += (header + listOf("Введено", "Статус")).map { Xlsx.Cell(it) }

    items.sortedWith(compareBy({ it.rowIndex }, { it.name })).forEach { item ->
        val style = when (item.state) {
            1 -> 2
            2 -> 1
            else -> 0
        }
        val cells = MutableList(maxOf(header.size, item.raw.size)) { index ->
            item.raw.getOrNull(index) ?: ""
        }
        val row = cells.map { cellValue(it).copy(style = style) }.toMutableList()
        row += Xlsx.Cell(item.entered?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
        row += Xlsx.Cell(stateLabel(item.state), style)
        rows += row
    }

    val discrepancy = mutableListOf<List<Xlsx.Cell>>()
    discrepancy += osHeader.map { Xlsx.Cell(it) }
    discrepancy += listOf(Xlsx.Cell("Введено"), Xlsx.Cell("Статус"))
    items.filter { it.state != 1 }
        .sortedWith(compareBy({ it.rowIndex }, { it.name }))
        .forEach { item ->
            discrepancy += listOf(
                Xlsx.Cell(item.category),
                Xlsx.Cell(item.name),
                Xlsx.Cell(item.quantity),
                Xlsx.Cell(item.entered?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""),
                Xlsx.Cell(stateLabel(item.state)),
            )
        }

    val suffix = when (kind) {
        OsItem.KIND_MBP -> "mbp"
        OsItem.KIND_OTHER -> "other"
        else -> "os"
    }
    val file = File(context.cacheDir, "exports/$suffix-${LocalDate.now()}.xlsx")
    Xlsx.write(
        file,
        listOf(
            Xlsx.Sheet("Ведомость", rows),
            Xlsx.Sheet("Расхождения", discrepancy),
        ),
    )
    return file
}
/**
 * Один Excel на все три ведомости: три листа, в каждом только расхождения
 * (совпавшие позиции не попадают). Колонки — как в исходном файле.
 */
fun exportOsAll(
    context: Context,
    osItems: List<OsItem>,
    mbpItems: List<OsItem>,
    otherItems: List<OsItem>,
    osMeta: ImportMeta,
    mbpMeta: ImportMeta,
    otherMeta: ImportMeta,
): File {
    val sheets = listOf(
        Xlsx.Sheet("ОС", discrepancyRows(osItems, osMeta)),
        Xlsx.Sheet("МБП", discrepancyRows(mbpItems, mbpMeta)),
        Xlsx.Sheet("Другое", otherRows(otherItems)),
    )
    val file = File(context.cacheDir, "exports/os-mbp-other-${LocalDate.now()}.xlsx")
    Xlsx.write(file, sheets)
    return file
}

/** «Другое» выгружаем как есть: сколько введено — столько и пишем. */
private fun otherRows(items: List<OsItem>): List<List<Xlsx.Cell>> {
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += listOf(Xlsx.Cell("Наименование"), Xlsx.Cell("Количество"))
    items.sortedBy { it.rowIndex }.forEach { item ->
        rows += listOf(
            Xlsx.Cell(item.name),
            Xlsx.Cell(item.entered?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""),
        )
    }
    return rows
}
private fun discrepancyRows(items: List<OsItem>, meta: ImportMeta): List<List<Xlsx.Cell>> {
    val header = if (meta.header.isNotEmpty()) meta.header else listOf("Категория", "Наименование", "Количество")
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += header.map { Xlsx.Cell(it) }
    items.filter { it.state != 1 }
        .sortedWith(compareBy({ it.rowIndex }, { it.name }))
        .forEach { item ->
            val cells = MutableList(header.size) { index -> item.raw.getOrNull(index) ?: "" }
            rows += cells.map { cellValue(it) }
        }
    return rows
}
private fun stateLabel(state: Int): String = when (state) {
    1 -> "Совпало"
    2 -> "Не совпало"
    else -> "Не отмечено"
}