package com.example.keepaccount.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.data.BillCategory
import com.example.keepaccount.data.BillRecordEntity
import com.example.keepaccount.data.BillRepository
import com.example.keepaccount.data.BillSearchFilters
import com.example.keepaccount.data.BillTemplateEntity
import com.example.keepaccount.data.BillType
import com.example.keepaccount.data.CategoryMutationResult
import com.example.keepaccount.data.CategoryRepository
import com.example.keepaccount.data.DefaultCategories
import com.example.keepaccount.data.TemplateMutationResult
import com.example.keepaccount.data.TemplateRepository
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProductivityViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val categoryRepository = CategoryRepository(database)
    private val templateRepository = TemplateRepository(database)
    private val billRepository = BillRepository(database.billRecordDao())
    private val zoneId = ZoneId.systemDefault()
    private var calendarJob: Job? = null

    private val _uiState = MutableStateFlow(ProductivityUiState())
    val uiState: StateFlow<ProductivityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            categoryRepository.ensureBuiltIns()
            categoryRepository.observeAll().collectLatest { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
        viewModelScope.launch {
            templateRepository.observeAll().collectLatest { templates ->
                _uiState.update { it.copy(templates = templates) }
            }
        }
        observeCalendarMonth()
    }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    fun saveCategory(id: Int?, name: String, type: BillType, iconIndex: Int) {
        viewModelScope.launch {
            val result = if (id == null) {
                categoryRepository.create(name, type, iconIndex)
            } else {
                val renameResult = categoryRepository.rename(id, name)
                if (renameResult is CategoryMutationResult.Success) {
                    categoryRepository.setIcon(id, iconIndex)
                } else {
                    renameResult
                }
            }
            _uiState.update { it.copy(message = result.categoryMessage()) }
        }
    }

    fun setCategoryActive(category: BillCategory, active: Boolean) {
        viewModelScope.launch {
            val result = categoryRepository.setActive(category.id, active)
            _uiState.update { it.copy(message = result.categoryMessage()) }
        }
    }

    fun deleteCategory(category: BillCategory) {
        viewModelScope.launch {
            val result = categoryRepository.delete(category.id)
            _uiState.update { it.copy(message = result.categoryMessage()) }
        }
    }

    fun moveCategory(category: BillCategory, delta: Int) {
        val typeCategories = _uiState.value.categories.filter { it.type == category.type }.toMutableList()
        val from = typeCategories.indexOfFirst { it.id == category.id }
        val to = (from + delta).coerceIn(0, typeCategories.lastIndex)
        if (from < 0 || from == to) return
        val moved = typeCategories.removeAt(from)
        typeCategories.add(to, moved)
        viewModelScope.launch { categoryRepository.reorder(category.type, typeCategories.map { it.id }) }
    }

    fun saveTemplate(
        id: Long,
        name: String,
        type: BillType,
        categoryId: Int,
        amountInput: String,
        note: String,
        iconIndex: Int,
    ) {
        viewModelScope.launch {
            val amount = amountInput.takeIf { it.isNotBlank() }?.let(::amountCents)
            val result = templateRepository.save(id, name, type, categoryId, amount, note, iconIndex)
            _uiState.update { it.copy(message = result.templateMessage()) }
        }
    }

    fun deleteTemplate(id: Long) {
        viewModelScope.launch {
            templateRepository.delete(id)
            _uiState.update { it.copy(message = ProductivityMessage.TEMPLATE_DELETED) }
        }
    }

    fun moveTemplate(id: Long, delta: Int) {
        val rows = _uiState.value.templates.toMutableList()
        val from = rows.indexOfFirst { it.id == id }
        val to = (from + delta).coerceIn(0, rows.lastIndex)
        if (from < 0 || from == to) return
        val moved = rows.removeAt(from)
        rows.add(to, moved)
        viewModelScope.launch { templateRepository.reorder(rows.map { it.id }) }
    }

    fun updateSearchForm(transform: (SearchFormState) -> SearchFormState) {
        _uiState.update { it.copy(searchForm = transform(it.searchForm), searchError = null) }
    }

    fun search() {
        val form = _uiState.value.searchForm
        val min = form.minAmount.takeIf(String::isNotBlank)?.let(::amountCents)
        val max = form.maxAmount.takeIf(String::isNotBlank)?.let(::amountCents)
        if ((min != null && min < 0) || (max != null && max < 0) || (min != null && max != null && min > max)) {
            _uiState.update { it.copy(searchError = ProductivityMessage.SEARCH_INVALID_AMOUNT_RANGE) }
            return
        }
        val startDate = form.startDate.takeIf(String::isNotBlank)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val endDate = form.endDate.takeIf(String::isNotBlank)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if ((form.startDate.isNotBlank() && startDate == null) || (form.endDate.isNotBlank() && endDate == null)) {
            _uiState.update { it.copy(searchError = ProductivityMessage.SEARCH_INVALID_DATE_FORMAT) }
            return
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            _uiState.update { it.copy(searchError = ProductivityMessage.SEARCH_INVALID_DATE_RANGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchError = null) }
            val result = billRepository.search(
                BillSearchFilters(
                    keyword = form.keyword,
                    type = form.type,
                    category = form.categoryId,
                    minAmountCents = min,
                    maxAmountCents = max,
                    startMillis = startDate?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli(),
                    endMillis = endDate?.plusDays(1)?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli(),
                ),
            )
            _uiState.update { it.copy(searchResults = result, isSearching = false, hasSearched = true) }
        }
    }

    fun refreshSearchResults() {
        if (_uiState.value.hasSearched) search()
    }

    fun changeCalendarMonth(delta: Long) {
        _uiState.update {
            val month = it.calendarMonth.plusMonths(delta)
            it.copy(calendarMonth = month, selectedCalendarDate = month.atDay(1))
        }
        observeCalendarMonth()
    }

    fun selectCalendarDate(date: LocalDate) = _uiState.update { it.copy(selectedCalendarDate = date) }

    private fun observeCalendarMonth() {
        calendarJob?.cancel()
        val month = _uiState.value.calendarMonth
        val start = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        calendarJob = viewModelScope.launch {
            billRepository.observeRecordsBetween(start, end).collectLatest { rows ->
                _uiState.update { it.copy(calendarRecords = rows) }
            }
        }
    }

    private fun amountCents(value: String): Long? = runCatching {
        BigDecimal(value).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }.getOrNull()
}

