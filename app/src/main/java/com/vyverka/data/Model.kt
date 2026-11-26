package com.vyverka.data

val ZONES = listOf(
    "Зона 1", "Зона 2", "Зона 3", "Зона 4", "Зона 5", "Зона 6",
    "Зона 7", "Зона 8", "Зона 9", "Зона 10", "Зона 11",
)

/**
 * Адрес вида `ТЗ*СТ*Р01*02*03`:
 *  - ТЗ/СТ — префикс объекта,
 *  - Р01 — ряд,
 *  - 02 — стеллаж в ряду,
 *  - 03 — полка на стеллаже.
 * Длина может отличаться, поэтому разбираем «с конца».
 */
data class LocationItem(
    val id: Long,
    val address: String,
    val zone: String,
    val originalZone: String,
    val quantity: Double,
    val checked: Boolean = false,
    val missing: Boolean = false,
    val note: String = "",
)

data class AddressParts(
    val row: String,
    val rack: String,
    val shelf: String,
    val rackKey: String,
) {
    companion object {
        fun of(address: String): AddressParts {
            val parts = address.split('*')
            val shelf = parts.getOrNull(parts.size - 1) ?: ""
            val rack = parts.getOrNull(parts.size - 2) ?: ""
            val row = parts.getOrNull(parts.size - 3) ?: ""
            val rackKey = if (parts.size >= 2) parts.dropLast(1).joinToString("*") else address
            return AddressParts(row, rack, shelf, rackKey)
        }
    }
}

fun naturalAddressCompare(a: String, b: String): Int {
    val pa = a.split('*')
    val pb = b.split('*')
    for (i in 0 until minOf(pa.size, pb.size)) {
        val x = pa[i]
        val y = pb[i]
        val nx = x.toIntOrNull()
        val ny = y.toIntOrNull()
        val cmp = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
        if (cmp != 0) return cmp
    }
    return pa.size.compareTo(pb.size)
}
