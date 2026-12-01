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
    "РЎС‚", "РЎС‚Р°С‚СѓСЃ РњРџ", "РЁС‚СЂРёС… РєРѕРґ", "РќР°РёРјРµРЅРѕРІР°РЅРёРµ РњРџ", "РўРѕРІ. РїРѕР·",
    "РљРѕР»-РІРѕ С‚РѕРІ.РїРѕР·. РїРѕ РјРµСЂС‡РµРЅРґР°Р№Р·РёРЅРіСѓ", "РќР°Р»РёС‡РёРµ", "РђРЅР°Р»РёС‚РёС‡РµСЃРєР°СЏ Р·РѕРЅР°", "РџСЂРёРјРµС‡Р°РЅРёРµ",
    "Р—РѕРЅР°", "Р СЏРґ", "РЎРµРєС†РёСЏ", "РЈСЂРѕРІРµРЅСЊ", "РўРёРї РњРџ", "РЎС‚ РїРµСЂРµСЃС‡РµС‚Р°",
    "Р”Р°С‚Р° РїРµСЂРµСЃС‡РµС‚Р°", "РЎС‡РёС‚Р°Р»", "Р•Рґ. С‚РѕРІ.", "РЎС‚РѕРёРј. С‚РѕРІР°СЂР°", "РњР°РєСЃ СЃС‚РѕРёРј",
)

