package com.example.keepaccount.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BillCategoryDao {
    @Query("SELECT * FROM bill_categories ORDER BY type, sortOrder, id")
    fun observeAll(): Flow<List<BillCategoryEntity>>

    @Query("SELECT * FROM bill_categories WHERE isActive = 1 ORDER BY type, sortOrder, id")
    fun observeActive(): Flow<List<BillCategoryEntity>>

    @Query("SELECT * FROM bill_categories ORDER BY type, sortOrder, id")
    suspend fun getAll(): List<BillCategoryEntity>

    @Query("SELECT * FROM bill_categories WHERE isActive = 1 ORDER BY type, sortOrder, id")
    suspend fun getActive(): List<BillCategoryEntity>

    @Query("SELECT * FROM bill_categories WHERE id = :id")
    suspend fun getById(id: Int): BillCategoryEntity?

    @Query("SELECT * FROM bill_categories WHERE syncId = :syncId")
    suspend fun getBySyncId(syncId: String): BillCategoryEntity?

    @Query("SELECT COUNT(*) FROM bill_categories WHERE type = :type AND isActive = 1")
    suspend fun countActive(type: BillType): Int

    @Query(
        """
        SELECT COUNT(*) FROM bill_categories
        WHERE type = :type AND isActive = 1 AND id != :excludeId
            AND name = :name COLLATE NOCASE
        """,
    )
    suspend fun countActiveByName(type: BillType, name: String, excludeId: Int = -1): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: BillCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<BillCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BillCategoryEntity>)

    @Update
    suspend fun update(entity: BillCategoryEntity)

    @Query("UPDATE bill_categories SET sortOrder = :sortOrder, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSortOrder(id: Int, sortOrder: Int, updatedAt: Long)

    @Query("DELETE FROM bill_categories WHERE id = :id")
    suspend fun deleteById(id: Int)
}
