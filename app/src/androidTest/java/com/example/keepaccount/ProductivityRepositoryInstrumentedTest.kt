package com.example.keepaccount

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.data.BillRecordEntity
import com.example.keepaccount.data.BillRepository
import com.example.keepaccount.data.BillSearchFilters
import com.example.keepaccount.data.BillType
import com.example.keepaccount.data.CategoryMutationResult
import com.example.keepaccount.data.CategoryRepository
import com.example.keepaccount.data.TemplateMutationResult
import com.example.keepaccount.data.TemplateRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductivityRepositoryInstrumentedTest {
    private lateinit var database: AppDatabase
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var templateRepository: TemplateRepository
    private lateinit var billRepository: BillRepository

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        categoryRepository = CategoryRepository(database)
        templateRepository = TemplateRepository(database)
        billRepository = BillRepository(database.billRecordDao())
        categoryRepository.ensureBuiltIns()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun inactiveCategory_isHiddenFromActiveChoicesButPreservedForHistory() = runBlocking {
        database.billRecordDao().insert(record(category = 8, note = "历史服务"))

        assertTrue(categoryRepository.setActive(8, false) is CategoryMutationResult.Success)

        assertFalse(categoryRepository.getActive().any { it.id == 8 })
        val historicalCategory = categoryRepository.observeAll().first().single { it.id == 8 }
        assertFalse(historicalCategory.isActive)
        assertEquals("服务", historicalCategory.name)
        assertEquals(8, billRepository.getAllRecords().single().category)
    }

    @Test
    fun lastActiveCategory_cannotBeDeactivated() = runBlocking {
        val expenseCategories = categoryRepository.getActive().filter { it.type == BillType.EXPENSE }
        expenseCategories.dropLast(1).forEach { category ->
            assertTrue(categoryRepository.setActive(category.id, false) is CategoryMutationResult.Success)
        }

        val result = categoryRepository.setActive(expenseCategories.last().id, false)

        assertTrue(result is CategoryMutationResult.LastActiveCategory)
        assertEquals(1, categoryRepository.getActive().count { it.type == BillType.EXPENSE })
    }

    @Test
    fun categoryDeletion_blocksReferencesAndDeletesUnusedCustomRows() = runBlocking {
        val unusedId = (categoryRepository.create("未使用", BillType.EXPENSE, 2) as CategoryMutationResult.Success).id
        assertTrue(categoryRepository.delete(unusedId) is CategoryMutationResult.Success)

        val billCategoryId = (categoryRepository.create("账单引用", BillType.EXPENSE, 3) as CategoryMutationResult.Success).id
        database.billRecordDao().insert(record(category = billCategoryId))
        assertTrue(categoryRepository.delete(billCategoryId) is CategoryMutationResult.InUse)

        val templateCategoryId = (categoryRepository.create("模板引用", BillType.INCOME, 4) as CategoryMutationResult.Success).id
        val saved = templateRepository.save(
            name = "工资模板",
            type = BillType.INCOME,
            categoryId = templateCategoryId,
            amountCents = 10_000,
            note = "",
        )
        assertTrue(saved is TemplateMutationResult.Success)
        assertTrue(categoryRepository.delete(templateCategoryId) is CategoryMutationResult.InUse)
    }

    @Test
    fun templateValidation_rejectsInactiveCategory() = runBlocking {
        assertTrue(categoryRepository.setActive(8, false) is CategoryMutationResult.Success)

        val result = templateRepository.save(
            name = "停用分类模板",
            type = BillType.EXPENSE,
            categoryId = 8,
            amountCents = 1_000,
            note = "",
        )

        assertTrue(result is TemplateMutationResult.InvalidCategory)
        assertTrue(templateRepository.getAll().isEmpty())
    }

    @Test
    fun templateSave_preservesSelectedIconOnCreateAndEdit() = runBlocking {
        val saved = templateRepository.save(
            name = "Coffee",
            type = BillType.EXPENSE,
            categoryId = 1,
            amountCents = 2_500,
            note = "",
            iconIndex = 7,
        ) as TemplateMutationResult.Success

        assertEquals(7, templateRepository.getAll().single().iconIndex)

        templateRepository.save(
            id = saved.id,
            name = "Coffee",
            type = BillType.EXPENSE,
            categoryId = 1,
            amountCents = 2_500,
            note = "",
            iconIndex = 15,
        )

        assertEquals(15, templateRepository.getAll().single().iconIndex)
    }

    @Test
    fun search_combinesKeywordTypeCategoryAmountAndDateFilters() = runBlocking {
        database.billRecordDao().insertAll(
            listOf(
                record(type = BillType.EXPENSE, category = 1, amount = 1_500, note = "项目午餐", occurredAt = 1_000),
                record(type = BillType.EXPENSE, category = 2, amount = 2_500, note = "项目交通", occurredAt = 2_000),
                record(type = BillType.INCOME, category = 101, amount = 8_000, note = "项目工资", occurredAt = 3_000),
            ),
        )

        val result = billRepository.search(
            BillSearchFilters(
                keyword = "项目",
                type = BillType.EXPENSE,
                category = 1,
                minAmountCents = 1_000,
                maxAmountCents = 2_000,
                startMillis = 500,
                endMillis = 1_500,
            ),
        )

        assertEquals(1, result.size)
        assertEquals("项目午餐", result.single().note)
    }

    @Test
    fun deduplicatedImport_ignoresGeneratedCreationTimestamp() = runBlocking {
        val existing = record(category = 1, amount = 2_800, note = "重复账单", occurredAt = 8_000, createdAt = 10)
        database.billRecordDao().insert(existing)

        val result = billRepository.importRecords(
            listOf(
                existing.copy(id = 0, createdAt = 999, updatedAt = 999),
                existing.copy(id = 0, occurredAt = 9_000, createdAt = 999, updatedAt = 999),
            ),
        )

        assertEquals(1, result.importedCount)
        assertEquals(1, result.skippedDuplicateCount)
        assertEquals(2, billRepository.getAllRecords().size)
    }

    private fun record(
        type: BillType = BillType.EXPENSE,
        category: Int,
        amount: Long = 1_000,
        note: String = "",
        occurredAt: Long = 1_000,
        createdAt: Long = occurredAt,
    ) = BillRecordEntity(
        type = type,
        category = category,
        amountCents = amount,
        note = note,
        occurredAt = occurredAt,
        createdAt = createdAt,
        updatedAt = createdAt,
    )
}
