package com.example.keepaccount.data

import android.content.Context
import android.system.Os
import android.system.OsConstants
import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import androidx.room.withTransaction
import com.example.keepaccount.AppLocaleManager
import com.example.keepaccount.R
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class VerifiedBackupExportResult(
    val filePath: String,
    val directoryPath: String,
    val recordCount: Int,
    val categoryCount: Int,
    val templateCount: Int,
)

data class VerifiedBackupRestoreResult(
    val backupRecordCount: Int,
    val importedCount: Int,
    val skippedDuplicateCount: Int,
    val categoryCount: Int,
    val templateCount: Int,
    val integrityVerified: Boolean,
)

internal enum class ReliableBackupStage {
    BEFORE_PUBLISH,
    AFTER_REFERENCE_RESTORE,
}

class ReliableBackupService internal constructor(
    context: Context,
    private val database: AppDatabase,
    private val backupManager: BillBackupManager = BillBackupManager(context),
    private val operationHook: (ReliableBackupStage) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val recordDao = database.billRecordDao()
    private val categoryDao = database.billCategoryDao()
    private val templateDao = database.billTemplateDao()

    suspend fun export(): VerifiedBackupExportResult = withContext(Dispatchers.IO) {
        val directory = backupManager.backupDirectory
        if (!directory.exists() && !directory.mkdirs()) {
            throw BackupException(localized(R.string.backup_directory_create_failed, directory.absolutePath))
        }
        val temporary = File(directory, "${BillBackupManager.BACKUP_FILE_NAME}.tmp")
        val previousTemporary = File(directory, "${BillBackupManager.BACKUP_FILE_NAME}.previous.tmp")
        val previous = File(directory, "${BillBackupManager.BACKUP_FILE_NAME}.previous")
        temporary.delete()
        previousTemporary.delete()

        try {
            val expected = database.withTransaction { writeVerified(temporary) }
            val verified = validateFile(temporary)
            if (verified.version != BACKUP_VERSION || verified.counts != expected) {
                throw BackupException(localized(R.string.backup_count_mismatch))
            }

            operationHook(ReliableBackupStage.BEFORE_PUBLISH)
            val formal = backupManager.backupFile
            if (formal.exists() && runCatching { validateFile(formal) }.isSuccess) {
                copyAndSync(formal, previousTemporary)
                atomicRename(previousTemporary, previous)
            }
            atomicRename(temporary, formal)
            syncDirectory(directory)

            VerifiedBackupExportResult(
                filePath = backupManager.backupFileLabel,
                directoryPath = backupManager.backupDirectoryLabel,
                recordCount = verified.counts.records,
                categoryCount = verified.counts.categories,
                templateCount = verified.counts.templates,
            )
        } catch (error: Throwable) {
            temporary.delete()
            previousTemporary.delete()
            if (error is BackupException) throw error
            throw BackupException(
                localized(
                    R.string.backup_atomic_write_failed,
                    error.localizedMessage ?: localized(R.string.common_unknown_error),
                ),
            )
        }
    }

    suspend fun restore(): VerifiedBackupRestoreResult = withContext(Dispatchers.IO) {
        val formal = backupManager.backupFile
        if (!formal.exists()) {
            throw BackupException(localized(R.string.backup_file_missing_app_specific, backupManager.backupFileLabel))
        }
        val snapshot = File.createTempFile("keep_account_restore_", ".json", appContext.cacheDir)
        try {
            copyAndSync(formal, snapshot)
            val validation = validateFile(snapshot)
            val result = try {
                when (validation.version) {
                    in MIN_VERIFIED_BACKUP_VERSION..BACKUP_VERSION -> restoreVerified(snapshot, validation)
                    1, 2 -> restoreLegacy(snapshot, validation)
                    else -> throw BackupException(localized(R.string.backup_file_version_too_high))
                }
            } catch (error: Throwable) {
                if (error is BackupException) throw error
                throw BackupException(
                    localized(
                        R.string.backup_restore_rolled_back,
                        error.localizedMessage ?: localized(R.string.common_unknown_error),
                    ),
                )
            }
            if (result.importedCount + result.skippedDuplicateCount != result.backupRecordCount) {
                throw BackupException(localized(R.string.backup_restore_count_check_failed))
            }
            result
        } finally {
            snapshot.delete()
        }
    }

    private suspend fun writeVerified(file: File): BackupCounts {
        val categories = categoryDao.getAll()
        val templates = templateDao.getAll()
        val counts = BackupCounts(
            records = recordDao.countAllRecords(),
            categories = categories.size,
            templates = templates.size,
        )
        counts.validate()
        val exportedAt = System.currentTimeMillis().coerceAtLeast(1L)
        val digest = CanonicalBackupDigest(BACKUP_VERSION).apply { begin(exportedAt, counts) }

        val output = FileOutputStream(file)
        val buffered = BufferedOutputStream(output, FILE_BUFFER_SIZE)
        val writer = JsonWriter(OutputStreamWriter(buffered, StandardCharsets.UTF_8))
        try {
            writer.beginObject()
            writer.name(FIELD_VERSION).value(BACKUP_VERSION.toLong())
            writer.name(FIELD_EXPORTED_AT).value(exportedAt)
            writer.name(FIELD_COUNTS)
            writeCounts(writer, counts)

            writer.name(FIELD_CATEGORIES).beginArray()
            categories.forEach { category ->
                writeCategory(writer, category.toBackupCategory())
                digest.category(category.toBackupCategory())
            }
            writer.endArray()

            writer.name(FIELD_TEMPLATES).beginArray()
            templates.forEach { template ->
                writeTemplate(writer, template.toBackupTemplate())
                digest.template(template.toBackupTemplate())
            }
            writer.endArray()

            writer.name(FIELD_RECORDS).beginArray()
            var offset = 0
            var processed = 0
            while (true) {
                val page = recordDao.getAllRecordsPage(EXPORT_BATCH_SIZE, offset)
                if (page.isEmpty()) break
                page.forEach { entity ->
                    val record = entity.toBackupRecord()
                    writeRecord(writer, record)
                    digest.record(record)
                }
                processed += page.size
                offset += page.size
            }
            writer.endArray()
            if (processed != counts.records) {
                throw BackupException(localized(R.string.backup_count_mismatch))
            }

            writer.name(FIELD_SHA256).value(digest.hex())
            writer.endObject()
            writer.flush()
            buffered.flush()
            output.fd.sync()
        } finally {
            runCatching { writer.close() }
            runCatching { output.close() }
        }
        return counts
    }

    private suspend fun validateFile(file: File): BackupValidation {
        if (file.length() <= 0L || file.length() > MAX_BACKUP_FILE_BYTES) {
            throw BackupException(localized(R.string.backup_file_size_invalid))
        }
        return when (val version = readVersion(file)) {
            in MIN_VERIFIED_BACKUP_VERSION..BACKUP_VERSION -> {
                val parsed = parseVerified(file, version, onReferences = { _, _ -> }, onRecord = {})
                BackupValidation(version, parsed.counts, integrityVerified = true)
            }
            1, 2 -> {
                val backup = readLegacyFile(file)
                val counts = BackupCounts(backup.records.size, backup.categories.size, backup.templates.size)
                counts.validate()
                BackupValidation(version, counts, integrityVerified = false)
            }
            else -> throw BackupException(
                if (version < 1) localized(R.string.backup_file_version_invalid)
                else localized(R.string.backup_file_version_too_high),
            )
        }
    }

    private suspend fun restoreVerified(
        snapshot: File,
        validation: BackupValidation,
    ): VerifiedBackupRestoreResult = database.withTransaction {
        val batch = ArrayList<BillRecordEntity>(RESTORE_BATCH_SIZE)
        var imported = 0
        var skipped = 0
        var processed = 0
        var categoryContext: RestoredCategoryContext? = null

        suspend fun flushBatch() {
            if (batch.isEmpty()) return
            val distinctBySyncId = LinkedHashMap<String, BillRecordEntity>(batch.size)
            batch.forEach { entity -> distinctBySyncId.putIfAbsent(entity.syncId, entity) }
            val candidates = distinctBySyncId.values.toList()
            val existing = if (candidates.isEmpty()) emptySet() else {
                recordDao.getExistingSyncIds(candidates.map { it.syncId }).toHashSet()
            }
            val pending = candidates.filterNot { it.syncId in existing }
            val inserted = if (pending.isEmpty()) 0 else recordDao.insertAllIgnoring(pending).count { it != -1L }
            imported += inserted
            skipped += batch.size - inserted
            batch.clear()
        }

        val parsed = parseVerified(
            file = snapshot,
            expectedVersion = validation.version,
            onReferences = { categories, templates ->
                categoryContext = restoreReferences(categories, templates, validation.version)
                operationHook(ReliableBackupStage.AFTER_REFERENCE_RESTORE)
            },
            onRecord = { record ->
                val context = categoryContext ?: throw BackupException(localized(R.string.backup_file_invalid))
                batch += record.toRestoredEntity(context, validation.version)
                processed += 1
                if (batch.size >= RESTORE_BATCH_SIZE) flushBatch()
            },
        )
        flushBatch()
        if (
            parsed.counts != validation.counts ||
            processed != validation.counts.records ||
            imported + skipped != validation.counts.records
        ) {
            throw BackupException(localized(R.string.backup_restore_count_check_failed))
        }
        VerifiedBackupRestoreResult(
            backupRecordCount = processed,
            importedCount = imported,
            skippedDuplicateCount = skipped,
            categoryCount = parsed.counts.categories,
            templateCount = parsed.counts.templates,
            integrityVerified = true,
        )
    }

    private suspend fun restoreLegacy(
        snapshot: File,
        validation: BackupValidation,
    ): VerifiedBackupRestoreResult {
        val legacy = readLegacyFile(snapshot)
        return database.withTransaction {
            val context = restoreReferences(legacy.categories, legacy.templates, validation.version)
            operationHook(ReliableBackupStage.AFTER_REFERENCE_RESTORE)
            var imported = 0
            var skipped = 0
            legacy.records.chunked(RESTORE_BATCH_SIZE).forEach { sourceBatch ->
                val entities = sourceBatch.map { it.toRestoredEntity(context, validation.version) }
                val distinctBySyncId = LinkedHashMap<String, BillRecordEntity>(entities.size)
                entities.forEach { entity -> distinctBySyncId.putIfAbsent(entity.syncId, entity) }
                val candidates = distinctBySyncId.values.toList()
                val existing = if (candidates.isEmpty()) emptySet() else {
                    recordDao.getExistingSyncIds(candidates.map { it.syncId }).toHashSet()
                }
                val pending = candidates.filterNot { it.syncId in existing }
                val inserted = if (pending.isEmpty()) 0 else recordDao.insertAllIgnoring(pending).count { it != -1L }
                imported += inserted
                skipped += entities.size - inserted
            }
            if (
                legacy.records.size != validation.counts.records ||
                imported + skipped != validation.counts.records
            ) {
                throw BackupException(localized(R.string.backup_restore_count_check_failed))
            }
            VerifiedBackupRestoreResult(
                backupRecordCount = legacy.records.size,
                importedCount = imported,
                skippedDuplicateCount = skipped,
                categoryCount = legacy.categories.size,
                templateCount = legacy.templates.size,
                integrityVerified = false,
            )
        }
    }

    private suspend fun restoreReferences(
        backupCategories: List<BillBackupCategory>,
        backupTemplates: List<BillBackupTemplate>,
        backupVersion: Int,
    ): RestoredCategoryContext {
        val defaults = defaultCategoryEntities()
        val defaultsById = defaults.associateBy { it.id }
        categoryDao.insertAll(defaults)

        val sourceCategoryIds = HashSet<Int>(backupCategories.size)
        val sourceCategorySyncIds = HashSet<String>(backupCategories.size)
        val localBySyncId = categoryDao.getAll().associateBy { it.syncId }.toMutableMap()
        val mappedCategoryIds = HashMap<Int, Int>(backupCategories.size)

        backupCategories.forEach { backup ->
            if (backup.id <= 0 || backup.name.isBlank() || !sourceCategoryIds.add(backup.id)) {
                throw BackupException(localized(R.string.backup_file_invalid))
            }
            val builtIn = defaultsById[backup.id]
            val syncId = builtIn?.syncId
                ?: backup.syncId.normalizedSyncId()
                ?: legacyCategorySyncId(backup)
            if (!sourceCategorySyncIds.add(syncId)) {
                throw BackupException(localized(R.string.backup_file_invalid))
            }

            val existing = builtIn?.let { categoryDao.getById(it.id) } ?: localBySyncId[syncId]
            val desired = if (builtIn != null) {
                requireNotNull(existing).copy(
                    name = builtIn.name,
                    type = builtIn.type,
                    iconIndex = backup.iconIndex.coerceIn(0, 18),
                    sortOrder = backup.sortOrder,
                    isActive = backup.isActive,
                    isBuiltIn = true,
                    createdAt = backup.createdAt,
                    updatedAt = backup.updatedAt,
                    syncId = builtIn.syncId,
                )
            } else {
                backup.toEntity().copy(
                    id = existing?.id ?: 0,
                    iconIndex = backup.iconIndex.coerceIn(0, 18),
                    isBuiltIn = false,
                    syncId = syncId,
                )
            }

            val localId = if (existing != null) {
                categoryDao.update(desired.copy(id = existing.id))
                existing.id
            } else {
                categoryDao.insert(desired.copy(id = 0)).takeIf { it > 0 }?.toInt()
                    ?: categoryDao.getBySyncId(syncId)?.id
                    ?: throw BackupException(localized(R.string.backup_file_invalid))
            }
            mappedCategoryIds[backup.id] = localId
            localBySyncId[syncId] = requireNotNull(categoryDao.getById(localId))
        }

        var categories = categoryDao.getAll()
        BillType.entries.filter { it != BillType.EXCLUDED }.forEach { type ->
            if (categories.none { it.type == type && it.isActive }) {
                val fallback = categories.firstOrNull { it.type == type }
                    ?: throw BackupException(localized(R.string.backup_restore_no_category))
                categoryDao.update(fallback.copy(isActive = true, updatedAt = System.currentTimeMillis()))
            }
        }
        categories = categoryDao.getAll()
        val byLocalId = categories.associateBy { it.id }
        val activeByType = categories.filter { it.isActive }.groupBy { it.type }
        val fallbackByType = activeByType.mapValues { (_, rows) -> rows.first().id }

        val sourceTemplateSyncIds = HashSet<String>(backupTemplates.size)
        val localTemplatesBySyncId = templateDao.getAll().associateBy { it.syncId }
        backupTemplates.forEach { backup ->
            if (backup.id <= 0 || backup.name.isBlank()) {
                throw BackupException(localized(R.string.backup_file_invalid))
            }
            val syncId = backup.syncId.normalizedSyncId() ?: legacyTemplateSyncId(backup)
            if (!sourceTemplateSyncIds.add(syncId)) {
                throw BackupException(localized(R.string.backup_file_invalid))
            }
            val mappedId = mappedCategoryIds[backup.categoryId]
            val referenced = mappedId?.let(byLocalId::get)?.takeIf { it.type == backup.type }
            if (backupVersion >= BACKUP_VERSION && referenced == null) {
                throw BackupException(localized(R.string.backup_restore_no_category))
            }
            val categoryId = referenced?.id ?: fallbackByType[backup.type]
                ?: throw BackupException(localized(R.string.backup_restore_no_category))
            val existing = localTemplatesBySyncId[syncId]
            val desired = backup.toEntity().copy(
                id = existing?.id ?: 0,
                categoryId = categoryId,
                amountCents = backup.amountCents?.takeIf { it > 0 },
                syncId = syncId,
            )
            if (existing == null) templateDao.insert(desired) else templateDao.update(desired)
        }

        return RestoredCategoryContext(
            byBackupId = mappedCategoryIds,
            byLocalId = byLocalId,
            fallbackByType = fallbackByType,
            strictReferences = backupVersion >= BACKUP_VERSION,
        )
    }

    private suspend fun parseVerified(
        file: File,
        expectedVersion: Int,
        onReferences: suspend (List<BillBackupCategory>, List<BillBackupTemplate>) -> Unit,
        onRecord: suspend (BillBackupRecord) -> Unit,
    ): ParsedVerifiedBackup {
        try {
            FileInputStream(file).use { input ->
                JsonReader(InputStreamReader(BufferedInputStream(input, FILE_BUFFER_SIZE), StandardCharsets.UTF_8)).use { reader ->
                    reader.isLenient = false
                    reader.beginObject()
                    expectName(reader, FIELD_VERSION)
                    if (reader.nextInt() != expectedVersion) {
                        throw BackupException(localized(R.string.backup_file_version_invalid))
                    }
                    expectName(reader, FIELD_EXPORTED_AT)
                    val exportedAt = reader.nextLong().takeIf { it > 0 }
                        ?: throw BackupException(localized(R.string.backup_file_field_invalid, FIELD_EXPORTED_AT))
                    expectName(reader, FIELD_COUNTS)
                    val counts = readCounts(reader)
                    counts.validate()
                    val digest = CanonicalBackupDigest(expectedVersion).apply { begin(exportedAt, counts) }

                    expectName(reader, FIELD_CATEGORIES)
                    val categories = ArrayList<BillBackupCategory>(counts.categories)
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val category = readCategory(
                            reader,
                            categories.size,
                            includesSyncId = expectedVersion >= BACKUP_VERSION,
                        )
                        categories += category
                        digest.category(category)
                    }
                    reader.endArray()
                    if (categories.size != counts.categories) throw BackupException(localized(R.string.backup_count_mismatch))

                    expectName(reader, FIELD_TEMPLATES)
                    val templates = ArrayList<BillBackupTemplate>(counts.templates)
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val template = readTemplate(
                            reader,
                            templates.size,
                            includesIcon = expectedVersion >= VERSION_WITH_TEMPLATE_ICON,
                            includesSyncId = expectedVersion >= BACKUP_VERSION,
                        )
                        templates += template
                        digest.template(template)
                    }
                    reader.endArray()
                    if (templates.size != counts.templates) throw BackupException(localized(R.string.backup_count_mismatch))
                    onReferences(categories, templates)

                    expectName(reader, FIELD_RECORDS)
                    var recordCount = 0
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (recordCount >= MAX_RECORD_COUNT) throw BackupException(localized(R.string.backup_count_limit_exceeded))
                        val record = readRecord(
                            reader,
                            recordCount,
                            includesSyncId = expectedVersion >= BACKUP_VERSION,
                        )
                        digest.record(record)
                        onRecord(record)
                        recordCount += 1
                    }
                    reader.endArray()
                    if (recordCount != counts.records) throw BackupException(localized(R.string.backup_count_mismatch))

                    expectName(reader, FIELD_SHA256)
                    val expectedDigest = reader.nextString()
                    reader.endObject()
                    if (reader.peek() != JsonToken.END_DOCUMENT) throw BackupException(localized(R.string.backup_file_invalid))
                    if (!expectedDigest.equals(digest.hex(), ignoreCase = true)) {
                        throw BackupException(localized(R.string.backup_checksum_mismatch))
                    }
                    return ParsedVerifiedBackup(counts)
                }
            }
        } catch (error: Throwable) {
            if (error is BackupException) throw error
            throw BackupException(localized(R.string.backup_file_invalid))
        }
    }

    private fun readLegacyFile(file: File): BillBackupFile = runCatching {
        BillBackupFile.fromJson(JSONObject(file.readText(StandardCharsets.UTF_8)))
    }.getOrElse { error ->
        if (error is BackupException) throw error
        throw BackupException(localized(R.string.backup_file_invalid))
    }

    private fun readVersion(file: File): Int = try {
        FileInputStream(file).use { input ->
            JsonReader(InputStreamReader(BufferedInputStream(input), StandardCharsets.UTF_8)).use { reader ->
                reader.beginObject()
                while (reader.hasNext()) {
                    if (reader.nextName() == FIELD_VERSION) return reader.nextInt()
                    reader.skipValue()
                }
            }
        }
        throw BackupException(localized(R.string.backup_file_version_invalid))
    } catch (error: Throwable) {
        if (error is BackupException) throw error
        throw BackupException(localized(R.string.backup_file_invalid))
    }

    private fun readCounts(reader: JsonReader): BackupCounts {
        reader.beginObject()
        expectName(reader, FIELD_RECORDS)
        val records = reader.nextInt()
        expectName(reader, FIELD_CATEGORIES)
        val categories = reader.nextInt()
        expectName(reader, FIELD_TEMPLATES)
        val templates = reader.nextInt()
        reader.endObject()
        return BackupCounts(records, categories, templates)
    }

    private fun readCategory(reader: JsonReader, index: Int, includesSyncId: Boolean): BillBackupCategory {
        reader.beginObject()
        expectName(reader, FIELD_ID)
        val id = reader.nextInt().requireAtLeast(1, FIELD_ID)
        val syncId = if (includesSyncId) {
            expectName(reader, FIELD_SYNC_ID)
            reader.nextString().requireSyncId()
        } else {
            null
        }
        expectName(reader, FIELD_NAME)
        val name = reader.nextString().requireLength(1, MAX_NAME_LENGTH, FIELD_NAME)
        expectName(reader, FIELD_TYPE)
        val type = readType(reader, index)
        expectName(reader, FIELD_ICON_INDEX)
        val iconIndex = reader.nextInt().requireRange(0, 18, FIELD_ICON_INDEX)
        expectName(reader, FIELD_SORT_ORDER)
        val sortOrder = reader.nextInt().requireAtLeast(0, FIELD_SORT_ORDER)
        expectName(reader, FIELD_IS_ACTIVE)
        val isActive = reader.nextBoolean()
        expectName(reader, FIELD_IS_BUILT_IN)
        val isBuiltIn = reader.nextBoolean()
        expectName(reader, FIELD_CREATED_AT)
        val createdAt = reader.nextLong().requireAtLeast(1L, FIELD_CREATED_AT)
        expectName(reader, FIELD_UPDATED_AT)
        val updatedAt = reader.nextLong().requireAtLeast(1L, FIELD_UPDATED_AT)
        reader.endObject()
        return BillBackupCategory(id, name, type, iconIndex, sortOrder, isActive, isBuiltIn, createdAt, updatedAt, syncId)
    }

    private fun readTemplate(
        reader: JsonReader,
        index: Int,
        includesIcon: Boolean,
        includesSyncId: Boolean,
    ): BillBackupTemplate {
        reader.beginObject()
        expectName(reader, FIELD_ID)
        val id = reader.nextLong().requireAtLeast(1L, FIELD_ID)
        val syncId = if (includesSyncId) {
            expectName(reader, FIELD_SYNC_ID)
            reader.nextString().requireSyncId()
        } else {
            null
        }
        expectName(reader, FIELD_NAME)
        val name = reader.nextString().requireLength(1, MAX_NAME_LENGTH, FIELD_NAME)
        expectName(reader, FIELD_TYPE)
        val type = readType(reader, index)
        expectName(reader, FIELD_CATEGORY_ID)
        val categoryId = reader.nextInt().requireAtLeast(1, FIELD_CATEGORY_ID)
        expectName(reader, FIELD_AMOUNT_CENTS)
        val amount = if (reader.peek() == JsonToken.NULL) {
            reader.nextNull()
            null
        } else {
            reader.nextLong().requireAtLeast(1L, FIELD_AMOUNT_CENTS)
        }
        expectName(reader, FIELD_NOTE)
        val note = reader.nextString().requireLength(0, MAX_TEXT_LENGTH, FIELD_NOTE)
        expectName(reader, FIELD_SORT_ORDER)
        val sortOrder = reader.nextInt().requireAtLeast(0, FIELD_SORT_ORDER)
        expectName(reader, FIELD_CREATED_AT)
        val createdAt = reader.nextLong().requireAtLeast(1L, FIELD_CREATED_AT)
        expectName(reader, FIELD_UPDATED_AT)
        val updatedAt = reader.nextLong().requireAtLeast(1L, FIELD_UPDATED_AT)
        val iconIndex = if (includesIcon) {
            expectName(reader, FIELD_ICON_INDEX)
            reader.nextInt().requireRange(0, 18, FIELD_ICON_INDEX)
        } else {
            0
        }
        reader.endObject()
        return BillBackupTemplate(id, name, type, categoryId, amount, note, sortOrder, createdAt, updatedAt, iconIndex, syncId)
    }

    private fun readRecord(reader: JsonReader, index: Int, includesSyncId: Boolean): BillBackupRecord {
        reader.beginObject()
        expectName(reader, FIELD_ID)
        val id = reader.nextLong().requireAtLeast(0L, FIELD_ID)
        val syncId = if (includesSyncId) {
            expectName(reader, FIELD_SYNC_ID)
            reader.nextString().requireSyncId()
        } else {
            null
        }
        expectName(reader, FIELD_TYPE)
        val type = readType(reader, index)
        expectName(reader, FIELD_CATEGORY)
        val category = reader.nextInt().requireAtLeast(0, FIELD_CATEGORY)
        expectName(reader, FIELD_AMOUNT_CENTS)
        val amount = reader.nextLong().requireAtLeast(1L, FIELD_AMOUNT_CENTS)
        expectName(reader, FIELD_NOTE)
        val note = reader.nextString().requireLength(0, MAX_TEXT_LENGTH, FIELD_NOTE)
        expectName(reader, FIELD_OCCURRED_AT)
        val occurredAt = reader.nextLong().requireAtLeast(1L, FIELD_OCCURRED_AT)
        expectName(reader, FIELD_CREATED_AT)
        val createdAt = reader.nextLong().requireAtLeast(1L, FIELD_CREATED_AT)
        expectName(reader, FIELD_UPDATED_AT)
        val updatedAt = reader.nextLong().requireAtLeast(1L, FIELD_UPDATED_AT)
        reader.endObject()
        return BillBackupRecord(id, type, category, amount, note, occurredAt, createdAt, updatedAt, syncId)
    }

    private fun readType(reader: JsonReader, index: Int): BillType = runCatching {
        BillType.valueOf(reader.nextString())
    }.getOrElse {
        throw BackupException(localized(R.string.backup_record_type_invalid, index + 1))
    }

    private fun BillBackupRecord.toRestoredEntity(
        context: RestoredCategoryContext,
        backupVersion: Int,
    ): BillRecordEntity {
        val expectedType = if (type == BillType.INCOME) BillType.INCOME else BillType.EXPENSE
        val mappedId = context.byBackupId[category]
        val mappedCategory = mappedId?.let(context.byLocalId::get)?.takeIf { it.type == expectedType }
        if (context.strictReferences && mappedCategory == null) {
            throw BackupException(localized(R.string.backup_restore_no_category))
        }
        val restoredCategory = mappedCategory?.id ?: context.fallbackByType[expectedType]
            ?: throw BackupException(localized(R.string.backup_restore_no_category))
        val restoredSyncId = syncId.normalizedSyncId() ?: legacyRecordSyncId(this, backupVersion)
        return toEntity().copy(category = restoredCategory, syncId = restoredSyncId)
    }

    private fun BackupCounts.validate() {
        if (records !in 0..MAX_RECORD_COUNT || categories !in 0..MAX_CATEGORY_COUNT || templates !in 0..MAX_TEMPLATE_COUNT) {
            throw BackupException(localized(R.string.backup_count_limit_exceeded))
        }
    }

    private fun expectName(reader: JsonReader, expected: String) {
        if (!reader.hasNext() || reader.nextName() != expected) {
            throw BackupException(localized(R.string.backup_file_missing_field, expected))
        }
    }

    private fun Int.requireAtLeast(minimum: Int, field: String): Int =
        takeIf { it >= minimum } ?: throw BackupException(localized(R.string.backup_file_field_invalid, field))

    private fun Int.requireRange(minimum: Int, maximum: Int, field: String): Int =
        takeIf { it in minimum..maximum } ?: throw BackupException(localized(R.string.backup_file_field_invalid, field))

    private fun Long.requireAtLeast(minimum: Long, field: String): Long =
        takeIf { it >= minimum } ?: throw BackupException(localized(R.string.backup_file_field_invalid, field))

    private fun String.requireLength(minimum: Int, maximum: Int, field: String): String =
        takeIf { length in minimum..maximum } ?: throw BackupException(localized(R.string.backup_file_field_invalid, field))

    private fun String.requireSyncId(): String = normalizedSyncId()
        ?: throw BackupException(localized(R.string.backup_file_field_invalid, FIELD_SYNC_ID))

    private fun copyAndSync(source: File, destination: File) {
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output, FILE_BUFFER_SIZE)

                output.flush()
                output.fd.sync()
            }
        }
    }

    private fun atomicRename(source: File, destination: File) {
        Os.rename(source.absolutePath, destination.absolutePath)
    }

    private fun syncDirectory(directory: File) {
        runCatching {
            val descriptor = Os.open(directory.absolutePath, OsConstants.O_RDONLY, 0)
            try {
                Os.fsync(descriptor)
            } finally {
                Os.close(descriptor)
            }
        }
    }

    private fun localized(resId: Int, vararg args: Any): String =
        AppLocaleManager.wrap(appContext).getString(resId, *args)

    private companion object {
        const val BACKUP_VERSION = 5
        const val MIN_VERIFIED_BACKUP_VERSION = 3
        const val VERSION_WITH_TEMPLATE_ICON = 4
        const val EXPORT_BATCH_SIZE = 500
        const val RESTORE_BATCH_SIZE = 500
        const val FILE_BUFFER_SIZE = 64 * 1024
        const val MAX_BACKUP_FILE_BYTES = 1024L * 1024L * 1024L
        const val MAX_RECORD_COUNT = 1_000_000
        const val MAX_CATEGORY_COUNT = 10_000
        const val MAX_TEMPLATE_COUNT = 100_000
        const val MAX_NAME_LENGTH = 2_000
        const val MAX_TEXT_LENGTH = 100_000

        const val FIELD_VERSION = "version"
        const val FIELD_EXPORTED_AT = "exportedAt"
        const val FIELD_COUNTS = "counts"
        const val FIELD_RECORDS = "records"
        const val FIELD_CATEGORIES = "categories"
        const val FIELD_TEMPLATES = "templates"
        const val FIELD_SHA256 = "payloadSha256"
        const val FIELD_ID = "id"
        const val FIELD_SYNC_ID = "syncId"
        const val FIELD_NAME = "name"
        const val FIELD_TYPE = "type"
        const val FIELD_ICON_INDEX = "iconIndex"
        const val FIELD_SORT_ORDER = "sortOrder"
        const val FIELD_IS_ACTIVE = "isActive"
        const val FIELD_IS_BUILT_IN = "isBuiltIn"
        const val FIELD_CATEGORY_ID = "categoryId"
        const val FIELD_CATEGORY = "category"
        const val FIELD_AMOUNT_CENTS = "amountCents"
        const val FIELD_NOTE = "note"
        const val FIELD_OCCURRED_AT = "occurredAt"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_UPDATED_AT = "updatedAt"
    }
}

