package com.vyverka.data

import android.content.Context
import java.io.File

data class DmpItem(
    val id: Long,
    val address: String,
    val photoPath: String? = null,
    val scannedAt: Long = System.currentTimeMillis(),
    val code: String = "",
)

data class ScanMatch(val code: String, val address: String)

/** Файл фото для адреса ДМП: имя строится из самого адреса. */
fun dmpPhotoFile(context: Context, address: String): File {
    val dir = File(context.filesDir, "dmp").apply { mkdirs() }
    val safe = address.replace(Regex("[^A-Za-z0-9А-Яа-я]+"), "_").trim('_')
    return File(dir, "$safe.jpg")
}
