package com.example.keepaccount.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReliableBackupServiceInstrumentedTest {
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var externalRoot: File
    private lateinit var backupManager: BillBackupManager
    private lateinit var service: ReliableBackupService

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        externalRoot = File(context.cacheDir, "reliable-backup-${System.nanoTime()}")
        check(externalRoot.mkdirs())
        backupManager = BillBackupManager(context, externalRoot)
        service = ReliableBackupService(context, database, backupManager)
    }

    @After
    fun tearDown() {
        database.close()
        externalRoot.deleteRecursively()
    }

    @Test
    fun version5EmptyRoundTrip_isVerifiedAndRestoresNoBills() = runBlocking {
        val exported = service.export()

        assertEquals(0, exported.recordCount)
        assertEquals(0, exported.categoryCount)
        assertEquals(0, exported.templateCount)
        assertTrue(backupManager.backupFile.readText().contains("\"payloadSha256\""))

        val restored = service.restore()

        assertEquals(0, restored.backupRecordCount)
        assertEquals(0, restored.importedCount)
        assertEquals(0, restored.skippedDuplicateCount)
        assertTrue(restored.integrityVerified)
        assertTrue(database.billRecordDao().getAllRecords().isEmpty())
    }

    @Test
    fun version5RoundTrip_preservesCategoriesTemplatesIconsAndBillFields() = runBlocking {
        val source = seedNormalBackupData()
        val exported = service.export()

        assertEquals(source.records.size, exported.recordCount)
        assertEquals(source.categories.size, exported.categoryCount)
        assertEquals(source.templates.size, exported.templateCount)

        database.billRecordDao().deleteAll()
        database.billTemplateDao().deleteAll()
        val restored = service.restore()

        assertEquals(source.records.size, restored.backupRecordCount)
        assertEquals(source.records.size, restored.importedCount)
        assertEquals(0, restored.skippedDuplicateCount)
        assertTrue(restored.integrityVerified)
        assertEquals(source.records.recordFields(), database.billRecordDao().getAllRecords().recordFields())
        assertEquals(
            source.templates.map { it.copy(id = 0) },
            database.billTemplateDao().getAll().map { it.copy(id = 0) },
        )
        val restoredCategories = database.billCategoryDao().getAll().associateBy { it.id }
        source.categories.forEach { expected -> assertEquals(expected, restoredCategories[expected.id]) }
    }

    @Test
    fun truncatedVersion4_isRejectedWithoutDatabaseChanges() = runBlocking {
        seedNormalBackupData()
        service.export()
        val before = snapshotDatabase()
        val bytes = backupManager.backupFile.readBytes()
        backupManager.backupFile.writeBytes(bytes.copyOf(bytes.size / 2))

        assertBackupFailure { service.restore() }

        assertEquals(before, snapshotDatabase())
    }

    @Test
    fun changedAmountWithOriginalChecksum_isRejectedWithoutDatabaseChanges() = runBlocking {
        seedNormalBackupData()
        service.export()
        val before = snapshotDatabase()
        val original = backupManager.backupFile.readText()
        val tampered = original.replaceFirst("\"amountCents\":1234", "\"amountCents\":1235")
        assertNotEquals(original, tampered)
        backupManager.backupFile.writeText(tampered)

        assertBackupFailure { service.restore() }

        assertEquals(before, snapshotDatabase())
    }

    @Test
    fun changedDeclaredCount_isRejectedWithoutDatabaseChanges() = runBlocking {
        seedNormalBackupData()
        service.export()
        val before = snapshotDatabase()
        val original = backupManager.backupFile.readText()
        val tampered = original.replaceFirst("\"records\":2", "\"records\":3")
        assertNotEquals(original, tampered)
        backupManager.backupFile.writeText(tampered)

        assertBackupFailure { service.restore() }

        assertEquals(before, snapshotDatabase())
    }

    @Test
    fun version1AndVersion2RemainImportCompatible() = runBlocking {
        val version1Record = backupRecord(id = 7, amountCents = 701, note = "version-1")
        writeFormalBackup(
            BillBackupFile(
                version = 1,
                exportedAt = BASE_TIME,
                records = listOf(version1Record),
            ).toJson().toString(),
        )

        val version1Result = service.restore()

        assertEquals(1, version1Result.importedCount)
        assertFalse(version1Result.integrityVerified)
        assertEquals("version-1", database.billRecordDao().getAllRecords().single().note)

        database.billRecordDao().deleteAll()
        database.billTemplateDao().deleteAll()
        val categories = defaultCategoryEntities(BASE_TIME).map { it.toBackupCategory() }
        val template = BillBackupTemplate(
            id = 9,
            name = "version-2-template",
            type = BillType.EXPENSE,
            categoryId = 1,
            amountCents = 902,
            note = "legacy",
            sortOrder = 0,
            createdAt = BASE_TIME,
            updatedAt = BASE_TIME,
        )
        writeFormalBackup(
            BillBackupFile(
                version = 2,
                exportedAt = BASE_TIME,
                records = listOf(backupRecord(id = 8, amountCents = 802, note = "version-2")),
                categories = categories,
                templates = listOf(template),
            ).toJson().toString(),
        )

        val version2Result = service.restore()

        assertEquals(1, version2Result.importedCount)
        assertFalse(version2Result.integrityVerified)
        assertEquals("version-2", database.billRecordDao().getAllRecords().single().note)
        assertEquals("version-2-template", database.billTemplateDao().getAll().single().name)
    }

    @Test
    fun failureBeforePublish_keepsPreviousFormalBackup() = runBlocking {
        database.billCategoryDao().insertAll(defaultCategoryEntities(BASE_TIME))
        database.billRecordDao().insert(backupRecord(id = 0, amountCents = 111, note = "old").toEntity())
        service.export()
        val oldFormal = backupManager.backupFile.readBytes()

        database.billRecordDao().deleteAll()
        database.billRecordDao().insert(backupRecord(id = 0, amountCents = 222, note = "new").toEntity())
        service.export()
        val currentFormal = backupManager.backupFile.readBytes()
        val previous = File(backupManager.backupDirectory, "${BillBackupManager.BACKUP_FILE_NAME}.previous")
        assertArrayEquals(oldFormal, previous.readBytes())

        database.billRecordDao().deleteAll()
        database.billRecordDao().insert(backupRecord(id = 0, amountCents = 333, note = "newest").toEntity())
        val failingService = ReliableBackupService(context, database, backupManager) { stage ->
            if (stage == ReliableBackupStage.BEFORE_PUBLISH) error("injected publish failure")
        }

        assertBackupFailure { failingService.export() }

        assertArrayEquals(currentFormal, backupManager.backupFile.readBytes())
        assertArrayEquals(oldFormal, previous.readBytes())
        assertFalse(File(backupManager.backupDirectory, "${BillBackupManager.BACKUP_FILE_NAME}.tmp").exists())
    }

    @Test
    fun failureAfterReferenceRestore_rollsBackEveryTable() = runBlocking {
        seedNormalBackupData()
        database.billCategoryDao().upsertAll(
            listOf(
                BillCategoryEntity(
                    id = 500,
                    name = "backup-only",
                    type = BillType.EXPENSE,
                    iconIndex = 2,
                    sortOrder = 50,
                    createdAt = BASE_TIME,
                    updatedAt = BASE_TIME,
                ),
            ),
        )
        service.export()

        database.billRecordDao().deleteAll()
        database.billRecordDao().insert(backupRecord(id = 0, amountCents = 999, note = "local-only").toEntity())
        database.billTemplateDao().deleteAll()
        database.billCategoryDao().upsertAll(
            listOf(
                BillCategoryEntity(
                    id = 500,
                    name = "local-before-restore",
                    type = BillType.EXPENSE,
                    iconIndex = 4,
                    sortOrder = 51,
                    createdAt = BASE_TIME + 1,
                    updatedAt = BASE_TIME + 1,
                ),
            ),
        )
        val before = snapshotDatabase()
        val failingService = ReliableBackupService(context, database, backupManager) { stage ->
            if (stage == ReliableBackupStage.AFTER_REFERENCE_RESTORE) error("injected restore failure")
        }

        assertBackupFailure { failingService.restore() }

        assertEquals(before, snapshotDatabase())
    }

    @Test
    fun twentyThousandBills_arePagedRestoredExactlyAndDeduplicated() = runBlocking {
        database.billCategoryDao().insertAll(defaultCategoryEntities(BASE_TIME))
        val expected = (0 until LARGE_RECORD_COUNT).map { index ->
            val income = index % 5 == 0
            BillRecordEntity(
                type = if (income) BillType.INCOME else BillType.EXPENSE,
                category = if (income) 101 else (index % 14) + 1,
                amountCents = index + 1L,
                note = "批量-$index",
                occurredAt = BASE_TIME + index,
                createdAt = BASE_TIME + LARGE_RECORD_COUNT + index,
                updatedAt = BASE_TIME + LARGE_RECORD_COUNT * 2L + index,
            )
        }
        database.billRecordDao().insertAll(expected)

        val exported = service.export()
        assertEquals(LARGE_RECORD_COUNT, exported.recordCount)

        database.billRecordDao().deleteAll()
        val firstRestore = service.restore()
        val restored = database.billRecordDao().getAllRecords()

        assertEquals(LARGE_RECORD_COUNT, firstRestore.importedCount)
        assertEquals(0, firstRestore.skippedDuplicateCount)
        assertEquals(expected.recordFields(), restored.recordFields())

        val secondRestore = service.restore()

        assertEquals(0, secondRestore.importedCount)
        assertEquals(LARGE_RECORD_COUNT, secondRestore.skippedDuplicateCount)
        assertEquals(LARGE_RECORD_COUNT, database.billRecordDao().countAllRecords())
    }

    @Test
    fun version5Import_remapsCollidingIdsWithoutChangingLocalReferences() = runBlocking {
        val sourceDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            sourceDatabase.billCategoryDao().insertAll(defaultCategoryEntities(BASE_TIME))
            sourceDatabase.billCategoryDao().insert(
                BillCategoryEntity(
                    id = COLLIDING_CATEGORY_ID,
                    name = "Bath",
                    type = BillType.EXPENSE,
                    iconIndex = 3,
                    sortOrder = 20,
                    createdAt = BASE_TIME,
                    updatedAt = BASE_TIME,
                    syncId = SOURCE_CATEGORY_SYNC_ID,
                ),
            )
            sourceDatabase.billTemplateDao().insert(
                BillTemplateEntity(
                    id = COLLIDING_TEMPLATE_ID,
                    name = "Bath template",
                    type = BillType.EXPENSE,
                    categoryId = COLLIDING_CATEGORY_ID,
                    amountCents = 2_000,
                    note = "source",
                    sortOrder = 0,
                    createdAt = BASE_TIME,
                    updatedAt = BASE_TIME,
                    syncId = SOURCE_TEMPLATE_SYNC_ID,
                ),
            )
            sourceDatabase.billRecordDao().insert(
                BillRecordEntity(
                    type = BillType.EXPENSE,
                    category = COLLIDING_CATEGORY_ID,
                    amountCents = 2_000,
                    note = "source bill",
                    occurredAt = BASE_TIME,
                    createdAt = BASE_TIME,
                    updatedAt = BASE_TIME,
                    syncId = SOURCE_RECORD_SYNC_ID,
                ),
            )
            ReliableBackupService(context, sourceDatabase, backupManager).export()
        } finally {
            sourceDatabase.close()
        }

        database.billCategoryDao().insertAll(defaultCategoryEntities(BASE_TIME + 1))
        database.billCategoryDao().insert(
            BillCategoryEntity(
                id = COLLIDING_CATEGORY_ID,
                name = "Car wash",
                type = BillType.EXPENSE,
                iconIndex = 4,
                sortOrder = 21,
                createdAt = BASE_TIME + 1,
                updatedAt = BASE_TIME + 1,
                syncId = LOCAL_CATEGORY_SYNC_ID,
            ),
        )
        database.billTemplateDao().insert(
            BillTemplateEntity(
                id = COLLIDING_TEMPLATE_ID,
                name = "Local template",
                type = BillType.EXPENSE,
                categoryId = COLLIDING_CATEGORY_ID,
                amountCents = 3_000,
                note = "local",
                sortOrder = 0,
                createdAt = BASE_TIME + 1,
                updatedAt = BASE_TIME + 1,
                syncId = LOCAL_TEMPLATE_SYNC_ID,
            ),
        )
        database.billRecordDao().insert(
            BillRecordEntity(
                type = BillType.EXPENSE,
                category = COLLIDING_CATEGORY_ID,
                amountCents = 3_000,
                note = "local bill",
                occurredAt = BASE_TIME + 1,
                createdAt = BASE_TIME + 1,
                updatedAt = BASE_TIME + 1,
                syncId = LOCAL_RECORD_SYNC_ID,
            ),
        )

        val result = service.restore()

        assertEquals(1, result.importedCount)
        assertEquals("Car wash", database.billCategoryDao().getById(COLLIDING_CATEGORY_ID)?.name)
        val importedCategory = requireNotNull(database.billCategoryDao().getBySyncId(SOURCE_CATEGORY_SYNC_ID))
        assertNotEquals(COLLIDING_CATEGORY_ID, importedCategory.id)
        val records = database.billRecordDao().getAllRecords().associateBy { it.syncId }
        assertEquals(COLLIDING_CATEGORY_ID, records.getValue(LOCAL_RECORD_SYNC_ID).category)
        assertEquals(importedCategory.id, records.getValue(SOURCE_RECORD_SYNC_ID).category)
        assertEquals("Local template", database.billTemplateDao().getById(COLLIDING_TEMPLATE_ID)?.name)
        val importedTemplate = requireNotNull(database.billTemplateDao().getBySyncId(SOURCE_TEMPLATE_SYNC_ID))
        assertNotEquals(COLLIDING_TEMPLATE_ID, importedTemplate.id)
        assertEquals(importedCategory.id, importedTemplate.categoryId)
    }

    @Test
    fun version5Import_preservesIdenticalBillsWithDifferentStableIds() = runBlocking {
        val sourceDatabase = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            sourceDatabase.billCategoryDao().insertAll(defaultCategoryEntities(BASE_TIME))
            val first = BillRecordEntity(
                type = BillType.EXPENSE,
                category = 1,
                amountCents = 1_888,
                note = "same content",
                occurredAt = BASE_TIME,
                createdAt = BASE_TIME,
                updatedAt = BASE_TIME,
                syncId = "record-identical-1",
            )
            sourceDatabase.billRecordDao().insertAll(
                listOf(first, first.copy(id = 0, syncId = "record-identical-2")),
            )
            ReliableBackupService(context, sourceDatabase, backupManager).export()
        } finally {
            sourceDatabase.close()
        }
        database.billCategoryDao().insertAll(defaultCategoryEntities(BASE_TIME + 1))

        val firstRestore = service.restore()
        val secondRestore = service.restore()

        assertEquals(2, firstRestore.importedCount)
        assertEquals(0, firstRestore.skippedDuplicateCount)
        assertEquals(0, secondRestore.importedCount)
        assertEquals(2, secondRestore.skippedDuplicateCount)
        assertEquals(2, database.billRecordDao().countAllRecords())
    }

    private suspend fun seedNormalBackupData(): DatabaseSnapshot {
        val categories = defaultCategoryEntities(BASE_TIME) + BillCategoryEntity(
            id = 200,
            name = "自定义",
            type = BillType.EXPENSE,
            iconIndex = 3,
            sortOrder = 20,
            createdAt = BASE_TIME,
            updatedAt = BASE_TIME,
        )
        val templates = listOf(
            BillTemplateEntity(
                id = 1,
                name = "早餐模板",
                type = BillType.EXPENSE,
                categoryId = 1,
                amountCents = 1_234,
                note = "少糖",
                sortOrder = 0,
                createdAt = BASE_TIME + 1,
                updatedAt = BASE_TIME + 2,
                iconIndex = 9,
            ),
        )
        val records = listOf(
            backupRecord(id = 0, amountCents = 1_234, note = "早餐").toEntity(),
            backupRecord(
                id = 0,
                amountCents = 5_678,
                note = "自定义分类账单",
                category = 200,
                occurredAt = BASE_TIME + 10,
            ).toEntity(),
        )
        database.billCategoryDao().insertAll(categories)
        database.billTemplateDao().insertAll(templates)
        database.billRecordDao().insertAll(records)
        return DatabaseSnapshot(
            records = database.billRecordDao().getAllRecords(),
            categories = database.billCategoryDao().getAll(),
            templates = database.billTemplateDao().getAll(),
        )
    }

    private suspend fun snapshotDatabase(): DatabaseSnapshot = DatabaseSnapshot(
        records = database.billRecordDao().getAllRecords(),
        categories = database.billCategoryDao().getAll(),
        templates = database.billTemplateDao().getAll(),
    )

    private fun writeFormalBackup(content: String) {
        check(backupManager.backupDirectory.exists() || backupManager.backupDirectory.mkdirs())
        backupManager.backupFile.writeText(content)
    }

    private suspend fun assertBackupFailure(block: suspend () -> Unit) {
        val failure = runCatching { block() }.exceptionOrNull()
        assertTrue("Expected BackupException but was $failure", failure is BackupException)
    }

    private fun backupRecord(
        id: Long,
        amountCents: Long,
        note: String,
        category: Int = 1,
        occurredAt: Long = BASE_TIME,
    ): BillBackupRecord = BillBackupRecord(
        id = id,
        type = BillType.EXPENSE,
        category = category,
        amountCents = amountCents,
        note = note,
        occurredAt = occurredAt,
        createdAt = occurredAt,
        updatedAt = occurredAt,
    )

    private fun List<BillRecordEntity>.recordFields(): List<RecordFields> =
        map { record ->
            RecordFields(
                type = record.type,
                category = record.category,
                amountCents = record.amountCents,
                note = record.note,
                occurredAt = record.occurredAt,
                createdAt = record.createdAt,
                updatedAt = record.updatedAt,
                syncId = record.syncId,
            )
        }.sortedWith(compareBy<RecordFields> { it.occurredAt }.thenBy { it.amountCents })

    private data class DatabaseSnapshot(
        val records: List<BillRecordEntity>,
        val categories: List<BillCategoryEntity>,
        val templates: List<BillTemplateEntity>,
    )

    private data class RecordFields(
        val type: BillType,
        val category: Int,
        val amountCents: Long,
        val note: String,
        val occurredAt: Long,
        val createdAt: Long,
        val updatedAt: Long,
        val syncId: String,
    )

    private companion object {
        const val BASE_TIME = 1_700_000_000_000L
        const val LARGE_RECORD_COUNT = 20_000
        const val COLLIDING_CATEGORY_ID = 200
        const val COLLIDING_TEMPLATE_ID = 1L
        const val SOURCE_CATEGORY_SYNC_ID = "source-category-bath"
        const val LOCAL_CATEGORY_SYNC_ID = "local-category-car-wash"
        const val SOURCE_TEMPLATE_SYNC_ID = "source-template-bath"
        const val LOCAL_TEMPLATE_SYNC_ID = "local-template"
        const val SOURCE_RECORD_SYNC_ID = "source-record-bath"
        const val LOCAL_RECORD_SYNC_ID = "local-record-car-wash"
    }
}
