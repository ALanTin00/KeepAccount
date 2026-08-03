package com.example.keepaccount.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun migration5To6_preservesRowsAddsStableIdsAndEnforcesReferences() = runBlocking {
        val databaseName = "migration-5-6-${System.nanoTime()}.db"
        context.deleteDatabase(databaseName)
        createVersion5Database(databaseName)

        val database = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .addMigrations(MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            database.openHelper.writableDatabase

            val categories = database.billCategoryDao().getAll()
            val custom = requireNotNull(database.billCategoryDao().getById(CUSTOM_CATEGORY_ID))
            val record = database.billRecordDao().getAllRecords().single()
            val template = database.billTemplateDao().getAll().single()

            assertEquals("Bath", custom.name)
            assertTrue(custom.syncId.isNotBlank())
            assertEquals(categories.size, categories.map { it.syncId }.toSet().size)
            assertEquals(builtInCategorySyncId(1), database.billCategoryDao().getById(1)?.syncId)
            assertEquals(CUSTOM_CATEGORY_ID, record.category)
            assertEquals(CUSTOM_CATEGORY_ID, template.categoryId)
            assertTrue(record.syncId.isNotBlank())
            assertTrue(template.syncId.isNotBlank())
            assertNotEquals(record.syncId, template.syncId)

            database.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use { cursor ->
                assertEquals(0, cursor.count)
            }
            val invalidInsert = runCatching {
                database.billRecordDao().insert(
                    BillRecordEntity(
                        type = BillType.EXPENSE,
                        category = 999_999,
                        amountCents = 100,
                        note = "invalid category",
                        occurredAt = BASE_TIME,
                        createdAt = BASE_TIME,
                        updatedAt = BASE_TIME,
                    ),
                )
            }.exceptionOrNull()
            assertTrue("Expected foreign key rejection", invalidInsert != null)
        } finally {
            database.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun createVersion5Database(databaseName: String) {
        val database = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)
        try {
            database.execSQL(
                """
                CREATE TABLE bill_categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    type TEXT NOT NULL,
                    iconIndex INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    isActive INTEGER NOT NULL,
                    isBuiltIn INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL("CREATE INDEX index_bill_categories_type_sortOrder ON bill_categories (type, sortOrder)")
            database.execSQL(
                """
                CREATE TABLE bill_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    type TEXT NOT NULL,
                    category INTEGER NOT NULL,
                    amountCents INTEGER NOT NULL,
                    note TEXT NOT NULL,
                    occurredAt INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL(
                """
                CREATE TABLE bill_templates (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    type TEXT NOT NULL,
                    categoryId INTEGER NOT NULL,
                    amountCents INTEGER,
                    note TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    iconIndex INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL("CREATE INDEX index_bill_templates_sortOrder ON bill_templates (sortOrder)")
            database.execSQL(
                "INSERT INTO bill_categories VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(CUSTOM_CATEGORY_ID, "Bath", BillType.EXPENSE.name, 3, 20, 1, 0, BASE_TIME, BASE_TIME),
            )
            database.execSQL(
                "INSERT INTO bill_records VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(1, BillType.EXPENSE.name, CUSTOM_CATEGORY_ID, 2_000, "Bath bill", BASE_TIME, BASE_TIME, BASE_TIME),
            )
            database.execSQL(
                "INSERT INTO bill_templates VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(1, "Bath template", BillType.EXPENSE.name, CUSTOM_CATEGORY_ID, 2_000, "", 0, BASE_TIME, BASE_TIME, 3),
            )
            database.version = 5
        } finally {
            database.close()
        }
    }

    private companion object {
        const val CUSTOM_CATEGORY_ID = 106
        const val BASE_TIME = 1_700_000_000_000L
    }
}
