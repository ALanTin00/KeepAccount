package com.example.keepaccount.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BillRecordDao {
    @Insert
    suspend fun insert(record: BillRecordEntity): Long

    @Insert
    suspend fun insertAll(records: List<BillRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoring(records: List<BillRecordEntity>): List<Long>

    @Update
    suspend fun update(record: BillRecordEntity)

    @Query("SELECT * FROM bill_records WHERE id = :id")
    suspend fun getById(id: Long): BillRecordEntity?

    @Query("DELETE FROM bill_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bill_records")
    suspend fun deleteAll()

    @Query("DELETE FROM bill_records WHERE occurredAt >= :startMillis AND occurredAt < :endMillis")
    suspend fun deleteBetween(startMillis: Long, endMillis: Long)

    @Query("SELECT COUNT(*) FROM bill_records WHERE occurredAt >= :startMillis AND occurredAt < :endMillis")
    suspend fun countBetween(startMillis: Long, endMillis: Long): Int

    @Query("SELECT * FROM bill_records ORDER BY occurredAt DESC, id DESC")
    suspend fun getAllRecords(): List<BillRecordEntity>

    @Query("SELECT COUNT(*) FROM bill_records")
    suspend fun countAllRecords(): Int

    @Query("SELECT syncId FROM bill_records WHERE syncId IN (:syncIds)")
    suspend fun getExistingSyncIds(syncIds: List<String>): List<String>

    @Query("SELECT * FROM bill_records ORDER BY id ASC LIMIT :limit OFFSET :offset")
    suspend fun getAllRecordsPage(limit: Int, offset: Int): List<BillRecordEntity>

    @Query("SELECT COUNT(*) FROM bill_records WHERE category = :categoryId")
    suspend fun countByCategory(categoryId: Int): Int

    @Query(
        """
        SELECT * FROM bill_records
        WHERE occurredAt >= :startMillis AND occurredAt < :endMillis
            AND (:category IS NULL OR category = :category)
        ORDER BY occurredAt DESC, id DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun getRecordsPageForMonth(
        startMillis: Long,
        endMillis: Long,
        category: Int?,
        limit: Int,
        offset: Int,
    ): List<BillRecordEntity>

    @Query(
        """
        SELECT bill_records.* FROM bill_records
        LEFT JOIN bill_categories ON bill_categories.id = bill_records.category
        WHERE (:keyword = '' OR bill_records.note LIKE '%' || :keyword || '%'
            OR bill_categories.name LIKE '%' || :keyword || '%')
            AND (:type IS NULL OR bill_records.type = :type)
            AND (:category IS NULL OR bill_records.category = :category)
            AND (:minAmount IS NULL OR bill_records.amountCents >= :minAmount)
            AND (:maxAmount IS NULL OR bill_records.amountCents <= :maxAmount)
            AND (:startMillis IS NULL OR bill_records.occurredAt >= :startMillis)
            AND (:endMillis IS NULL OR bill_records.occurredAt < :endMillis)
        ORDER BY bill_records.occurredAt DESC, bill_records.id DESC
        """,
    )
    suspend fun search(
        keyword: String,
        type: BillType?,
        category: Int?,
        minAmount: Long?,
        maxAmount: Long?,
        startMillis: Long?,
        endMillis: Long?,
    ): List<BillRecordEntity>

    @Transaction
    suspend fun insertDeduplicated(records: List<BillRecordEntity>): ImportRecordsResult {
        if (records.isEmpty()) {
            return ImportRecordsResult(importedCount = 0, skippedDuplicateCount = 0)
        }

        val existingRecords = getAllRecords()
        val existingKeys = existingRecords.map { it.contentKey() }.toMutableSet()
        val usedSyncIds = existingRecords.map { it.syncId }.toMutableSet()
        val newRecords = records
            .filter { existingKeys.add(it.contentKey()) }
            .map { record ->
                var candidate = record
                while (!usedSyncIds.add(candidate.syncId)) {
                    candidate = candidate.copy(syncId = newSyncId())
                }
                candidate
            }
        if (newRecords.isNotEmpty()) {
            insertAll(newRecords)
        }
        return ImportRecordsResult(
            importedCount = newRecords.size,
            skippedDuplicateCount = records.size - newRecords.size,
        )
    }

    @Transaction
    suspend fun replaceBetween(
        startMillis: Long,
        endMillis: Long,
        records: List<BillRecordEntity>,
    ) {
        deleteBetween(startMillis, endMillis)
        if (records.isNotEmpty()) {
            insertAll(records)
        }
    }

    @Query(
        """
        SELECT * FROM bill_records
        WHERE occurredAt >= :startMillis AND occurredAt < :endMillis
        ORDER BY occurredAt DESC, id DESC
        """,
    )
    fun observeRecordsForMonth(startMillis: Long, endMillis: Long): Flow<List<BillRecordEntity>>

    @Query(
        """
        SELECT * FROM bill_records
        WHERE occurredAt >= :startMillis AND occurredAt < :endMillis
            AND (:category IS NULL OR category = :category)
        ORDER BY occurredAt DESC, id DESC
        """,
    )
    fun observeRecordsForMonthAndCategory(
        startMillis: Long,
        endMillis: Long,
        category: Int?,
    ): Flow<List<BillRecordEntity>>

    @Query(
        """
        SELECT * FROM bill_records
        WHERE occurredAt >= :startMillis AND occurredAt < :endMillis
        ORDER BY occurredAt ASC, id ASC
        """,
    )
    fun observeRecordsBetween(startMillis: Long, endMillis: Long): Flow<List<BillRecordEntity>>
}

data class ImportRecordsResult(
    val importedCount: Int,
    val skippedDuplicateCount: Int,
)

internal data class BillRecordContentKey(
    val type: BillType,
    val category: Int,
    val amountCents: Long,
    val occurredAt: Long,
    val note: String,
)

internal fun BillRecordEntity.contentKey(): BillRecordContentKey = BillRecordContentKey(
    type = type,
    category = category,
    amountCents = amountCents,
    occurredAt = occurredAt,
    note = note,
)
