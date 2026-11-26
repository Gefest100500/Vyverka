package com.vyverka.data

data class PalletItem(
    val id: Long,
    val number: String,
    val quantity: Double,
    /** 0 — не проверено, 1 — есть, 2 — нет. */
    val state: Int = 0,
)
