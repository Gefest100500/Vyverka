package com.vyverka.util

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Чтение таблиц без внешних библиотек: XLSX (zip + xml) и CSV/TSV.
 * Разбор XML ручной (без регулярок) — иначе 7000 строк читаются слишком долго.
 */
object TableReader {

    fun read(fileName: String, stream: InputStream): List<List<String>> {
        val bytes = stream.readBytes()
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".xlsx") -> readXlsx(bytes)
            lower.endsWith(".xls") -> readXls(bytes)
            else -> readCsvOrTsv(bytes)
        }
    }

    // ── XLS (BIFF8) через JExcelApi ──────────────────────────────────────────

    private fun readXls(bytes: ByteArray): List<List<String>> {
        val book = jxl.Workbook.getWorkbook(ByteArrayInputStream(bytes))
        try {
            if (book.numberOfSheets == 0) return emptyList()
            val sheet = book.getSheet(0)
            val rows = ArrayList<List<String>>(sheet.rows)
            for (row in 0 until sheet.rows) {
                val cells = ArrayList<String>(sheet.columns)
                for (column in 0 until sheet.columns) {
                    val cell = sheet.getCell(column, row)
                    cells += when (cell) {
                        is jxl.DateCell -> java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.US).format(cell.date)
                        is jxl.NumberCell -> {
                            val value = cell.value
                            if (value == Math.floor(value) && !value.isInfinite()) {
                                value.toLong().toString()
                            } else {
                                value.toString()
                            }
                        }
                        else -> cell.contents?.trim().orEmpty()
                    }
                }
                rows += cells
            }
            return rows
        } finally {
            book.close()
        }
    }

    // ── XLSX ─────────────────────────────────────────────────────────────────

    private fun readXlsx(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == "xl/sharedStrings.xml" || name.startsWith("xl/worksheets/sheet")) {
                    entries[name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val shared = entries["xl/sharedStrings.xml"]
            ?.let { parseSharedStrings(String(it, Charsets.UTF_8)) }
            ?: emptyList()
        val sheetKey = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }.minOrNull()
            ?: return emptyList()
        return parseSheet(String(entries[sheetKey]!!, Charsets.UTF_8), shared)
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val result = ArrayList<String>()
        var index = 0
        while (true) {
            val start = xml.indexOf("<si", index).takeIf { it >= 0 } ?: break
            val bodyStart = xml.indexOf('>', start).takeIf { it >= 0 } ?: break
            val end = xml.indexOf("</si>", bodyStart).takeIf { it >= 0 } ?: break
            result += collectText(xml.substring(bodyStart + 1, end)).ifEmpty { "" }
            index = end + 5
        }
        return result
    }

    private fun collectText(fragment: String): String {
        val sb = StringBuilder()
        var index = 0
        while (true) {
            val start = fragment.indexOf("<t", index).takeIf { it >= 0 } ?: break
            val bodyStart = fragment.indexOf('>', start).takeIf { it >= 0 } ?: break
            if (fragment.getOrNull(bodyStart - 1) == '/') {
                index = bodyStart + 1
                continue
            }
            val end = fragment.indexOf("</t>", bodyStart).takeIf { it >= 0 } ?: break
            sb.append(unescape(fragment.substring(bodyStart + 1, end)))
            index = end + 4
        }
        return sb.toString()
    }

    private fun parseSheet(xml: String, shared: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var index = xml.indexOf("<sheetData")
        if (index < 0) return emptyList()
        index = xml.indexOf('>', index).takeIf { it >= 0 } ?: return emptyList()

        while (true) {
            val rowStart = xml.indexOf("<row", index).takeIf { it >= 0 } ?: break
            val rowBodyStart = xml.indexOf('>', rowStart).takeIf { it >= 0 } ?: break
            val rowEnd = xml.indexOf("</row>", rowBodyStart).takeIf { it >= 0 } ?: break
            val body = xml.substring(rowBodyStart + 1, rowEnd)

            val cells = HashMap<Int, String>()
            var c = 0
            while (true) {
                val cellStart = body.indexOf("<c", c).takeIf { it >= 0 } ?: break
                val cellBodyStart = body.indexOf('>', cellStart).takeIf { it >= 0 } ?: break
                if (body.getOrNull(cellBodyStart - 1) == '/') {
                    c = cellBodyStart + 1
                    continue
                }
                val cellEnd = body.indexOf("</c>", cellBodyStart).takeIf { it >= 0 } ?: break
                val attrs = body.substring(cellStart + 2, cellBodyStart)
                val inner = body.substring(cellBodyStart + 1, cellEnd)

                val ref = attribute(attrs, "r")
                if (ref != null) {
                    val column = columnIndex(ref.filter { it in 'A'..'Z' })
                    val type = attribute(attrs, "t")
                    val text = when (type) {
                        "s" -> innerTag(inner, "v")?.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                        "inlineStr" -> collectText(inner)
                        "str" -> innerTag(inner, "v")?.let { unescape(it) } ?: ""
                        else -> innerTag(inner, "v")?.let { unescape(it) } ?: ""
                    }
                    cells[column] = text.trim()
                }
                c = cellEnd + 4
            }

            if (cells.isNotEmpty()) {
                val max = cells.keys.max()
                rows += (0..max).map { cells[it] ?: "" }
            }
            index = rowEnd + 6
        }
        return rows
    }

    private fun attribute(attrs: String, name: String): String? {
        val key = "$name=\""
        val start = attrs.indexOf(key)
        if (start < 0) return null
        val valueStart = start + key.length
        val end = attrs.indexOf('"', valueStart)
        if (end < 0) return null
        return attrs.substring(valueStart, end)
    }

    private fun innerTag(fragment: String, tag: String): String? {
        val open = fragment.indexOf("<$tag")
        if (open < 0) return null
        val bodyStart = fragment.indexOf('>', open)
        if (bodyStart < 0) return null
        if (fragment.getOrNull(bodyStart - 1) == '/') return ""
        val end = fragment.indexOf("</$tag>", bodyStart)
        if (end < 0) return null
        return fragment.substring(bodyStart + 1, end)
    }

    private fun columnIndex(letters: String): Int {
        var index = 0
        for (ch in letters) index = index * 26 + (ch - 'A' + 1)
        return index - 1
    }

    // ── CSV / TSV ────────────────────────────────────────────────────────────

    private fun readCsvOrTsv(bytes: ByteArray): List<List<String>> {
        val text = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val delimiter = listOf(';', ',', '\t').maxByOrNull { d -> lines.take(5).sumOf { it.count { c -> c == d } } } ?: ';'
        return lines.map { parseLine(it, delimiter) }
    }

    private fun parseLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString().trim()
        return result
    }

    private fun unescape(value: String): String {
        if (value.indexOf('&') < 0) return value
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '&') {
                val end = value.indexOf(';', i)
                if (end > i && end - i <= 10) {
                    val code = value.substring(i + 1, end)
                    val replacement = when {
                        code.startsWith("#x") || code.startsWith("#X") ->
                            code.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
                        code.startsWith("#") ->
                            code.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) }
                        code == "lt" -> "<"
                        code == "gt" -> ">"
                        code == "quot" -> "\""
                        code == "apos" -> "'"
                        code == "amp" -> "&"
                        else -> null
                    }
                    if (replacement != null) {
                        sb.append(replacement)
                        i = end + 1
                        continue
                    }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}
