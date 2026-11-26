package com.vyverka.data

data class Zone(val code: String, val title: String)

val ZONES = listOf(
    Zone("Алк", "Алкоголь"),
    Zone("КиБ", "Косметика и Бытовая химия"),
    Zone("Вк", "Весовые конфеты"),
    Zone("Зам", "Заморозка"),
    Zone("Нп", "Непрофиль"),
    Zone("Охл", "Охлажденка"),
    Zone("Пр", "Продукты"),
    Zone("Сиг", "Сигареты"),
    Zone("Фр", "Фреш"),
    Zone("Алк нд", "Алкоголь НД"),
)

fun zoneTitle(codeOrTitle: String): String {
    val zone = ZONES.firstOrNull { it.code.equals(codeOrTitle, ignoreCase = true) || it.title.equals(codeOrTitle, ignoreCase = true) }
    return zone?.title ?: codeOrTitle
}

/** Короткое обозначение зоны для чипа: из файла может прийти полное название. */
fun zoneCode(codeOrTitle: String): String {
    val value = codeOrTitle.trim()
    if (value.isEmpty()) return ""
    val zone = ZONES.firstOrNull {
        it.code.equals(value, ignoreCase = true) || it.title.equals(value, ignoreCase = true)
    }
    return zone?.code ?: value
}

/**
 * Адрес вида `ТЗ•СК•Р01•02•39` (разделители — `•`, `*`, `·`).
 * Ряд, стеллаж и полка — последние сегменты; длина бывает разной.
 */
data class LocationItem(
    val id: Long,
    val code: String = "",
    val address: String,
    val zone: String,
    val originalZone: String,
    val quantity: Double,
    val checked: Boolean = false,
    val missing: Boolean = false,
    val note: String = "",
    val rowIndex: Int = 0,
    val raw: List<String> = emptyList(),
)

data class PalletItem(
    val id: Long,
    val number: String,
    val quantity: Double,
    /** 0 — не проверено, 1 — есть, 2 — нет. */
    val state: Int = 0,
    val rowIndex: Int = 0,
    val raw: List<String> = emptyList(),
)

data class AddressParts(
    val row: String,
    val rack: String,
    val shelf: String,
    val rackKey: String,
) {
    /** Рабочий адрес: в нём есть ряд вида Р01, А00, Х02, НП01. */
    val isWork: Boolean get() = row.isNotEmpty()

    companion object {
        private val separators = charArrayOf('*', '•', '·', '|')
        private val rowPattern = Regex("^(Р|P|А|A|Х|X|НП|NP)\\d+$", RegexOption.IGNORE_CASE)

        fun of(address: String): AddressParts {
            val parts = address.split(*separators).map { it.trim() }.filter { it.isNotEmpty() }
            val row = parts.firstOrNull { rowPattern.matches(it) } ?: ""
            val shelf = parts.getOrNull(parts.size - 1) ?: ""
            val rack = parts.getOrNull(parts.size - 2) ?: ""
            val rackKey = if (parts.size >= 2) parts.dropLast(1).joinToString("•") else address
            return AddressParts(row, rack, shelf, rackKey)
        }
    }
}

fun naturalAddressCompare(a: String, b: String): Int {
    val pa = a.split(*charArrayOf('*', '•', '·', '|'))
    val pb = b.split(*charArrayOf('*', '•', '·', '|'))
    for (i in 0 until minOf(pa.size, pb.size)) {
        val x = pa[i].trim()
        val y = pb[i].trim()
        val nx = x.toIntOrNull()
        val ny = y.toIntOrNull()
        val cmp = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
        if (cmp != 0) return cmp
    }
    return pa.size.compareTo(pb.size)
}
