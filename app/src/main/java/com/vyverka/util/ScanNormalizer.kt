package com.vyverka.util

/**
 * Приведение отсканированного значения к виду, который хранится в выгрузке.
 * Сканеры иногда отдают префиксы, пробелы и служебные символы — всё это убираем.
 */
object ScanNormalizer {

    private val codeToken = Regex("[A-Za-zА-Яа-я]\\d{3,}")

    fun normalize(raw: String): String {
        var value = raw
            .replace("\uFEFF", "")
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .trim()
            .uppercase()

        // GS1-префиксы, которые иногда добавляют сканеры
        for (prefix in listOf("]C1", "]Q3", "]E0", "]D1")) {
            if (value.startsWith(prefix)) value = value.removePrefix(prefix).trim()
        }

        return value
    }

    /** Если в считанном тексте есть код вида S16161 — берём именно его. */
    fun extractCode(raw: String): String? {
        val normalized = normalize(raw)
        codeToken.find(normalized)?.let { return it.value.uppercase() }
        return normalized.takeIf { it.matches(Regex("[A-ZА-Я]\\d{3,}")) }
    }

    /** Сравнение адресов без разделителей и регистра. */
    fun sameAddress(a: String, b: String): Boolean {
        val keyA = com.vyverka.data.addressKey(a)
        val keyB = com.vyverka.data.addressKey(b)
        return keyA.isNotEmpty() && keyA == keyB
    }
}
