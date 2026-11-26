package com.vyverka.util

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Чтение таблиц без внешних библиотек: XLSX (zip + xml) и CSV/TSV.
 * Возвращает список строк, где каждая строка — список значений по колонкам.
 */
object TableReader {

    fun read(fileName: String, stream: InputStream): List<List<String>> {
        val bytes = stream.readBytes()
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".xlsx") -> readXlsx(bytes)
            lower.endsWith(".xls") -> readCsvOrTsv(bytes) // старый формат не поддерживаем — пробуем как текст
            else -> readCsvOrTsv(bytes)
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

        val shared = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(String(it, Charsets.UTF_8)) } ?: emptyList()
        val sheetKey = entries.keys.filter { it.startsWith("xl/worksheets/sheet") }.minOrNull()
            ?: return emptyList()
        return parseSheet(String(entries[sheetKey]!!, Charsets.UTF_8), shared)
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val result = mutableListOf<String>()
        Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { si ->
            val text = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL).findAll(si.groupValues[1])
                .joinToString("") { unescape(it.groupValues[1]) }
            result += text
        }
        return result
    }

    private fun parseSheet(xml: String, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { rowMatch ->
            val cells = mutableMapOf<Int, String>()
            Regex("<c([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL).findAll(rowMatch.groupValues[1]).forEach { cell ->
                val attrs = cell.groupValues[1]
                val body = cell.groupValues[2]
                val ref = Regex("r=\"([A-Z]+)\\d+\"").find(attrs)?.groupValues?.get(1) ?: return@forEach
                val type = Regex("t=\"([^\"]+)\"").find(attrs)?.groupValues?.get(1)
                val column = columnIndex(ref)
                val value = when (type) {
                    "s" -> {
                        val index = Regex("<v>(.*?)</v>").find(body)?.groupValues?.get(1)?.toIntOrNull()
                        index?.let { shared.getOrNull(it) } ?: ""
                    }
                    "inlineStr" -> Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                        .find(body)?.groupValues?.get(1)?.let { unescape(it) } ?: ""
                    else -> Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
                        .find(body)?.groupValues?.get(1)?.let { unescape(it) } ?: ""
                }
                cells[column] = value.trim()
            }
            if (cells.isNotEmpty()) {
                val max = cells.keys.max()
                rows += (0..max).map { cells[it] ?: "" }
            }
        }
        return rows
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
        var result = Regex("&#(\\d+);").replace(value) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code == null) match.value else String(Character.toChars(code))
        }
        result = Regex("&#x([0-9a-fA-F]+);").replace(result) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code == null) match.value else String(Character.toChars(code))
        }
        return result
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }
}
