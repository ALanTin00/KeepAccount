package com.example.keepaccount.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bill_categories",
    indices = [
        Index(value = ["type", "sortOrder"]),
        Index(value = ["syncId"], unique = true),
    ],
)
data class BillCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val type: BillType,
    val iconIndex: Int,
    val sortOrder: Int,
    val isActive: Boolean = true,
    val isBuiltIn: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val syncId: String = newSyncId(),
)

fun BillCategoryEntity.toDomain(): BillCategory =
    BillCategory(
        id = id,
        name = name,
        type = type,
        iconIndex = iconIndex,
        isActive = isActive,
        isBuiltIn = isBuiltIn,
    )