private data class BackupCounts(
    val records: Int,
    val categories: Int,
    val templates: Int,
)

private data class BackupValidation(
    val version: Int,
    val counts: BackupCounts,
    val integrityVerified: Boolean,
)

private data class ParsedVerifiedBackup(val counts: BackupCounts)

private data class RestoredCategoryContext(
    val byBackupId: Map<Int, Int>,
    val byLocalId: Map<Int, BillCategoryEntity>,
    val fallbackByType: Map<BillType, Int>,
    val strictReferences: Boolean,
)

private fun legacyCategorySyncId(value: BillBackupCategory): String = deterministicSyncId(
    "legacy-backup-category",
    value.id,
    value.name,
    value.type.name,
    value.createdAt,
)

private fun legacyTemplateSyncId(value: BillBackupTemplate): String = deterministicSyncId(
    "legacy-backup-template",
    value.id,
    value.name,
    value.type.name,
    value.categoryId,
    value.amountCents,
    value.note,
    value.createdAt,
)

private fun legacyRecordSyncId(value: BillBackupRecord, backupVersion: Int): String = deterministicSyncId(
    "legacy-backup-record-v$backupVersion",
    value.id,
    value.type.name,
    value.category,
    value.amountCents,
    value.note,
    value.occurredAt,
    value.createdAt,
    value.updatedAt,
)