data class ProductivityUiState(
    val categories: List<BillCategory> = DefaultCategories.all,
    val templates: List<BillTemplateEntity> = emptyList(),
    val message: ProductivityMessage? = null,
    val searchForm: SearchFormState = SearchFormState(),
    val searchResults: List<BillRecordEntity> = emptyList(),
    val searchError: ProductivityMessage? = null,
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val calendarMonth: YearMonth = YearMonth.now(),
    val selectedCalendarDate: LocalDate = LocalDate.now(),
    val calendarRecords: List<BillRecordEntity> = emptyList(),
)

data class SearchFormState(
    val keyword: String = "",
    val type: BillType? = null,
    val categoryId: Int? = null,
    val minAmount: String = "",
    val maxAmount: String = "",
    val startDate: String = "",
    val endDate: String = "",
)

private fun CategoryMutationResult.categoryMessage(): ProductivityMessage = when (this) {
    is CategoryMutationResult.Success -> ProductivityMessage.CATEGORY_SAVED
    CategoryMutationResult.InvalidName -> ProductivityMessage.CATEGORY_NAME_REQUIRED
    CategoryMutationResult.DuplicateName -> ProductivityMessage.CATEGORY_DUPLICATE
    CategoryMutationResult.LastActiveCategory -> ProductivityMessage.CATEGORY_LAST_ACTIVE
    CategoryMutationResult.InUse -> ProductivityMessage.CATEGORY_IN_USE
    CategoryMutationResult.BuiltInCategory -> ProductivityMessage.CATEGORY_BUILT_IN
    CategoryMutationResult.NotFound -> ProductivityMessage.CATEGORY_NOT_FOUND
}

private fun TemplateMutationResult.templateMessage(): ProductivityMessage = when (this) {
    is TemplateMutationResult.Success -> ProductivityMessage.TEMPLATE_SAVED
    TemplateMutationResult.InvalidName -> ProductivityMessage.TEMPLATE_NAME_REQUIRED
    TemplateMutationResult.InvalidCategory -> ProductivityMessage.TEMPLATE_INVALID_CATEGORY
    TemplateMutationResult.InvalidAmount -> ProductivityMessage.TEMPLATE_INVALID_AMOUNT
}

enum class ProductivityMessage {
    CATEGORY_SAVED,
    CATEGORY_NAME_REQUIRED,
    CATEGORY_DUPLICATE,
    CATEGORY_LAST_ACTIVE,
    CATEGORY_IN_USE,
    CATEGORY_BUILT_IN,
    CATEGORY_NOT_FOUND,
    TEMPLATE_SAVED,
    TEMPLATE_DELETED,
    TEMPLATE_NAME_REQUIRED,
    TEMPLATE_INVALID_CATEGORY,
    TEMPLATE_INVALID_AMOUNT,
    SEARCH_INVALID_AMOUNT_RANGE,
    SEARCH_INVALID_DATE_FORMAT,
    SEARCH_INVALID_DATE_RANGE,
}
