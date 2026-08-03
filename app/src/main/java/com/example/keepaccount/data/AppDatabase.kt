package com.example.keepaccount.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BillRecordEntity::class, BillCategoryEntity::class, BillTemplateEntity::class],
    version = 6,
    exportSchema = false,
)
@TypeConverters(BillTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun billRecordDao(): BillRecordDao
    abstract fun billCategoryDao(): BillCategoryDao
    abstract fun billTemplateDao(): BillTemplateDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "keep_account.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .addMigrations(MIGRATION_2_3)
                    .addMigrations(MIGRATION_3_4)
                    .addMigrations(MIGRATION_4_5)
                    .addMigrations(MIGRATION_5_6)
                    .addCallback(CATEGORY_SEED_CALLBACK)
                    .build()
                    .also { instance = it }
            }
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bill_records ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE bill_records SET updatedAt = createdAt WHERE updatedAt = 0")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bill_records_new (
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
        db.execSQL(
            """
            INSERT INTO bill_records_new (
                id,
                type,
                category,
                amountCents,
                note,
                occurredAt,
                createdAt,
                updatedAt
            )
            SELECT
                id,
                type,
                CASE category
                    WHEN '餐饮' THEN 1
                    WHEN '交通' THEN 2
                    WHEN '购物' THEN 3
                    WHEN '生活缴费' THEN 4
                    WHEN '医疗' THEN 5
                    WHEN '服饰' THEN 6
                    WHEN '娱乐' THEN 7
                    WHEN '服务' THEN 8
                    WHEN '教育' THEN 9
                    WHEN '运动' THEN 10
                    WHEN '旅行' THEN 11
                    WHEN '宠物' THEN 12
                    WHEN '保险' THEN 13
                    WHEN '公益' THEN 14
                    WHEN '工资' THEN 101
                    WHEN '奖金' THEN 102
                    WHEN '退款' THEN 103
                    WHEN '投资' THEN 104
                    WHEN '其他' THEN 105
                    ELSE 0
                END,
                amountCents,
                note,
                occurredAt,
                createdAt,
                updatedAt
            FROM bill_records
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE bill_records")
        db.execSQL("ALTER TABLE bill_records_new RENAME TO bill_records")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createCategoryAndTemplateTables(db)
        seedDefaultCategoryRows(db, includesSyncId = false)
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE bill_templates ADD COLUMN iconIndex INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        migrateToStableSyncIds(db)
    }
}

private val CATEGORY_SEED_CALLBACK = object : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedDefaultCategoryRows(db, includesSyncId = true)
    }
}

private fun migrateToStableSyncIds(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE bill_records RENAME TO bill_records_v5")
    db.execSQL("ALTER TABLE bill_templates RENAME TO bill_templates_v5")
    db.execSQL("ALTER TABLE bill_categories RENAME TO bill_categories_v5")
    db.execSQL("DROP INDEX IF EXISTS index_bill_categories_type_sortOrder")
    db.execSQL("DROP INDEX IF EXISTS index_bill_templates_sortOrder")

    db.execSQL(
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
            updatedAt INTEGER NOT NULL,
            syncId TEXT NOT NULL
        )
        """.trimIndent(),
    )
    db.execSQL(
        """
        INSERT INTO bill_categories (
            id, name, type, iconIndex, sortOrder, isActive, isBuiltIn, createdAt, updatedAt, syncId
        )
        SELECT
            id, name, type, iconIndex, sortOrder, isActive,
            CASE WHEN id IN ($BUILT_IN_CATEGORY_IDS_SQL) THEN 1 ELSE isBuiltIn END,
            createdAt, updatedAt,
            CASE
                WHEN id IN ($BUILT_IN_CATEGORY_IDS_SQL) THEN 'builtin-category-' || id
                ELSE lower(hex(randomblob(16)))
            END
        FROM bill_categories_v5
        """.trimIndent(),
    )
    db.execSQL("CREATE INDEX index_bill_categories_type_sortOrder ON bill_categories (type, sortOrder)")
    db.execSQL("CREATE UNIQUE INDEX index_bill_categories_syncId ON bill_categories (syncId)")
    seedDefaultCategoryRows(db, includesSyncId = true)

    db.execSQL(
        """
        CREATE TABLE bill_records (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            type TEXT NOT NULL,
            category INTEGER NOT NULL,
            amountCents INTEGER NOT NULL,
            note TEXT NOT NULL,
            occurredAt INTEGER NOT NULL,
            createdAt INTEGER NOT NULL,
            updatedAt INTEGER NOT NULL,
            syncId TEXT NOT NULL,
            FOREIGN KEY(category) REFERENCES bill_categories(id) ON UPDATE CASCADE ON DELETE RESTRICT
        )
        """.trimIndent(),
    )
    db.execSQL(
        """
        INSERT INTO bill_records (
            id, type, category, amountCents, note, occurredAt, createdAt, updatedAt, syncId
        )
        SELECT
            source.id,
            source.type,
            CASE
                WHEN EXISTS (
                    SELECT 1 FROM bill_categories AS category
                    WHERE category.id = source.category
                        AND category.type = CASE WHEN source.type = 'INCOME' THEN 'INCOME' ELSE 'EXPENSE' END
                ) THEN source.category
                WHEN source.type = 'INCOME' THEN 105
                ELSE 1
            END,
            source.amountCents, source.note, source.occurredAt, source.createdAt, source.updatedAt,
            lower(hex(randomblob(16)))
        FROM bill_records_v5 AS source
        """.trimIndent(),
    )
    db.execSQL("CREATE INDEX index_bill_records_category ON bill_records (category)")
    db.execSQL("CREATE UNIQUE INDEX index_bill_records_syncId ON bill_records (syncId)")

    db.execSQL(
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
            iconIndex INTEGER NOT NULL,
            syncId TEXT NOT NULL,
            FOREIGN KEY(categoryId) REFERENCES bill_categories(id) ON UPDATE CASCADE ON DELETE RESTRICT
        )
        """.trimIndent(),
    )
    db.execSQL(
        """
        INSERT INTO bill_templates (
            id, name, type, categoryId, amountCents, note, sortOrder, createdAt, updatedAt, iconIndex, syncId
        )
        SELECT
            source.id, source.name, source.type,
            CASE
                WHEN EXISTS (
                    SELECT 1 FROM bill_categories AS category
                    WHERE category.id = source.categoryId AND category.type = source.type
                ) THEN source.categoryId
                WHEN source.type = 'INCOME' THEN 105
                ELSE 1
            END,
            source.amountCents, source.note, source.sortOrder, source.createdAt, source.updatedAt,
            source.iconIndex, lower(hex(randomblob(16)))
        FROM bill_templates_v5 AS source
        """.trimIndent(),
    )
    db.execSQL("CREATE INDEX index_bill_templates_sortOrder ON bill_templates (sortOrder)")
    db.execSQL("CREATE INDEX index_bill_templates_categoryId ON bill_templates (categoryId)")
    db.execSQL("CREATE UNIQUE INDEX index_bill_templates_syncId ON bill_templates (syncId)")

    db.execSQL("DROP TABLE bill_records_v5")
    db.execSQL("DROP TABLE bill_templates_v5")
    db.execSQL("DROP TABLE bill_categories_v5")
}

private fun createCategoryAndTemplateTables(db: SupportSQLiteDatabase) {
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS bill_categories (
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
    db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_categories_type_sortOrder ON bill_categories (type, sortOrder)")
    db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS bill_templates (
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
    db.execSQL("CREATE INDEX IF NOT EXISTS index_bill_templates_sortOrder ON bill_templates (sortOrder)")
}

private fun seedDefaultCategoryRows(db: SupportSQLiteDatabase, includesSyncId: Boolean) {
    val now = System.currentTimeMillis()
    defaultCategoryEntities(now).forEach { category ->
        if (includesSyncId) {
            db.execSQL(
                """
                INSERT OR IGNORE INTO bill_categories (
                    id, name, type, iconIndex, sortOrder, isActive, isBuiltIn, createdAt, updatedAt, syncId
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    category.id, category.name, category.type.name, category.iconIndex, category.sortOrder,
                    1, 1, category.createdAt, category.updatedAt, category.syncId,
                ),
            )
        } else {
            db.execSQL(
                """
                INSERT OR IGNORE INTO bill_categories (
                    id, name, type, iconIndex, sortOrder, isActive, isBuiltIn, createdAt, updatedAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    category.id, category.name, category.type.name, category.iconIndex, category.sortOrder,
                    1, 1, category.createdAt, category.updatedAt,
                ),
            )
        }
    }
}

private const val BUILT_IN_CATEGORY_IDS_SQL = "1,2,3,4,5,6,7,8,9,10,11,12,13,14,101,102,103,104,105"

class BillTypeConverters {
    @TypeConverter
    fun fromBillType(type: BillType): String = type.name

    @TypeConverter
    fun toBillType(value: String): BillType = BillType.valueOf(value)
}