private class CanonicalBackupDigest(private val version: Int) {
    private val digest = MessageDigest.getInstance("SHA-256")

    fun begin(exportedAt: Long, counts: BackupCounts) {
        string("KeepAccountBackupV$version")
        long(exportedAt)
        int(counts.records)
        int(counts.categories)
        int(counts.templates)
    }

    fun category(value: BillBackupCategory) {
        byte('C'.code)
        int(value.id)
        if (version >= 5) string(requireNotNull(value.syncId))
        string(value.name)
        string(value.type.name)
        int(value.iconIndex)
        int(value.sortOrder)
        boolean(value.isActive)
        boolean(value.isBuiltIn)
        long(value.createdAt)
        long(value.updatedAt)
    }

    fun template(value: BillBackupTemplate) {
        byte('T'.code)
        long(value.id)
        if (version >= 5) string(requireNotNull(value.syncId))
        string(value.name)
        string(value.type.name)
        int(value.categoryId)
        nullableLong(value.amountCents)
        string(value.note)
        int(value.sortOrder)
        long(value.createdAt)
        long(value.updatedAt)
        if (version >= 4) int(value.iconIndex)
    }

    fun record(value: BillBackupRecord) {
        byte('R'.code)
        long(value.id)
        if (version >= 5) string(requireNotNull(value.syncId))
        string(value.type.name)
        int(value.category)
        long(value.amountCents)
        string(value.note)
        long(value.occurredAt)
        long(value.createdAt)
        long(value.updatedAt)
    }

