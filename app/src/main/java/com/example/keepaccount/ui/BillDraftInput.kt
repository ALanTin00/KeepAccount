package com.example.keepaccount.ui

import com.example.keepaccount.data.BillType
import java.time.LocalDate

data class BillDraftInput(
    val editingRecordId: Long? = null,
    val editingCreatedAt: Long = System.currentTimeMillis(),
    val type: BillType = BillType.EXPENSE,
    val category: Int? = null,
    val amountCents: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    val templateName: String? = null,
)

