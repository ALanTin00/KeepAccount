package com.example.keepaccount

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.data.MIGRATION_1_2
import com.example.keepaccount.data.MIGRATION_2_3
import com.example.keepaccount.data.MIGRATION_3_4
import com.example.keepaccount.data.MIGRATION_4_5
import com.example.keepaccount.data.MIGRATION_5_6
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DATABASE)
    }

    @Test
    fun migrationFromOneToSix_preservesRecordsAndSeedsCategories() {
        context.deleteDatabase(TEST_DATABASE)
        createVersionOneDatabase()

        val database = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DATABASE)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()

        database.openHelper.writableDatabase.query(
            "SELECT category, amountCents, createdAt, updatedAt FROM bill_records ORDER BY id ASC",
        ).use { cursor ->
            assertEquals(2, cursor.count)
            cursor.moveToFirst()
            assertEquals(1, cursor.getInt(0))
            assertEquals(1_200L, cursor.getLong(1))
            assertEquals(1_000L, cursor.getLong(2))
            assertEquals(1_000L, cursor.getLong(3))

            cursor.moveToNext()
            assertEquals(1, cursor.getInt(0))
            assertEquals(2_300L, cursor.getLong(1))
            assertEquals(2_000L, cursor.getLong(2))
            assertEquals(2_000L, cursor.getLong(3))
        }

        database.openHelper.writableDatabase.query("SELECT COUNT(*) FROM bill_categories").use { cursor ->
            cursor.moveToFirst()
            assertEquals(19, cursor.getInt(0))
        }

        database.close()
    }

    @Test
    fun migrationFromThreeToSix_preservesHistoricalCategoryAndSeedsMatchingRow() {
        context.deleteDatabase(TEST_DATABASE)
        createVersionThreeDatabase()

        val database = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DATABASE)
            .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()

        database.openHelper.writableDatabase.query(
            "SELECT category, note FROM bill_records WHERE id = 1",
        ).use { cursor ->
            cursor.moveToFirst()
            assertEquals(8, cursor.getInt(0))
            assertEquals("历史服务", cursor.getString(1))
        }
        database.openHelper.writableDatabase.query(
            "SELECT name, iconIndex, isActive, isBuiltIn FROM bill_categories WHERE id = 8",
        ).use { cursor ->
            cursor.moveToFirst()
            assertEquals("服务", cursor.getString(0))
            assertEquals(7, cursor.getInt(1))
            assertEquals(1, cursor.getInt(2))
            assertEquals(1, cursor.getInt(3))
        }

        database.close()
    }

    @Test
    fun migrationFromFourToSix_preservesTemplatesAndAddsStableIdentity() {
        context.deleteDatabase(TEST_DATABASE)
        createVersionFourDatabase()

        val database = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DATABASE)
            .addMigrations(MIGRATION_4_5, MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()

        val template = runBlocking { database.billTemplateDao().getAll().single() }
        assertEquals("Legacy template", template.name)
        assertEquals(0, template.iconIndex)

        database.close()
    }

    private fun createVersionOneDatabase() {
        val databaseFile = context.getDatabasePath(TEST_DATABASE)
        databaseFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { database ->
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS bill_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    type TEXT NOT NULL,
                    category TEXT NOT NULL,
                    amountCents INTEGER NOT NULL,
                    note TEXT NOT NULL,
                    occurredAt INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO bill_records (
                    id,
                    type,
                    category,
                    amountCents,
                    note,
                    occurredAt,
                    createdAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?), (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    1, "EXPENSE", "餐饮", 1_200, "午餐", 1_000, 1_000,
                    2, "EXPENSE", "自定义旧分类", 2_300, "旧数据", 2_000, 2_000,
                ),
            )
            database.version = 1
        }
    }

    private fun createVersionThreeDatabase() {
        val databaseFile = context.getDatabasePath(TEST_DATABASE)
        databaseFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { database ->
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS bill_records (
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
                INSERT INTO bill_records (
                    id, type, category, amountCents, note, occurredAt, createdAt, updatedAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(1, "EXPENSE", 8, 3_500, "历史服务", 3_000, 3_000, 3_000),
            )
            database.version = 3
        }
    }

    private fun createVersionFourDatabase() {
        createVersionThreeDatabase()
        val databaseFile = context.getDatabasePath(TEST_DATABASE)
        SQLiteDatabase.openDatabase(databaseFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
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
                CREATE TABLE bill_templates (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    type TEXT NOT NULL,
                    categoryId INTEGER NOT NULL,
                    amountCents INTEGER,
                    note TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL("CREATE INDEX index_bill_templates_sortOrder ON bill_templates (sortOrder)")
            database.execSQL(
                """
                INSERT INTO bill_templates (
                    id, name, type, categoryId, amountCents, note, sortOrder, createdAt, updatedAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(1, "Legacy template", "EXPENSE", 1, 1_200, "", 0, 1_000, 1_000),
            )
            database.version = 4
        }
    }

    private companion object {
        const val TEST_DATABASE = "migration-test.db"
    }
}
