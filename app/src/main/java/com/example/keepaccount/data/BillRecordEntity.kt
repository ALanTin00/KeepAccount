package com.example.keepaccount.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bill_records",
    foreignKeys = [
        ForeignKey(
            entity = BillCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["category"]),
        Index(value = ["syncId"], unique = true),
    ],
)
data class BillRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: BillType,
    val category: Int,
    val amountCents: Long,
    val note: String,
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val syncId: String = newSyncId(),
)
