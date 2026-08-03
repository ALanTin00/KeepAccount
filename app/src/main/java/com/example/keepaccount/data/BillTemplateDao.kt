package com.example.keepaccount.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BillTemplateDao {
    @Query("SELECT * FROM bill_templates ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<BillTemplateEntity>>

    @Query("SELECT * FROM bill_templates ORDER BY sortOrder, id")
    suspend fun getAll(): List<BillTemplateEntity>

    @Query("SELECT * FROM bill_templates WHERE id = :id")
    suspend fun getById(id: Long): BillTemplateEntity?

    @Query("SELECT * FROM bill_templates WHERE syncId = :syncId")
    suspend fun getBySyncId(syncId: String): BillTemplateEntity?

    @Query("SELECT COUNT(*) FROM bill_templates WHERE categoryId = :categoryId")
    suspend fun countByCategory(categoryId: Int): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM bill_templates")
    suspend fun nextSortOrder(): Int

    @Insert
    suspend fun insert(entity: BillTemplateEntity): Long

    @Insert
    suspend fun insertAll(entities: List<BillTemplateEntity>)

    @Update
    suspend fun update(entity: BillTemplateEntity)

    @Query("UPDATE bill_templates SET sortOrder = :sortOrder, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int, updatedAt: Long)

    @Query("DELETE FROM bill_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bill_templates")
    suspend fun deleteAll()
}

