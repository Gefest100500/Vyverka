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

/** Строка ведомости ОС или МБП: категория, наименование и количество. */
data class OsItem(
    val id: Long,
    /** "os" — основные средства, "mbp" — МБП и забаланс. */
    val kind: String = KIND_OS,
    val category: String = "",
    val name: String,
    val quantity: Double = 0.0,
    /** Введённое количество; отметка ставится, когда совпало с ведомостью. */
    val entered: Double? = null,
    /** 0 — не проверено, 1 — есть (совпало), 2 — не совпало. */
    val state: Int = 0,
    val rowIndex: Int = 0,
    val raw: List<String> = emptyList(),
) {
    companion object {
        const val KIND_OS = "os"
        const val KIND_MBP = "mbp"
        const val KIND_OTHER = "other"
    }
}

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

const val COMMENT_WAITING = "Товар в пути, ожидание прихода"
const val COMMENT_PRESENT = "Товар есть, не изменено МХ у операции"

val WAYBILL_COMMENTS = listOf(COMMENT_WAITING, COMMENT_PRESENT)

/** Строка вкладки «Товар в пути» — операция приёмки. */
data class WaybillItem(
    val id: Long,
    val operation: String,
    val cart: String,
    val quantity: Double,
    val amount: Double,
    val comment: String = "",
    val contractor: String = "",
    val opDate: String = "",
    val rowIndex: Int = 0,
    val raw: List<String> = emptyList(),
)

/** «РЦ Подольск Федеральный (а)» → «РЦ Подольск». */
fun contractorCity(raw: String): String {
    val value = raw.trim()
    if (value.isEmpty()) return ""
    val match = Regex("РЦ\\s+([А-Яа-яЁё\\-]+)").find(value)
    if (match != null) return "РЦ ${match.groupValues[1]}"
    return value.substringBefore(" (").trim()
}

/** Excel-серийник (46336) → 10.11.2026. */
fun excelDate(raw: String): String {
    val value = raw.trim()
    if (value.isEmpty()) return ""
    val number = value.replace(',', '.').toDoubleOrNull()
    if (number != null && number > 1000) {
        val date = java.time.LocalDate.of(1899, 12, 30).plusDays(number.toLong())
        return date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }
    // «11/10/26» из старых .xls → 10.11.2026
    Regex("^(\\d{1,2})/(\\d{1,2})/(\\d{2,4})$").find(value)?.let { match ->
        val month = match.groupValues[1].toIntOrNull() ?: return@let
        val day = match.groupValues[2].toIntOrNull() ?: return@let
        val yearRaw = match.groupValues[3]
        val year = if (yearRaw.length == 2) 2000 + (yearRaw.toIntOrNull() ?: 0) else yearRaw.toIntOrNull() ?: 0
        return String.format(java.util.Locale.US, "%02d.%02d.%04d", day, month, year)
    }
    return value
}

/** Ключ адреса без разделителей и различий латиница/кириллица. */
fun addressKey(value: String): String {
    val sb = StringBuilder(value.length)
    for (ch in value.uppercase()) {
        when (ch) {
            'A' -> sb.append('А')
            'B' -> sb.append('В')
            'C' -> sb.append('С')
            'E' -> sb.append('Е')
            'H' -> sb.append('Н')
            'K' -> sb.append('К')
            'M' -> sb.append('М')
            'O' -> sb.append('О')
            'P' -> sb.append('Р')
            'T' -> sb.append('Т')
            'X' -> sb.append('Х')
            'Y' -> sb.append('У')
            else -> if (ch.isLetterOrDigit()) sb.append(ch)
        }
    }
    return sb.toString()
}

/** Адрес совпадает, если ключ запроса входит в ключ адреса. */
fun addressMatches(address: String, query: String): Boolean {
    val needle = addressKey(query)
    if (needle.isEmpty()) return true
    return addressKey(address).contains(needle)
}

/** Сравнение по последним 4 цифрам: «7706» найдёт тележку 13217706. */
fun matchesTail(value: String, query: String, digits: Int = 4): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    val source = value.trim()
    if (source.isEmpty()) return false
    if (needle.all { it.isDigit() }) {
        val digitsOnly = source.filter { it.isDigit() }
        return digitsOnly.length >= needle.length &&
            digitsOnly.takeLast(if (needle.length >= digits) needle.length else digits).endsWith(needle)
    }
    return source.endsWith(needle, ignoreCase = true) || source.contains(needle, ignoreCase = true)
}