private val palletHeader = listOf(
    "РЎС‚", "в„–", "РЁС‚СЂРёС… РєРѕРґ", "РќР°РёРјРµРЅРѕРІР°РЅРёРµ РњРџ", "в„– РџР°Р»Р»РµС‚С‹", "РўРёРї РїР°Р»Р»РµС‚Р°", "РўРѕРІ. РїРѕР·",
    "РџСЂРёРѕСЂРёС‚РµС‚ РїРµСЂРµСЃС‡РµС‚Р°", "РўРёРї РњРџ", "Р”Р°С‚Р° РїРµСЂРµСЃС‡РµС‚Р°", "РљРµРј РїРѕСЃС‡РёС‚Р°РЅРѕ", "РџСЂРёРјРµС‡Р°РЅРёРµ",
    "Р—Р°РґР°РЅРёРµ РЅР° СЃРїСѓСЃРє", "Р•Рґ. С‚РѕРІ.", "Р—РѕРЅР°", "Р СЏРґ", "РЎРµРєС†РёСЏ",
    "Р”Р°С‚Р° СЃРѕР·РґР°РЅРёСЏ РїР°Р»Р»РµС‚С‹", "РџРѕСЃР»РµРґРЅРµРµ РґРµР№СЃС‚РІРёРµ СЃ РїР°Р»Р»РµС‚РѕР№",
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
 * Р’С‹РіСЂСѓР·РєР° В«РєР°Рє Р±С‹Р»РѕВ»: РёСЃС…РѕРґРЅС‹Рµ РєРѕР»РѕРЅРєРё, РІ РєРѕС‚РѕСЂС‹Рµ РїРѕРґСЃС‚Р°РІР»СЏСЋС‚СЃСЏ
 * Р°РЅР°Р»РёС‚РёС‡РµСЃРєР°СЏ Р·РѕРЅР° Рё РїСЂРёРјРµС‡Р°РЅРёРµ. РЎС‚СЂРѕРєРё СЃ РѕР±РЅСѓР»РµРЅРёРµРј вЂ” РєСЂР°СЃРЅС‹Рµ,
 * СЃ РЁРљ вЂ” Р¶С‘Р»С‚С‹Рµ, РёР·РјРµРЅС‘РЅРЅР°СЏ Р·РѕРЅР° вЂ” Р·РµР»С‘РЅР°СЏ.
 */
fun exportVyverka(context: Context, items: List<LocationItem>, meta: ImportMeta): File {
    val header = if (meta.header.isNotEmpty()) meta.header else locationHeader
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += header.map { Xlsx.Cell(it) }

    items.sortedWith(compareBy({ it.rowIndex }, { it.address })).forEach { item ->
        val style = when {
            item.missing || item.note == "РћР±РЅСѓР»РёС‚СЊ" -> 1
            item.note == "РЁРљ" -> 3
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
    Xlsx.write(file, listOf(Xlsx.Sheet("Р’С‹РІРµСЂРєР°", rows)))
    return file
}

/** Р’С‹РіСЂСѓР·РєР° РїР°Р»Р»РµС‚ В«РєР°Рє Р±С‹Р»РѕВ»: РёСЃС…РѕРґРЅС‹Рµ РєРѕР»РѕРЅРєРё Р±РµР· РёР·РјРµРЅРµРЅРёР№. */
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
    Xlsx.write(file, listOf(Xlsx.Sheet("РџР°Р»Р»РµС‚С‹", rows)))
    return file
}

private val waybillHeader = listOf(
    "в„–", "РЎС‚", "РЎС‚", "РЎС‚Р°С‚СѓСЃ", "в„– РѕРїРµСЂР°С†РёРё", "Р”Р°С‚Р° РѕРїРµСЂР°С†РёРё", "РќРѕРјРµСЂ С‚РµР»РµР¶РєРё",
    "РЎС‚Р°РЅРґ РєРѕРјРјРµРЅС‚Р°СЂРёР№", "Р’РѕР·СЂР°СЃС‚, РґРЅ", "РљРѕР»-РІРѕ С‚РѕРІР°СЂРѕРІ", "РЎСѓРјРјР° РѕРїРµСЂР°С†РёРё", "РўРёРї",
    "РљРѕРЅС‚СЂР°РіРµРЅС‚", "РњРҐ РѕРїРµСЂР°С†РёРё", "РџСЂРёРµРјРєР° РїРѕ РўРЎР”", "Р’РџРђ", "Р”РЅРµР№ РЅР° РњРҐ", "Р”Р°С‚Р° СЂР°СЃСЃР»РµРґ",
    "Р Р°СЃСЃР»РµРґРѕРІР°Р» СЃРѕС‚СЂСѓРґРЅРёРє", "РљРѕРјРјРµРЅС‚Р°СЂРёР№", "РўРёРї РѕС€РёР±РєРё", "Р¤РРћ РІРёРЅРѕРІРЅРѕРіРѕ", "Р”Р°С‚Р° РґРѕРє-С‚Р°",
    "Р”Р°С‚Р° РїРѕСЃС‚СѓРїР». РЅР° РњРҐ", "РџРѕР»СЊР·РѕРІР°С‚РµР»СЊ",
)

/** Р’С‹РіСЂСѓР·РєР° В«РўРѕРІР°СЂ РІ РїСѓС‚РёВ»: С‚Рµ Р¶Рµ РєРѕР»РѕРЅРєРё, Р·Р°РїРѕР»РЅРµРЅ В«РЎС‚Р°РЅРґ РєРѕРјРјРµРЅС‚Р°СЂРёР№В». */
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
    Xlsx.write(file, listOf(Xlsx.Sheet("РўРѕРІР°СЂ РІ РїСѓС‚Рё", rows)))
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
fun exportOs(context: Context, items: List<OsItem>, meta: ImportMeta): File {
    val header = if (meta.header.isNotEmpty()) meta.header else osHeader
    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += (header + "Наличие").map { Xlsx.Cell(it) }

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
        row += Xlsx.Cell(stateLabel(item.state), style)
        rows += row
    }

    val discrepancy = mutableListOf<List<Xlsx.Cell>>()
    discrepancy += osHeader.map { Xlsx.Cell(it) }
    items.filter { it.state != 1 }
        .sortedWith(compareBy({ it.rowIndex }, { it.name }))
        .forEach { item ->
            discrepancy += listOf(
                Xlsx.Cell(item.name),
                Xlsx.Cell(item.quantity),
                Xlsx.Cell(stateLabel(item.state)),
            )
        }

    val file = File(context.cacheDir, "exports/os-.xlsx")
    Xlsx.write(
        file,
        listOf(
            Xlsx.Sheet("Позиции", rows),
            Xlsx.Sheet("Расхождения", discrepancy),
        ),
    )
    return file
}

private fun stateLabel(state: Int): String = when (state) {
    1 -> "Есть"
    2 -> "Нет"
    else -> "Не отмечено"
}