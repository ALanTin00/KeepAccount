package com.example.keepaccount.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.data.BillCategory
import com.example.keepaccount.data.BillRepository
import com.example.keepaccount.data.BillTableMapper
import com.example.keepaccount.data.CategoryRepository
import com.example.keepaccount.data.CsvCodec
import com.example.keepaccount.data.ImportCandidate
import com.example.keepaccount.data.ImportSource
import com.example.keepaccount.data.TableFormat
import com.example.keepaccount.data.XlsxCodec
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DataTransferViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val billRepository = BillRepository(database.billRecordDao())
    private val categoryRepository = CategoryRepository(database)
    private val resolver = application.contentResolver
    private val zoneId = ZoneId.systemDefault()
    private val _uiState = MutableStateFlow(DataTransferUiState())
    val uiState: StateFlow<DataTransferUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            categoryRepository.ensureBuiltIns()
            categoryRepository.observeAll().collectLatest { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
    }

    fun selectFormat(format: TableFormat) = _uiState.update { it.copy(format = format) }

    fun updateExportDates(start: String, end: String) = _uiState.update { it.copy(exportStart = start, exportEnd = end, message = null) }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    fun export(uri: Uri, localizedHeaders: List<String>) {
        if (_uiState.value.isWorking) return
        val state = _uiState.value
        val startDate = state.exportStart.takeIf(String::isNotBlank)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val endDate = state.exportEnd.takeIf(String::isNotBlank)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if ((state.exportStart.isNotBlank() && startDate == null) || (state.exportEnd.isNotBlank() && endDate == null) ||
            (startDate != null && endDate != null && startDate.isAfter(endDate))
        ) {
            _uiState.update { it.copy(message = DataTransferMessage.INVALID_DATE_RANGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, message = DataTransferMessage.EXPORTING) }
            val message = runCatching {
                withContext(Dispatchers.IO) {
                    val records = billRepository.getAllRecords().filter { record ->
                        val date = Instant.ofEpochMilli(record.occurredAt).atZone(zoneId).toLocalDate()
                        (startDate == null || !date.isBefore(startDate)) && (endDate == null || !date.isAfter(endDate))
                    }
                    val names = state.categories.associate { it.id to it.name }
                    val rows = BillTableMapper.exportRows(records, names, zoneId, localizedHeaders)
                    val bytes = if (state.format == TableFormat.CSV) CsvCodec.encode(rows) else XlsxCodec.encode(rows)
                    resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                        ?: error(ERROR_OPEN_TARGET)
                    DataTransferMessage.Exported(records.size)
                }
            }.getOrElse { DataTransferMessage.EXPORT_FAILED }
            _uiState.update { it.copy(isWorking = false, message = message) }
        }
    }

    fun import(uri: Uri) {
        if (_uiState.value.isWorking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, message = DataTransferMessage.READING_FILE, candidates = emptyList(), rowErrors = emptyList()) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: error(ERROR_READ_FILE)
                    require(bytes.size <= MAX_FILE_BYTES) { ERROR_FILE_TOO_LARGE }
                    val rows = if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                        XlsxCodec.decode(bytes)
                    } else {
                        CsvCodec.decode(bytes)
                    }
                    require(rows.size <= MAX_IMPORT_ROWS + 1) { ERROR_TOO_MANY_ROWS }
                    BillTableMapper.parse(rows, _uiState.value.categories, zoneId)
                }
            }
            result.onSuccess { parsed ->
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        candidates = parsed.candidates,
                        rowErrors = parsed.rowErrors,
                        source = parsed.source,
                        message = DataTransferMessage.Parsed(parsed.candidates.size, parsed.rowErrors.size),
                    )
                }
            }.onFailure { error ->
                val message = when (error.message) {
                    ERROR_FILE_TOO_LARGE -> DataTransferMessage.FILE_TOO_LARGE
                    ERROR_TOO_MANY_ROWS -> DataTransferMessage.TOO_MANY_ROWS
                    ERROR_READ_FILE -> DataTransferMessage.READ_FAILED
                    else -> DataTransferMessage.IMPORT_FAILED
                }
                _uiState.update { it.copy(isWorking = false, message = message) }
            }
        }
    }

    fun toggleCandidate(index: Int) = _uiState.update { state ->
        state.copy(candidates = state.candidates.mapIndexed { row, item -> if (row == index) item.copy(selected = !item.selected) else item })
    }

    fun cycleCandidateCategory(index: Int) = _uiState.update { state ->
        val candidate = state.candidates.getOrNull(index) ?: return@update state
        val type = BillTableMapper.normalizedType(candidate.type)
        val choices = state.categories.filter { it.isActive && it.type == type }
        if (choices.isEmpty()) return@update state
        val current = choices.indexOfFirst { it.id == candidate.categoryId }
        val next = choices[(current + 1).mod(choices.size)]
        state.copy(candidates = state.candidates.mapIndexed { row, item ->
            if (row == index) item.copy(categoryId = next.id, needsReview = false) else item
        })
    }

    fun confirmImport() {
        if (_uiState.value.isWorking) return
        val selected = _uiState.value.candidates.filter { it.selected && it.error == null }
        if (selected.isEmpty()) {
            _uiState.update { it.copy(message = DataTransferMessage.SELECT_VALID_ROW) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, message = DataTransferMessage.IMPORTING) }
            val result = billRepository.importRecords(selected.map { it.toEntity() })
            _uiState.update {
                it.copy(
                    isWorking = false,
                    candidates = emptyList(),
                    rowErrors = emptyList(),
                    message = DataTransferMessage.Imported(result.importedCount, result.skippedDuplicateCount),
                )
            }
        }
    }

    private companion object {
        const val MAX_FILE_BYTES = 20 * 1024 * 1024
        const val MAX_IMPORT_ROWS = 5_000
        const val ERROR_OPEN_TARGET = "open_target"
        const val ERROR_READ_FILE = "read_file"
        const val ERROR_FILE_TOO_LARGE = "file_too_large"
        const val ERROR_TOO_MANY_ROWS = "too_many_rows"
    }
}

data class DataTransferUiState(
    val format: TableFormat = TableFormat.CSV,
    val exportStart: String = "",
    val exportEnd: String = "",
    val categories: List<BillCategory> = emptyList(),
    val candidates: List<ImportCandidate> = emptyList(),
    val rowErrors: List<String> = emptyList(),
    val source: ImportSource? = null,
    val isWorking: Boolean = false,
    val message: DataTransferMessage? = null,
)

sealed interface DataTransferMessage {
    data object INVALID_DATE_RANGE : DataTransferMessage
    data object EXPORTING : DataTransferMessage
    data class Exported(val count: Int) : DataTransferMessage
    data object EXPORT_FAILED : DataTransferMessage
    data object READING_FILE : DataTransferMessage
    data class Parsed(val validCount: Int, val errorCount: Int) : DataTransferMessage
    data object FILE_TOO_LARGE : DataTransferMessage
    data object TOO_MANY_ROWS : DataTransferMessage
    data object READ_FAILED : DataTransferMessage
    data object IMPORT_FAILED : DataTransferMessage
    data object SELECT_VALID_ROW : DataTransferMessage
    data object IMPORTING : DataTransferMessage
    data class Imported(val importedCount: Int, val skippedCount: Int) : DataTransferMessage
}
