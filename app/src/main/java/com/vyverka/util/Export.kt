package com.vyverka.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.vyverka.data.AddressParts
import com.vyverka.data.LocationItem
import com.vyverka.data.naturalAddressCompare
import java.io.File
import java.time.LocalDate

private fun statusOf(item: LocationItem): String = when {
    item.missing -> "Нет адреса"
    item.checked -> "Проверен"
    else -> "Не проверен"
}

/**
 * Выгружает выверку в Excel.
 * Красная заливка — строки под обнуление (нет адреса / примечание «Обнулить»),
 * зелёная — изменённая аналитическая зона.
 */
fun exportVyverka(context: Context, items: List<LocationItem>): File {
    val header = listOf(
        "Адрес", "Ряд", "Стеллаж", "Полка",
        "Зона (было)", "Зона (стало)", "Товар", "Примечание", "Статус",
    )

    val rows = mutableListOf<List<Xlsx.Cell>>()
    rows += header.map { Xlsx.Cell(it) }

    items.sortedWith { a, b -> naturalAddressCompare(a.address, b.address) }.forEach { item ->
        val parts = AddressParts.of(item.address)
        val style = when {
            item.missing || item.note == "Обнулить" -> 1
            item.note == "ШК" -> 3
            item.zone != item.originalZone -> 2
            else -> 0
        }
        rows += listOf(
            Xlsx.Cell(item.address, style),
            Xlsx.Cell(parts.row, style),
            Xlsx.Cell(parts.rack, style),
            Xlsx.Cell(parts.shelf, style),
            Xlsx.Cell(item.originalZone, style),
            Xlsx.Cell(item.zone, style),
            Xlsx.Cell(if (item.quantity > 0) item.quantity else null, style),
            Xlsx.Cell(item.note, style),
            Xlsx.Cell(statusOf(item), style),
        )
    }

    val file = File(context.cacheDir, "exports/vyverka-${LocalDate.now()}.xlsx")
    Xlsx.write(file, listOf(Xlsx.Sheet("Выверка", rows)))
    return file
}

fun shareFile(context: Context, file: File, mime: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Выверка местоположений")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
