package com.example.keepaccount.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CategoryRepository(private val database: AppDatabase) {
    private val categoryDao = database.billCategoryDao()
    private val recordDao = database.billRecordDao()
    private val templateDao = database.billTemplateDao()

    fun observeAll(): Flow<List<BillCategory>> = categoryDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    fun observeActive(): Flow<List<BillCategory>> = categoryDao.observeActive().map { rows -> rows.map { it.toDomain() } }

    suspend fun getAllEntities(): List<BillCategoryEntity> = categoryDao.getAll()

    suspend fun getActive(): List<BillCategory> = categoryDao.getActive().map { it.toDomain() }

    suspend fun ensureBuiltIns() = categoryDao.insertAll(defaultCategoryEntities())

    suspend fun restore(entities: List<BillCategoryEntity>) = database.withTransaction {
        val valid = entities.filter { it.id > 0 && it.name.isNotBlank() }.map {
            it.copy(iconIndex = it.iconIndex.coerceIn(0, 18))
        }
        if (valid.isNotEmpty()) categoryDao.upsertAll(valid)
        categoryDao.insertAll(defaultCategoryEntities())
    }

    suspend fun create(name: String, type: BillType, iconIndex: Int): CategoryMutationResult =
        database.withTransaction {
            val normalized = name.trim()
            if (normalized.isEmpty()) return@withTransaction CategoryMutationResult.InvalidName
            if (categoryDao.countActiveByName(type, normalized) > 0) {
                return@withTransaction CategoryMutationResult.DuplicateName
            }
            val sameType = categoryDao.getAll().filter { it.type == type }
            val now = System.currentTimeMillis()
            val id = categoryDao.insert(
                BillCategoryEntity(
                    name = normalized,
                    type = type,
                    iconIndex = iconIndex.coerceIn(0, DefaultCategories.all.lastIndex),
                    sortOrder = (sameType.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            CategoryMutationResult.Success(id.toInt())
        }

    suspend fun rename(id: Int, name: String): CategoryMutationResult = database.withTransaction {
        val current = categoryDao.getById(id) ?: return@withTransaction CategoryMutationResult.NotFound
        val normalized = name.trim()
        if (normalized.isEmpty()) return@withTransaction CategoryMutationResult.InvalidName
        if (categoryDao.countActiveByName(current.type, normalized, id) > 0) {
            return@withTransaction CategoryMutationResult.DuplicateName
        }
        categoryDao.update(current.copy(name = normalized, updatedAt = System.currentTimeMillis()))
        CategoryMutationResult.Success(id)
    }

    suspend fun setIcon(id: Int, iconIndex: Int): CategoryMutationResult {
        val current = categoryDao.getById(id) ?: return CategoryMutationResult.NotFound
        categoryDao.update(current.copy(iconIndex = iconIndex.coerceIn(0, 18), updatedAt = System.currentTimeMillis()))
        return CategoryMutationResult.Success(id)
    }

    suspend fun setActive(id: Int, active: Boolean): CategoryMutationResult = database.withTransaction {
        val current = categoryDao.getById(id) ?: return@withTransaction CategoryMutationResult.NotFound
        if (!active && current.isActive && categoryDao.countActive(current.type) <= 1) {
            return@withTransaction CategoryMutationResult.LastActiveCategory
        }
        if (active && categoryDao.countActiveByName(current.type, current.name, current.id) > 0) {
            return@withTransaction CategoryMutationResult.DuplicateName
        }
        categoryDao.update(current.copy(isActive = active, updatedAt = System.currentTimeMillis()))
        CategoryMutationResult.Success(id)
    }

    suspend fun reorder(type: BillType, orderedIds: List<Int>) = database.withTransaction {
        val validIds = categoryDao.getAll().filter { it.type == type }.map { it.id }.toSet()
        val now = System.currentTimeMillis()
        orderedIds.filter { it in validIds }.distinct().forEachIndexed { index, id ->
            categoryDao.updateSortOrder(id, index, now)
        }
    }

    suspend fun delete(id: Int): CategoryMutationResult = database.withTransaction {
        val current = categoryDao.getById(id) ?: return@withTransaction CategoryMutationResult.NotFound
        if (current.isBuiltIn) return@withTransaction CategoryMutationResult.BuiltInCategory
        if (recordDao.countByCategory(id) > 0 || templateDao.countByCategory(id) > 0) {
            return@withTransaction CategoryMutationResult.InUse
        }
        if (current.isActive && categoryDao.countActive(current.type) <= 1) {
            return@withTransaction CategoryMutationResult.LastActiveCategory
        }
        categoryDao.deleteById(id)
        CategoryMutationResult.Success(id)
    }
}

class TemplateRepository(private val database: AppDatabase) {
    private val templateDao = database.billTemplateDao()
    private val categoryDao = database.billCategoryDao()

    fun observeAll(): Flow<List<BillTemplateEntity>> = templateDao.observeAll()

    suspend fun getAll(): List<BillTemplateEntity> = templateDao.getAll()

    suspend fun restore(entities: List<BillTemplateEntity>) = database.withTransaction {
        val categories = categoryDao.getAll()
        val activeByType = categories.filter { it.isActive }.groupBy { it.type }
        val categoryIds = categories.map { it.id }.toSet()
        val valid = entities.filter { it.id > 0 && it.name.isNotBlank() }.mapNotNull { template ->
            val categoryId = template.categoryId.takeIf { it in categoryIds }
                ?: activeByType[template.type]?.firstOrNull()?.id
                ?: return@mapNotNull null
            template.copy(categoryId = categoryId, amountCents = template.amountCents?.takeIf { it > 0 })
        }
        if (valid.isNotEmpty()) templateDao.insertAll(valid)
    }

    suspend fun save(
        id: Long = 0,
        name: String,
        type: BillType,
        categoryId: Int,
        amountCents: Long?,
        note: String,
        iconIndex: Int = 0,
    ): TemplateMutationResult = database.withTransaction {
        val normalized = name.trim()
        if (normalized.isEmpty()) return@withTransaction TemplateMutationResult.InvalidName
        val category = categoryDao.getById(categoryId)
            ?: return@withTransaction TemplateMutationResult.InvalidCategory
        if (!category.isActive || category.type != type) {
            return@withTransaction TemplateMutationResult.InvalidCategory
        }
        if (amountCents != null && amountCents <= 0) {
            return@withTransaction TemplateMutationResult.InvalidAmount
        }
        val now = System.currentTimeMillis()
        val existing = id.takeIf { it > 0 }?.let { templateDao.getById(it) }
        val savedId = if (existing == null) {
            templateDao.insert(
                BillTemplateEntity(
                    name = normalized,
                    type = type,
                    categoryId = categoryId,
                    amountCents = amountCents,
                    note = note.trim().take(100),
                    sortOrder = templateDao.nextSortOrder(),
                    createdAt = now,
                    updatedAt = now,
                    iconIndex = iconIndex.coerceIn(0, 18),
                ),
            )
        } else {
            templateDao.update(
                existing.copy(
                    name = normalized,
                    type = type,
                    categoryId = categoryId,
                    amountCents = amountCents,
                    note = note.trim().take(100),
                    updatedAt = now,
                    iconIndex = iconIndex.coerceIn(0, 18),
                ),
            )
            existing.id
        }
        TemplateMutationResult.Success(savedId)
    }

    suspend fun delete(id: Long) = templateDao.deleteById(id)

    suspend fun reorder(ids: List<Long>) = database.withTransaction {
        val now = System.currentTimeMillis()
        ids.distinct().forEachIndexed { index, id -> templateDao.updateSortOrder(id, index, now) }
    }
}

sealed interface CategoryMutationResult {
    data class Success(val id: Int) : CategoryMutationResult
    data object InvalidName : CategoryMutationResult
    data object DuplicateName : CategoryMutationResult
    data object LastActiveCategory : CategoryMutationResult
    data object InUse : CategoryMutationResult
    data object BuiltInCategory : CategoryMutationResult
    data object NotFound : CategoryMutationResult
}

sealed interface TemplateMutationResult {
    data class Success(val id: Long) : TemplateMutationResult
    data object InvalidName : TemplateMutationResult
    data object InvalidCategory : TemplateMutationResult
    data object InvalidAmount : TemplateMutationResult
}

internal fun defaultCategoryEntities(timestamp: Long = System.currentTimeMillis()): List<BillCategoryEntity> =
    DefaultCategories.all.map { category ->
        val sortOrder = if (category.type == BillType.INCOME) category.id - 101 else category.id - 1
        BillCategoryEntity(
            id = category.id,
            name = category.name,
            type = category.type,
            iconIndex = category.iconIndex,
            sortOrder = sortOrder,
            isActive = true,
            isBuiltIn = true,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
    }
