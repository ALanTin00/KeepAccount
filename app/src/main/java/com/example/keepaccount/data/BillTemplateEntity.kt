package com.example.keepaccount.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bill_templates",
    foreignKeys = [
        ForeignKey(
            entity = BillCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sortOrder"]),
        Index(value = ["categoryId"]),
        Index(value = ["syncId"], unique = true),
    ],
)
data class BillTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val type: BillType,
    val categoryId: Int,
    val amountCents: Long?,
    val note: String,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val iconIndex: Int = 0,
    val syncId: String = newSyncId(),
)