    fun hex(): String = digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    private fun byte(value: Int) = digest.update(value.toByte())

    private fun boolean(value: Boolean) = byte(if (value) 1 else 0)

    private fun int(value: Int) = digest.update(
        ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.BIG_ENDIAN).putInt(value).array(),
    )

    private fun long(value: Long) = digest.update(
        ByteBuffer.allocate(Long.SIZE_BYTES).order(ByteOrder.BIG_ENDIAN).putLong(value).array(),
    )

    private fun nullableLong(value: Long?) {
        boolean(value != null)
        if (value != null) long(value)
    }

    private fun string(value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        int(bytes.size)
        digest.update(bytes)
    }
}

private fun writeCounts(writer: JsonWriter, counts: BackupCounts) {
    writer.beginObject()
    writer.name("records").value(counts.records.toLong())
    writer.name("categories").value(counts.categories.toLong())
    writer.name("templates").value(counts.templates.toLong())
    writer.endObject()
}

private fun writeCategory(writer: JsonWriter, value: BillBackupCategory) {
    writer.beginObject()
    writer.name("id").value(value.id.toLong())
    writer.name("syncId").value(requireNotNull(value.syncId))
    writer.name("name").value(value.name)
    writer.name("type").value(value.type.name)
    writer.name("iconIndex").value(value.iconIndex.toLong())
    writer.name("sortOrder").value(value.sortOrder.toLong())
    writer.name("isActive").value(value.isActive)
    writer.name("isBuiltIn").value(value.isBuiltIn)
    writer.name("createdAt").value(value.createdAt)
    writer.name("updatedAt").value(value.updatedAt)
    writer.endObject()
}

