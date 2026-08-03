package com.example.keepaccount.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keepaccount.AddBillActivity
import com.example.keepaccount.R
import com.example.keepaccount.data.BillCategory
import com.example.keepaccount.data.BillRecordEntity
import com.example.keepaccount.data.BillTemplateEntity
import com.example.keepaccount.data.BillType
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CategoryManagementActivityContent(
    onFinish: () -> Unit,
    viewModel: ProductivityViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var selectedType by remember { mutableStateOf(BillType.EXPENSE) }
    var editing by remember { mutableStateOf<BillCategory?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    BackHandler(onBack = onFinish)
    ToolPage(title = stringResource(R.string.category_management_title), onBack = onFinish, testTag = "category_management_screen") {
        TypeSegments(selectedType) { selectedType = it }
        val rows = state.categories.filter { it.type == selectedType }
        CategoryListSummary(total = rows.size, active = rows.count { it.isActive })
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(rows, key = { _, category -> category.id }) { index, category ->
                CategoryManagementRow(
                    category = category,
                    canMoveUp = index > 0,
                    canMoveDown = index < rows.lastIndex,
                    onMoveUp = { viewModel.moveCategory(category, -1) },
                    onMoveDown = { viewModel.moveCategory(category, 1) },
                    onToggle = { viewModel.setCategoryActive(category, it) },
                    onEdit = {
                        editing = category
                        showEditor = true
                    },
                    onDelete = { viewModel.deleteCategory(category) },
                )
            }
        }
        Surface(color = Color.White) {
            Button(
                onClick = {
                    editing = null
                    showEditor = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.category_add), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    state.message?.let { MessageDialog(productivityMessageText(it), viewModel::clearMessage) }
    if (showEditor) {
        CategoryEditorDialog(
            category = editing,
            initialType = selectedType,
            onDismiss = { showEditor = false },
            onSave = { id, name, type, iconIndex ->
                viewModel.saveCategory(id, name, type, iconIndex)
                showEditor = false
            },
        )
    }
}

@Composable
private fun CategoryListSummary(total: Int, active: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.category_summary, total, active),
            color = MutedText,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun CategoryManagementRow(
    category: BillCategory,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_row_${category.id}"),
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    color = if (category.isActive) SoftGreen else Color(0xFFF0F2F1),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    CategoryIcon(
                        category = category.id.takeIf { category.isBuiltIn },
                        iconIndex = category.iconIndex,
                        modifier = Modifier.padding(5.dp),
                        contentAlpha = if (category.isActive) 1f else 0.42f,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = categoryDisplayName(category),
                        color = if (category.isActive) Color(0xFF242725) else MutedText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        stringResource(if (category.isBuiltIn) R.string.category_built_in else R.string.category_custom),
                        color = MutedText,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = category.isActive,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BrandGreen,
                        checkedBorderColor = BrandGreen,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFE1E5E2),
                        uncheckedBorderColor = Color(0xFFD4D9D6),
                    ),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 72.dp)
                    .height(1.dp)
                    .background(Divider),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactImageCommand(
                    R.drawable.ic_category_move_up,
                    stringResource(R.string.action_move_up),
                    onMoveUp,
                    enabled = canMoveUp,
                )
                CompactImageCommand(
                    R.drawable.ic_category_move_down,
                    stringResource(R.string.action_move_down),
                    onMoveDown,
                    enabled = canMoveDown,
                )
                Spacer(Modifier.width(4.dp))
                CompactImageCommand(R.drawable.ic_category_edit, stringResource(R.string.action_edit), onEdit)
                if (!category.isBuiltIn) {
                    CompactImageCommand(
                        R.drawable.ic_category_delete,
                        stringResource(R.string.action_delete),
                        onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    category: BillCategory?,
    initialType: BillType,
    onDismiss: () -> Unit,
    onSave: (Int?, String, BillType, Int) -> Unit,
) {
    var name by remember(category) { mutableStateOf(category?.name.orEmpty()) }
    var type by remember(category) { mutableStateOf(category?.type ?: initialType) }
    var iconIndex by remember(category) { mutableStateOf(category?.iconIndex ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = ToolTextPrimary,
        textContentColor = ToolTextPrimary,
        title = { Text(stringResource(if (category == null) R.string.category_add else R.string.category_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = toolOutlinedTextFieldColors(),
                )
                if (category == null) TypeSegments(type) { type = it }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items((0..18).toList()) { index ->
                        Surface(
                            modifier = Modifier
                                .size(46.dp)
                                .clickable { iconIndex = index },
                            color = if (iconIndex == index) SoftGreen else Color(0xFFF4F5F6),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            CategoryIcon(iconIndex = index, modifier = Modifier.padding(6.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(category?.id, name, type, iconIndex) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        shape = RoundedCornerShape(8.dp),
    )
}

@Composable
fun SearchActivityContent(
    onFinish: () -> Unit,
    viewModel: ProductivityViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val editBillLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshSearchResults()
    }
    LaunchedEffect(Unit) {
        if (!state.hasSearched) viewModel.search()
    }
    BackHandler(onBack = onFinish)
    ToolPage(title = stringResource(R.string.search_title), onBack = onFinish, testTag = "search_screen") {
        SearchForm(
            state = state,
            onUpdate = viewModel::updateSearchForm,
            onSearch = viewModel::search,
        )
        when {
            state.isSearching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = BrandGreen) }
            state.hasSearched && state.searchResults.isEmpty() -> EmptyState(
                stringResource(R.string.search_empty_title),
                stringResource(R.string.search_empty_subtitle),
                Modifier.weight(1f).testTag("search_empty_state"),
            )
            state.hasSearched -> {
                val groups = state.searchResults.groupsByDay()
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item { SearchResultSummary(state.searchResults.size) }
                    groups.forEach { group ->
                        item(key = "search_date_${group.date}") {
                            SearchResultDateHeader(group.date)
                        }
                        items(group.records, key = { it.id }) { record ->
                            SearchRecordRow(
                                record = record,
                                category = state.categories.firstOrNull { it.id == record.category },
                                showDate = false,
                            ) {
                                editBillLauncher.launch(AddBillActivity.createEditIntent(context, record))
                            }
                            ToolDivider()
                        }
                    }
                }
            }
            else -> Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SearchForm(
    state: ProductivityUiState,
    onUpdate: ((SearchFormState) -> SearchFormState) -> Unit,
    onSearch: () -> Unit,
) {
    val form = state.searchForm
    val focusManager = LocalFocusManager.current
    var showMoreFilters by remember { mutableStateOf(false) }
    var selectingStartDate by remember { mutableStateOf<Boolean?>(null) }
    val hasFilters = form != SearchFormState()

    Surface(color = Color.White) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchKeywordField(
                value = form.keyword,
                onValueChange = { value -> onUpdate { it.copy(keyword = value) } },
                onSearch = {
                    focusManager.clearFocus()
                    onSearch()
                },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.search_filters),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (hasFilters) {
                    TextButton(onClick = { onUpdate { SearchFormState() } }) {
                        Text(stringResource(R.string.search_reset_filters), color = MutedText)
                    }
                }
                TextButton(onClick = { showMoreFilters = !showMoreFilters }) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(if (showMoreFilters) R.string.search_less_filters else R.string.search_more_filters))
                }
            }
            SearchTypeSegments(form.type) { value ->
                onUpdate { it.copy(type = value, categoryId = null) }
            }
            val categoryChoices = state.categories.filter { category ->
                category.isActive && (form.type == null || category.type == form.type)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    SearchCategoryChoice(
                        label = stringResource(R.string.search_all_categories),
                        selected = form.categoryId == null,
                        onClick = { onUpdate { it.copy(categoryId = null) } },
                    )
                }
                items(categoryChoices, key = { it.id }) { category ->
                    SearchCategoryChoice(
                        label = categoryDisplayName(category),
                        selected = form.categoryId == category.id,
                        category = category,
                        onClick = { onUpdate { it.copy(categoryId = category.id) } },
                    )
                }
            }
            if (showMoreFilters) {
                SearchSectionLabel(Icons.Outlined.Payments, stringResource(R.string.search_amount_range))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchAmountField(
                        value = form.minAmount,
                        label = stringResource(R.string.search_min_amount),
                        onValueChange = { value -> onUpdate { it.copy(minAmount = value) } },
                        modifier = Modifier.weight(1f),
                    )
                    SearchAmountField(
                        value = form.maxAmount,
                        label = stringResource(R.string.search_max_amount),
                        onValueChange = { value -> onUpdate { it.copy(maxAmount = value) } },
                        modifier = Modifier.weight(1f),
                    )
                }
                SearchSectionLabel(Icons.Filled.CalendarMonth, stringResource(R.string.search_date_range))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchDateField(
                        value = form.startDate,
                        label = stringResource(R.string.search_start_date),
                        onClick = { selectingStartDate = true },
                        onClear = { onUpdate { it.copy(startDate = "") } },
                        modifier = Modifier.weight(1f),
                    )
                    SearchDateField(
                        value = form.endDate,
                        label = stringResource(R.string.search_end_date),
                        onClick = { selectingStartDate = false },
                        onClear = { onUpdate { it.copy(endDate = "") } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            state.searchError?.let {
                Text(
                    text = productivityMessageText(it),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSearch()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("search_action"),
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.action_search), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    selectingStartDate?.let { isStartDate ->
        val currentValue = if (isStartDate) form.startDate else form.endDate
        val selectedDate = remember(currentValue) {
            runCatching { LocalDate.parse(currentValue) }.getOrElse { LocalDate.now() }
        }
        DatePickerSheet(
            selectedDate = selectedDate,
            onDismiss = { selectingStartDate = null },
            onDateSelected = { date ->
                onUpdate {
                    if (isStartDate) it.copy(startDate = date.toString()) else it.copy(endDate = date.toString())
                }
                selectingStartDate = null
            },
        )
    }
}

@Composable
private fun SearchKeywordField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_keyword_hint), color = MutedText) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MutedText) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear_keyword), tint = MutedText)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = toolOutlinedTextFieldColors(
            containerColor = Color(0xFFF4F6F5),
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun SearchTypeSegments(selected: BillType?, onSelected: (BillType?) -> Unit) {
    Surface(color = Color(0xFFF1F3F2), shape = RoundedCornerShape(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(null, BillType.EXPENSE, BillType.INCOME).forEach { type ->
                val isSelected = selected == type
                Surface(
                    modifier = Modifier.weight(1f).height(36.dp).clickable { onSelected(type) },
                    color = if (isSelected) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = type?.let { localizedBillTypeLabel(it) } ?: stringResource(R.string.all_types),
                            color = if (isSelected) DarkGreen else MutedText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchCategoryChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    category: BillCategory? = null,
) {
    val shape = RoundedCornerShape(7.dp)
    Surface(
        modifier = Modifier
            .height(38.dp)
            .border(1.dp, if (selected) BrandGreen else Divider, shape)
            .clickable(onClick = onClick),
        color = if (selected) SoftGreen else Color.White,
        shape = shape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (category != null) {
                CategoryIcon(
                    category = category.id.takeIf { category.isBuiltIn },
                    iconIndex = category.iconIndex,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = label,
                color = if (selected) DarkGreen else Color(0xFF424744),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SearchSectionLabel(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = MutedText, modifier = Modifier.size(17.dp))
        Text(label, color = MutedText, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SearchAmountField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(12)) },
        modifier = modifier,
        label = { Text(label, maxLines = 1) },
        prefix = { Text("\u00a5") },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        colors = toolOutlinedTextFieldColors(),
    )
}

@Composable
private fun SearchDateField(
    value: String,
    label: String,
    onClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        modifier = modifier
            .height(54.dp)
            .border(1.dp, Divider, shape)
            .clickable(onClick = onClick),
        color = Color.White,
        shape = shape,
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, color = MutedText, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                Text(
                    text = value.ifBlank { "----/--/--" },
                    color = if (value.isBlank()) MutedText else Color(0xFF262A28),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            IconButton(onClick = if (value.isBlank()) onClick else onClear, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (value.isBlank()) Icons.Filled.CalendarMonth else Icons.Filled.Close,
                    contentDescription = if (value.isBlank()) label else stringResource(R.string.search_clear_date),
                    tint = if (value.isBlank()) BrandGreen else MutedText,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchResultSummary(count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = DarkGreen, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.search_result_count, count),
            color = DarkGreen,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SearchResultDateHeader(date: LocalDate) {
    Text(
        text = stringResource(R.string.format_full_date, date.year, date.monthValue, date.dayOfMonth),
        modifier = Modifier.fillMaxWidth().background(PageBg).padding(horizontal = 16.dp, vertical = 7.dp),
        color = MutedText,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
fun TemplateActivityContent(
    onFinish: () -> Unit,
    selectionMode: Boolean = false,
    onTemplateSelected: (BillTemplateEntity) -> Unit = {},
    viewModel: ProductivityViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var editing by remember { mutableStateOf<BillTemplateEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<BillTemplateEntity?>(null) }
    BackHandler(onBack = onFinish)
    ToolPage(
        title = stringResource(if (selectionMode) R.string.template_select_title else R.string.template_title),
        onBack = onFinish,
        testTag = if (selectionMode) "template_selection_screen" else "template_screen",
    ) {
        if (state.templates.isEmpty()) {
            EmptyState(stringResource(R.string.template_empty_title), stringResource(R.string.template_empty_subtitle), Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 88.dp)) {
                items(state.templates, key = { it.id }) { template ->
                    val category = state.categories.firstOrNull { it.id == template.categoryId }
                    TemplateRow(
                        template = template,
                        category = category,
                        selectionMode = selectionMode,
                        onUse = {
                            if (category?.isActive == true) onTemplateSelected(template)
                        },
                        onEdit = { editing = template; showEditor = true },
                        onDelete = { pendingDelete = template },
                        onMoveUp = { viewModel.moveTemplate(template.id, -1) },
                        onMoveDown = { viewModel.moveTemplate(template.id, 1) },
                    )
                    ToolDivider()
                }
            }
        }
        Button(
            onClick = { editing = null; showEditor = true },
            modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("template_add_action"),
            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
            shape = RoundedCornerShape(6.dp),
        ) { Text(stringResource(R.string.template_add)) }
    }
    state.message?.let { MessageDialog(productivityMessageText(it), viewModel::clearMessage) }
    if (showEditor) {
        TemplateEditorDialog(
            template = editing,
            categories = state.categories.filter { it.isActive },
            onDismiss = { showEditor = false },
            onSave = { id, name, type, category, amount, note, iconIndex ->
                viewModel.saveTemplate(id, name, type, category, amount, note, iconIndex)
                showEditor = false
            },
        )
    }
    pendingDelete?.let { template ->
        TemplateDeleteConfirmationDialog(
            template = template,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                viewModel.deleteTemplate(template.id)
            },
        )
    }
}

@Composable
private fun TemplateRow(
    template: BillTemplateEntity,
    category: BillCategory?,
    selectionMode: Boolean,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val canUse = category?.isActive == true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .clickable(enabled = canUse, onClick = onUse)
            .testTag("template_select_${template.id}")
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIcon(iconIndex = template.iconIndex, modifier = Modifier.size(42.dp), contentAlpha = if (category?.isActive == true) 1f else 0.35f)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(template.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (category?.isActive == true) "${categoryDisplayName(category)}  ${template.amountCents?.let(::centsText).orEmpty()}" else stringResource(R.string.template_category_inactive),
                color = if (category?.isActive == true) MutedText else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (selectionMode) {
            Icon(Icons.Filled.ChevronRight, contentDescription = stringResource(R.string.action_use), tint = if (canUse) DarkGreen else MutedText)
        } else {
            CompactImageCommand(R.drawable.ic_category_move_up, stringResource(R.string.action_move_up), onMoveUp)
            CompactImageCommand(R.drawable.ic_category_move_down, stringResource(R.string.action_move_down), onMoveDown)
            CompactImageCommand(R.drawable.ic_category_edit, stringResource(R.string.action_edit), onEdit)
            CompactImageCommand(
                R.drawable.ic_category_delete,
                stringResource(R.string.action_delete),
                onDelete,
                modifier = Modifier.testTag("template_delete_${template.id}"),
            )
            CompactIconCommand(Icons.Filled.PlayArrow, stringResource(R.string.action_use), onUse, enabled = canUse)
        }
    }
}

@Composable
private fun TemplateEditorDialog(
    template: BillTemplateEntity?,
    categories: List<BillCategory>,
    onDismiss: () -> Unit,
    onSave: (Long, String, BillType, Int, String, String, Int) -> Unit,
) {
    var name by remember(template) { mutableStateOf(template?.name.orEmpty()) }
    var type by remember(template) { mutableStateOf(template?.type ?: BillType.EXPENSE) }
    var categoryId by remember(template, categories) {
        mutableStateOf(template?.categoryId ?: categories.firstOrNull { it.type == BillType.EXPENSE }?.id ?: 0)
    }
    var amount by remember(template) { mutableStateOf(template?.amountCents?.let { "%.2f".format(it / 100.0) }.orEmpty()) }
    var note by remember(template) { mutableStateOf(template?.note.orEmpty()) }
    var iconIndex by remember(template) { mutableStateOf(template?.iconIndex ?: 0) }
    val choices = categories.filter { it.type == type }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .heightIn(max = 720.dp)
                    .imePadding()
                    .testTag("template_editor_dialog"),
                color = Color.White,
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 12.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, top = 16.dp, end = 8.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            color = SoftGreen,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            CategoryIcon(iconIndex = iconIndex, modifier = Modifier.padding(7.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(if (template == null) R.string.template_add else R.string.template_edit),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel), tint = MutedText)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Divider))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(30) },
                            modifier = Modifier.fillMaxWidth().testTag("template_name_input"),
                            label = { Text(stringResource(R.string.template_name)) },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            colors = toolOutlinedTextFieldColors(),
                        )
                        TemplateEditorSectionLabel(stringResource(R.string.template_type))
                        TemplateTypeSegments(type) { selectedType ->
                            type = selectedType
                            categoryId = categories.firstOrNull { category -> category.type == selectedType }?.id ?: 0
                        }
                        TemplateEditorSectionLabel(stringResource(R.string.template_category))
                        TemplateCategoryPicker(
                            choices = choices,
                            selectedId = categoryId,
                            onSelected = { categoryId = it },
                        )
                        TemplateEditorSectionLabel(stringResource(R.string.template_icon))
                        TemplateIconPicker(selectedIndex = iconIndex, onSelected = { iconIndex = it })
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.template_amount_optional)) },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = toolOutlinedTextFieldColors(),
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it.take(100) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.bill_note)) },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(6.dp),
                            colors = toolOutlinedTextFieldColors(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFFF7F8F7)).padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onSave(template?.id ?: 0, name, type, categoryId, amount, note, iconIndex) },
                            enabled = name.isNotBlank() && categoryId > 0,
                            modifier = Modifier.testTag("template_save_action"),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                            shape = RoundedCornerShape(6.dp),
                        ) { Text(stringResource(R.string.action_save)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateEditorSectionLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = Color(0xFF444746))
}

