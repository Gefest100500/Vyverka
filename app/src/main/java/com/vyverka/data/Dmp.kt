package com.vyverka.data

import android.content.Context
import java.io.File

data class DmpItem(
    val id: Long,
    val address: String,
    val photoPath: String? = null,
)

fun demoDmp(): List<DmpItem> = (1..12).map { index ->
    DmpItem(
        id = index.toLong(),
        address = "ТЗ*СТ*ДМП*" + index.toString().padStart(2, '0'),
    )
}

fun dmpPhotoFile(context: Context, id: Long): File {
    val dir = File(context.filesDir, "dmp").apply { mkdirs() }
    return File(dir, "dmp-$id.jpg")
}