private fun writeTemplate(writer: JsonWriter, value: BillBackupTemplate) {
    writer.beginObject()
    writer.name("id").value(value.id)
    writer.name("syncId").value(requireNotNull(value.syncId))
    writer.name("name").value(value.name)
    writer.name("type").value(value.type.name)
    writer.name("categoryId").value(value.categoryId.toLong())
    writer.name("amountCents")
    if (value.amountCents == null) writer.nullValue() else writer.value(value.amountCents)
    writer.name("note").value(value.note)
    writer.name("sortOrder").value(value.sortOrder.toLong())
    writer.name("createdAt").value(value.createdAt)
    writer.name("updatedAt").value(value.updatedAt)
    writer.name("iconIndex").value(value.iconIndex.toLong())
    writer.endObject()
}

private fun writeRecord(writer: JsonWriter, value: BillBackupRecord) {
    writer.beginObject()
    writer.name("id").value(value.id)
    writer.name("syncId").value(requireNotNull(value.syncId))
    writer.name("type").value(value.type.name)
    writer.name("category").value(value.category.toLong())
    writer.name("amountCents").value(value.amountCents)
    writer.name("note").value(value.note)
    writer.name("occurredAt").value(value.occurredAt)
    writer.name("createdAt").value(value.createdAt)
    writer.name("updatedAt").value(value.updatedAt)
    writer.endObject()
}