@Composable
private fun TemplateTypeSegments(selected: BillType, onSelected: (BillType) -> Unit) {
    Surface(color = Color(0xFFF1F3F2), shape = RoundedCornerShape(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(BillType.EXPENSE, BillType.INCOME).forEach { type ->
                val isSelected = selected == type
                Surface(
                    modifier = Modifier.weight(1f).height(40.dp).clickable { onSelected(type) },
                    color = if (isSelected) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(5.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = localizedBillTypeLabel(type),
                            color = if (isSelected) DarkGreen else MutedText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateCategoryPicker(
    choices: List<BillCategory>,
    selectedId: Int,
    onSelected: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.chunked(3).forEach { categoryRow ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categoryRow.forEach { category ->
                    val selected = category.id == selectedId
                    val shape = RoundedCornerShape(6.dp)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .border(1.dp, if (selected) BrandGreen else Divider, shape)
                            .clickable { onSelected(category.id) },
                        color = if (selected) SoftGreen else Color.White,
                        shape = shape,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CategoryIcon(
                                category = category.id.takeIf { category.isBuiltIn },
                                iconIndex = category.iconIndex,
                                modifier = Modifier.size(23.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = categoryDisplayName(category),
                                color = if (selected) DarkGreen else Color(0xFF444746),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                repeat(3 - categoryRow.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TemplateIconPicker(selectedIndex: Int, onSelected: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..18).chunked(5).forEach { iconRow ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                iconRow.forEach { index ->
                    val selected = selectedIndex == index
                    val shape = RoundedCornerShape(6.dp)
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .border(if (selected) 2.dp else 1.dp, if (selected) BrandGreen else Divider, shape)
                            .clickable { onSelected(index) }
                            .testTag("template_icon_$index"),
                        color = if (selected) SoftGreen else Color(0xFFF7F8F7),
                        shape = shape,
                    ) {
                        CategoryIcon(iconIndex = index, modifier = Modifier.padding(6.dp))
                    }
                }
                repeat(5 - iconRow.size) { Spacer(Modifier.size(44.dp)) }
            }
        }
    }
}

@Composable
private fun TemplateDeleteConfirmationDialog(
    template: BillTemplateEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("template_delete_confirm_dialog"),
        containerColor = Color.White,
        titleContentColor = ToolTextPrimary,
        textContentColor = ToolTextPrimary,
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_category_delete),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(28.dp),
            )
        },
        title = { Text(stringResource(R.string.template_delete_title)) },
        text = { Text(stringResource(R.string.template_delete_message, template.name)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("template_delete_confirm_action"),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        shape = RoundedCornerShape(8.dp),
    )
}

@Composable
fun TransactionCalendarActivityContent(
    onFinish: () -> Unit,
    viewModel: ProductivityViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val groups = state.calendarRecords.groupBy { it.localDate() }
    val selectedRecords = groups[state.selectedCalendarDate].orEmpty().sortedByDescending { it.occurredAt }
    val onAddBill = {
        context.startActivity(AddBillActivity.createDateIntent(context, state.selectedCalendarDate))
    }
    BackHandler(onBack = onFinish)
    ToolPage(title = stringResource(R.string.calendar_title), onBack = onFinish, testTag = "calendar_screen") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White),
        ) {
            CalendarMonthHeader(state.calendarMonth, viewModel::changeCalendarMonth)
            CalendarMonthSummary(state.calendarRecords)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Divider))
            CalendarGrid(state.calendarMonth, state.selectedCalendarDate, groups, viewModel::selectCalendarDate)
        }
        Spacer(Modifier.height(8.dp))
        SelectedCalendarDayHeader(
            date = state.selectedCalendarDate,
            records = selectedRecords,
            showAdd = selectedRecords.isNotEmpty(),
            onAdd = onAddBill,
        )
        if (selectedRecords.isEmpty()) {
            CalendarEmptyDay(onAdd = onAddBill, modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(selectedRecords, key = { it.id }) { record ->
                    SearchRecordRow(
                        record = record,
                        category = state.categories.firstOrNull { it.id == record.category },
                        showDate = false,
                    ) {
                        context.startActivity(AddBillActivity.createEditIntent(context, record))
                    }
                    ToolDivider()
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthHeader(month: YearMonth, onChange: (Long) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CalendarMonthButton(
            icon = Icons.Filled.ChevronLeft,
            label = stringResource(R.string.action_previous),
            onClick = { onChange(-1) },
        )
        Text(
            text = stringResource(R.string.format_year_month, month.year, month.monthValue),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        CalendarMonthButton(
            icon = Icons.Filled.ChevronRight,
            label = stringResource(R.string.action_next),
            onClick = { onChange(1) },
        )
    }
}

@Composable
private fun CalendarMonthButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(36.dp)
            .background(PageBg, CircleShape),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = DarkGreen,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun CalendarMonthSummary(records: List<BillRecordEntity>) {
    val expense = records.expenseTotal()
    val income = records.incomeTotal()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CalendarSummaryItem(
            label = stringResource(R.string.calendar_expense, "").trim(),
            amount = centsText(expense),
            amountColor = ExpenseText,
            modifier = Modifier.weight(1f),
        )
        CalendarSummaryDivider()
        CalendarSummaryItem(
            label = stringResource(R.string.calendar_income, "").trim(),
            amount = centsText(income),
            amountColor = IncomeText,
            modifier = Modifier.weight(1f),
        )
        CalendarSummaryDivider()
        CalendarSummaryItem(
            label = stringResource(R.string.calendar_balance, "").trim(),
            amount = calendarSignedCentsText(income - expense),
            amountColor = Color(0xFF292D2A),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CalendarSummaryItem(
    label: String,
    amount: String,
    amountColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = MutedText,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = amount,
            color = amountColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CalendarSummaryDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(32.dp)
            .background(Divider),
    )
}

@Composable
private fun CalendarGrid(
    month: YearMonth,
    selected: LocalDate,
    groups: Map<LocalDate, List<BillRecordEntity>>,
    onSelect: (LocalDate) -> Unit,
) {
    val leading = month.atDay(1).dayOfWeek.value - 1
    val cells = List(leading) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                R.string.calendar_weekday_monday,
                R.string.calendar_weekday_tuesday,
                R.string.calendar_weekday_wednesday,
                R.string.calendar_weekday_thursday,
                R.string.calendar_weekday_friday,
                R.string.calendar_weekday_saturday,
                R.string.calendar_weekday_sunday,
            ).forEach { Text(stringResource(it), Modifier.weight(1f), textAlign = TextAlign.Center, color = MutedText) }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    val rows = date?.let(groups::get).orEmpty()
                    val hasIncomeOrExpense = rows.any { record ->
                        record.type == BillType.EXPENSE || record.type == BillType.INCOME
                    }
                    val isSelected = date == selected
                    val isToday = date == LocalDate.now()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clickable(enabled = date != null) { date?.let(onSelect) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (date != null) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .then(
                                        when {
                                            isSelected -> Modifier.background(BrandGreen, CircleShape)
                                            isToday -> Modifier.border(1.dp, BrandGreen.copy(alpha = 0.5f), CircleShape)
                                            else -> Modifier
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        color = if (isSelected) Color.White else Color(0xFF292D2A),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        Modifier
                                            .size(5.dp)
                                            .background(
                                                color = when {
                                                    !hasIncomeOrExpense -> Color.Transparent
                                                    isSelected -> Color.White
                                                    else -> BrandGreen
                                                },
                                                shape = CircleShape,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SelectedCalendarDayHeader(
    date: LocalDate,
    records: List<BillRecordEntity>,
    showAdd: Boolean,
    onAdd: () -> Unit,
) {
    val expense = records.expenseTotal()
    val income = records.incomeTotal()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(Color.White)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = date.localizedDayTitle(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (expense > 0L || income > 0L) {
                Row(
                    modifier = Modifier.padding(top = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (expense > 0L) {
                        Text(
                            text = "-${centsText(expense)}",
                            color = ExpenseText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (income > 0L) {
                        Text(
                            text = "+${centsText(income)}",
                            color = IncomeText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (showAdd) {
            IconButton(
                onClick = onAdd,
                modifier = Modifier
                    .size(38.dp)
                    .background(SoftGreen, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.app_add_bill),
                    tint = BrandGreen,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CalendarEmptyDay(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.calendar_empty_day),
            color = MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onAdd,
            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
            shape = RoundedCornerShape(6.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.app_add_bill))
        }
    }
}

@Composable
private fun SearchRecordRow(
    record: BillRecordEntity,
    category: BillCategory?,
    showDate: Boolean = true,
    onClick: () -> Unit,
) {
    val supportingText = if (showDate) {
        listOf(record.localDate().toString(), record.note.takeIf(String::isNotBlank))
            .filterNotNull()
            .joinToString(" \u00b7 ")
    } else {
        listOf(record.timeText(), record.note.takeIf(String::isNotBlank))
            .filterNotNull()
            .joinToString(" \u00b7 ")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp)
            .background(Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIcon(
            category = category?.id?.takeIf { category.isBuiltIn },
            iconIndex = category?.iconIndex,
            modifier = Modifier.size(42.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = category?.let { categoryDisplayName(it) } ?: localizedCategoryName(record.category),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = supportingText,
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (showDate) signedCentsText(record) else calendarRecordAmountText(record),
            color = when (record.type) {
                BillType.EXPENSE -> ExpenseText
                BillType.INCOME -> IncomeText
                BillType.EXCLUDED -> Color(0xFF292D2A)
            },
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(5.dp))
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MutedText.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun calendarSignedCentsText(cents: Long): String =
    if (cents < 0L) "-${centsText(-cents)}" else centsText(cents)

private fun calendarRecordAmountText(record: BillRecordEntity): String = when (record.type) {
    BillType.EXPENSE -> "-${centsText(record.amountCents)}"
    BillType.INCOME -> "+${centsText(record.amountCents)}"
    BillType.EXCLUDED -> centsText(record.amountCents)
}

@Composable
private fun ToolPage(
    title: String,
    onBack: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    SetStatusBarColor(Color.White)
    Column(Modifier.fillMaxSize().testTag(testTag).background(Color.White).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.width(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(title, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(56.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PageBg)
                .navigationBarsPadding(),
            content = content,
        )
    }
}

@Composable
private fun TypeSegments(selected: BillType, onSelected: (BillType) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(BillType.EXPENSE, BillType.INCOME).forEach { type ->
                val isSelected = selected == type
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable { onSelected(type) },
                    color = if (isSelected) BrandGreen else Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = localizedBillTypeLabel(type),
                            color = if (isSelected) Color.White else Color(0xFF454946),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NullableTypeSegments(selected: BillType?, onSelected: (BillType?) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(null, BillType.EXPENSE, BillType.INCOME).forEach { type ->
            val label = type?.let { localizedBillTypeLabel(it) } ?: stringResource(R.string.all_types)
            FilterChoice(label, selected == type, { onSelected(type) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FilterChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(42.dp).clickable(onClick = onClick),
        color = if (selected) SoftGreen else Color.White,
        shape = RoundedCornerShape(6.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Text(label, color = if (selected) BrandGreen else Color.Black, fontWeight = FontWeight.SemiBold, maxLines = 1) }
    }
}

@Composable
private fun CompactIconCommand(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = BrandGreen,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(32.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else MutedText.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CompactImageCommand(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(32.dp)) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = if (enabled) Color.Unspecified else MutedText.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ToolDivider() = Box(Modifier.fillMaxWidth().padding(start = 70.dp).height(1.dp).background(Divider))

@Composable
private fun MessageDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        textContentColor = ToolTextPrimary,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_confirm)) } },
        shape = RoundedCornerShape(8.dp),
    )
}

@Composable
private fun productivityMessageText(message: ProductivityMessage): String = stringResource(
    when (message) {
        ProductivityMessage.CATEGORY_SAVED -> R.string.message_category_saved
        ProductivityMessage.CATEGORY_NAME_REQUIRED -> R.string.message_category_name_required
        ProductivityMessage.CATEGORY_DUPLICATE -> R.string.message_category_duplicate
        ProductivityMessage.CATEGORY_LAST_ACTIVE -> R.string.message_category_last_active
        ProductivityMessage.CATEGORY_IN_USE -> R.string.message_category_in_use
        ProductivityMessage.CATEGORY_BUILT_IN -> R.string.message_category_built_in
        ProductivityMessage.CATEGORY_NOT_FOUND -> R.string.message_category_not_found
        ProductivityMessage.TEMPLATE_SAVED -> R.string.message_template_saved
        ProductivityMessage.TEMPLATE_DELETED -> R.string.message_template_deleted
        ProductivityMessage.TEMPLATE_NAME_REQUIRED -> R.string.message_template_name_required
        ProductivityMessage.TEMPLATE_INVALID_CATEGORY -> R.string.message_template_invalid_category
        ProductivityMessage.TEMPLATE_INVALID_AMOUNT -> R.string.message_template_invalid_amount
        ProductivityMessage.SEARCH_INVALID_AMOUNT_RANGE -> R.string.message_search_invalid_amount_range
        ProductivityMessage.SEARCH_INVALID_DATE_FORMAT -> R.string.message_search_invalid_date_format
        ProductivityMessage.SEARCH_INVALID_DATE_RANGE -> R.string.message_search_invalid_date_range
    },
)
