package com.example.keepaccount.data

import kotlinx.coroutines.flow.Flow

class BillRepository(
    private val dao: BillRecordDao,
) {
    fun observeRecordsForMonth(
        startMillis: Long,
        endMillis: Long,
        category: Int?,
    ): Flow<List<BillRecordEntity>> =
        dao.observeRecordsForMonthAndCategory(startMillis, endMillis, category)

    fun observeRecordsBetween(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<BillRecordEntity>> =
        dao.observeRecordsBetween(startMillis, endMillis)

    suspend fun getAllRecords(): List<BillRecordEntity> =
        dao.getAllRecords()

    suspend fun getRecordById(id: Long): BillRecordEntity? =
        dao.getById(id)

    suspend fun getRecordsPageForMonth(
        startMillis: Long,
        endMillis: Long,
        category: Int?,
        limit: Int,
        offset: Int,
    ): List<BillRecordEntity> =
        dao.getRecordsPageForMonth(startMillis, endMillis, category, limit, offset)

    suspend fun search(filters: BillSearchFilters): List<BillRecordEntity> =
        dao.search(
            keyword = filters.keyword.trim(),
            type = filters.type,
            category = filters.category,
            minAmount = filters.minAmountCents,
            maxAmount = filters.maxAmountCents,
            startMillis = filters.startMillis,
            endMillis = filters.endMillis,
        )

    suspend fun addRecord(
        type: BillType,
        category: Int,
        amountCents: Long,
        note: String,
        occurredAt: Long,
    ) {
        val now = System.currentTimeMillis()
        dao.insert(
            BillRecordEntity(
                id = 0,
                type = type,
                category = category,
                amountCents = amountCents,
                note = note,
                occurredAt = occurredAt,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun deleteRecord(id: Long) {
        dao.deleteById(id)
    }

    suspend fun deleteAllRecords() {
        dao.deleteAll()
    }

    suspend fun updateRecord(record: BillRecordEntity) {
        dao.update(record)
    }

    suspend fun addRecords(records: List<BillRecordEntity>) {
        dao.insertAll(records)
    }

    suspend fun replaceRecordsBetween(
        startMillis: Long,
        endMillis: Long,
        records: List<BillRecordEntity>,
    ) {
        dao.replaceBetween(startMillis, endMillis, records)
    }

    suspend fun importRecords(records: List<BillRecordEntity>): ImportRecordsResult =
        dao.insertDeduplicated(records)

    suspend fun countRecordsBetween(startMillis: Long, endMillis: Long): Int =
        dao.countBetween(startMillis, endMillis)
}

data class BillSearchFilters(
    val keyword: String = "",
    val type: BillType? = null,
    val category: Int? = null,
    val minAmountCents: Long? = null,
    val maxAmountCents: Long? = null,
    val startMillis: Long? = null,
    val endMillis: Long? = null,
)
