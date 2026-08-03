package com.example.keepaccount.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keepaccount.R
import com.example.keepaccount.data.ImportCandidate
import com.example.keepaccount.data.ImportSource
import com.example.keepaccount.data.TableFormat
import java.time.LocalDate

private val TransferText = Color(0xFF1F2328)
private val TransferSurfaceMuted = Color(0xFFE8ECE9)
private val TransferBlue = Color(0xFF31659B)
private val TransferBlueSoft = Color(0xFFEAF2FA)
private val TransferWarning = Color(0xFF765700)
private val TransferWarningSoft = Color(0xFFFFF3D6)
private val TransferError = Color(0xFFB3261E)
private val TransferErrorSoft = Color(0xFFFFEDEA)

@Composable
fun DataTransferActivityContent(
    onFinish: () -> Unit,
    viewModel: DataTransferViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var mode by rememberSaveable { mutableStateOf(TransferMode.EXPORT) }
    val localizedHeaders = listOf(
        stringResource(R.string.column_type),
        stringResource(R.string.column_category),
        stringResource(R.string.column_amount),
        stringResource(R.string.column_date),
        stringResource(R.string.column_time),
        stringResource(R.string.column_note),
    )
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        uri?.let { viewModel.export(it, localizedHeaders) }
    }
    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::import)
    }

    BackHandler(onBack = onFinish)
    SetStatusBarColor(Color.White)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding(),
    ) {
        DataTransferHeader(stringResource(R.string.transfer_title), onFinish)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PageBg)
                .navigationBarsPadding(),
        ) {
            TransferModeSelector(
                selected = mode,
                enabled = !state.isWorking,
                onSelect = { mode = it },
            )

            when (mode) {
                TransferMode.EXPORT -> ExportPane(
                    state = state,
                    message = state.message?.takeIf(DataTransferMessage::isExportMessage),
                    onSelectFormat = viewModel::selectFormat,
                    onUpdateDates = viewModel::updateExportDates,
                    onExport = {
                        val extension = if (state.format == TableFormat.CSV) "csv" else "xlsx"
                        createDocument.launch("keep_account_${System.currentTimeMillis()}.$extension")
                    },
                    modifier = Modifier.weight(1f),
                )

                TransferMode.IMPORT -> ImportPane(
                    state = state,
                    message = state.message?.takeUnless(DataTransferMessage::isExportMessage),
                    onChooseFile = {
                        openDocument.launch(
                            arrayOf(
                                "text/csv",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/octet-stream",
                                "text/plain",
                            ),
                        )
                    },
                    onToggleCandidate = viewModel::toggleCandidate,
                    onCycleCategory = viewModel::cycleCandidateCategory,
                    onConfirmImport = viewModel::confirmImport,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DataTransferHeader(title: String, onBack: () -> Unit) {
    Column(modifier = Modifier.background(Color.White)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(56.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = TransferText,
                )
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = Color(0xFF17191C),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.width(56.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Divider),
        )
    }
}

@Composable
private fun TransferModeSelector(
    selected: TransferMode,
    enabled: Boolean,
    onSelect: (TransferMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(TransferSurfaceMuted)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TransferModeOption(
            label = stringResource(R.string.action_export),
            icon = Icons.Rounded.FileDownload,
            selected = selected == TransferMode.EXPORT,
            enabled = enabled,
            onClick = { onSelect(TransferMode.EXPORT) },
            modifier = Modifier.weight(1f),
        )
        TransferModeOption(
            label = stringResource(R.string.action_import),
            icon = Icons.Rounded.FileUpload,
            selected = selected == TransferMode.IMPORT,
            enabled = enabled,
            onClick = { onSelect(TransferMode.IMPORT) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TransferModeOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = if (selected) BrandGreen else MutedText,
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            color = if (selected) DarkGreen else Color(0xFF646A6E),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ExportPane(
    state: DataTransferUiState,
    message: DataTransferMessage?,
    onSelectFormat: (TableFormat) -> Unit,
    onUpdateDates: (String, String) -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectingDate by rememberSaveable { mutableStateOf<TransferDateField?>(null) }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .padding(16.dp),
            ) {
                TransferSectionTitle(Icons.Rounded.FileDownload, stringResource(R.string.action_export))
                Spacer(modifier = Modifier.height(18.dp))
                FormatSelector(
                    selected = state.format,
                    enabled = !state.isWorking,
                    onSelect = onSelectFormat,
                )
                Spacer(modifier = Modifier.height(16.dp))
                ExportDateField(
                    value = state.exportStart,
                    label = stringResource(R.string.transfer_export_start_date),
                    enabled = !state.isWorking,
                    onClick = { selectingDate = TransferDateField.START },
                    onClear = { onUpdateDates("", state.exportEnd) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ExportDateField(
                    value = state.exportEnd,
                    label = stringResource(R.string.transfer_export_end_date),
                    enabled = !state.isWorking,
                    onClick = { selectingDate = TransferDateField.END },
                    onClear = { onUpdateDates(state.exportStart, "") },
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onExport,
                    enabled = !state.isWorking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_export), fontWeight = FontWeight.Bold)
                }
            }
        }
        message?.let { item { TransferStatusBanner(it) } }
    }

    selectingDate?.let { field ->
        val currentValue = when (field) {
            TransferDateField.START -> state.exportStart
            TransferDateField.END -> state.exportEnd
        }
        val selectedDate = runCatching { LocalDate.parse(currentValue) }
            .getOrElse { LocalDate.now() }
        DatePickerSheet(
            selectedDate = selectedDate,
            onDismiss = { selectingDate = null },
            onDateSelected = { date ->
                when (field) {
                    TransferDateField.START -> onUpdateDates(date.toString(), state.exportEnd)
                    TransferDateField.END -> onUpdateDates(state.exportStart, date.toString())
                }
                selectingDate = null
            },
        )
    }
}

@Composable
private fun FormatSelector(
    selected: TableFormat,
    enabled: Boolean,
    onSelect: (TableFormat) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF4F6F4))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FormatOption(
            label = "CSV",
            icon = Icons.Rounded.Description,
            selected = selected == TableFormat.CSV,
            enabled = enabled,
            onClick = { onSelect(TableFormat.CSV) },
            modifier = Modifier.weight(1f),
        )
        FormatOption(
            label = "XLSX",
            icon = Icons.Rounded.GridOn,
            selected = selected == TableFormat.XLSX,
            enabled = enabled,
            onClick = { onSelect(TableFormat.XLSX) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FormatOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) SoftGreen else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = if (selected) BrandGreen else MutedText,
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            color = if (selected) DarkGreen else Color(0xFF646A6E),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ExportDateField(
    value: String,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .border(1.dp, Color(0xFFD9DEDA), shape)
            .clickable(enabled = enabled, onClick = onClick),
        color = Color.White,
        shape = shape,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = if (enabled) BrandGreen else MutedText,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = MutedText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
                Text(
                    text = value.ifBlank { "----/--/--" },
                    color = if (value.isBlank()) MutedText else TransferText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (value.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            if (value.isNotBlank()) {
                IconButton(
                    onClick = onClear,
                    enabled = enabled,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.search_clear_date),
                        modifier = Modifier.size(19.dp),
                        tint = MutedText,
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportPane(
    state: DataTransferUiState,
    message: DataTransferMessage?,
    onChooseFile: () -> Unit,
    onToggleCandidate: (Int) -> Unit,
    onCycleCategory: (Int) -> Unit,
    onConfirmImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .padding(16.dp),
                ) {
                    TransferSectionTitle(Icons.Rounded.FileUpload, stringResource(R.string.action_import))
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onChooseFile,
                        enabled = !state.isWorking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        border = BorderStroke(1.dp, BrandGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkGreen),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.transfer_choose_import_file), fontWeight = FontWeight.Bold)
                    }
                }
            }

            message?.let { item { TransferStatusBanner(it) } }
            if (state.rowErrors.isNotEmpty()) {
                item { TransferErrorPanel(state.rowErrors) }
            }

            if (state.candidates.isEmpty() && !state.isWorking) {
                item { ImportEmptyState() }
            } else if (state.candidates.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(
                            R.string.transfer_preview_summary,
                            state.source.sourceLabel(),
                            state.candidates.size,
                        ),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        color = TransferText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                itemsIndexed(
                    items = state.candidates.take(300),
                    key = { index, candidate -> "${candidate.rowNumber}-$index" },
                ) { index, candidate ->
                    val category = state.categories.firstOrNull { it.id == candidate.categoryId }
                    ImportCandidateCard(
                        candidate = candidate,
                        categoryName = category?.let { categoryDisplayName(it) }
                            ?: stringResource(R.string.transfer_select_category),
                        enabled = !state.isWorking,
                        onToggle = { onToggleCandidate(index) },
                        onCycleCategory = { onCycleCategory(index) },
                    )
                }
            }
        }

        if (state.candidates.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = onConfirmImport,
                    enabled = !state.isWorking && state.candidates.any { it.selected },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.transfer_confirm_import), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ImportEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color(0xFFE7EBE8)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Inbox,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = Color(0xFF8A928D),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.transfer_empty_preview),
            color = MutedText,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun TransferSectionTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(SoftGreen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = BrandGreen,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = TransferText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TransferStatusBanner(message: DataTransferMessage) {
    val tone = message.tone()
    val working = message == DataTransferMessage.EXPORTING ||
        message == DataTransferMessage.READING_FILE ||
        message == DataTransferMessage.IMPORTING
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(tone.background)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (working) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = tone.foreground,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = tone.icon,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = tone.foreground,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = transferMessageText(message),
            modifier = Modifier.weight(1f),
            color = tone.foreground,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun TransferErrorPanel(errors: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(TransferErrorSoft)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = TransferError,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.transfer_error_details, errors.size),
                color = TransferError,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        errors.take(3).forEach { error ->
            Text(
                text = localizedTableError(error),
                color = TransferError,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ImportCandidateCard(
    candidate: ImportCandidate,
    categoryName: String,
    enabled: Boolean,
    onToggle: () -> Unit,
    onCycleCategory: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = candidate.selected,
            onCheckedChange = { onToggle() },
            enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = BrandGreen),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = candidate.note.ifBlank { stringResource(R.string.transfer_row, candidate.rowNumber) },
                color = TransferText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "${centsText(candidate.amountCents)} · ${localizedBillTypeLabel(candidate.type)}",
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .widthIn(max = 124.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (candidate.needsReview) TransferWarningSoft else SoftGreen)
                .clickable(enabled = enabled, onClick = onCycleCategory)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (candidate.needsReview) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = TransferWarning,
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = categoryName,
                color = if (candidate.needsReview) TransferWarning else DarkGreen,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ImportSource?.sourceLabel(): String = stringResource(
    when (this) {
        ImportSource.KEEP_ACCOUNT -> R.string.transfer_source_keepaccount
        ImportSource.ALIPAY -> R.string.transfer_source_alipay
        ImportSource.WECHAT -> R.string.transfer_source_wechat
        null -> R.string.transfer_source_pending
    },
)

@Composable
private fun transferMessageText(message: DataTransferMessage): String = when (message) {
    DataTransferMessage.INVALID_DATE_RANGE -> stringResource(R.string.transfer_message_invalid_date_range)
    DataTransferMessage.EXPORTING -> stringResource(R.string.transfer_message_exporting)
    is DataTransferMessage.Exported -> stringResource(R.string.transfer_message_exported, message.count)
    DataTransferMessage.EXPORT_FAILED -> stringResource(R.string.transfer_message_export_failed)
    DataTransferMessage.READING_FILE -> stringResource(R.string.transfer_message_reading)
    is DataTransferMessage.Parsed -> stringResource(R.string.transfer_message_parsed, message.validCount, message.errorCount)
    DataTransferMessage.FILE_TOO_LARGE -> stringResource(R.string.transfer_message_file_too_large)
    DataTransferMessage.TOO_MANY_ROWS -> stringResource(R.string.transfer_message_too_many_rows, 5_000)
    DataTransferMessage.READ_FAILED -> stringResource(R.string.transfer_message_read_failed)
    DataTransferMessage.IMPORT_FAILED -> stringResource(R.string.transfer_message_import_failed)
    DataTransferMessage.SELECT_VALID_ROW -> stringResource(R.string.transfer_message_select_valid)
    DataTransferMessage.IMPORTING -> stringResource(R.string.transfer_message_importing)
    is DataTransferMessage.Imported -> stringResource(R.string.transfer_message_imported, message.importedCount, message.skippedCount)
}

@Composable
private fun localizedTableError(error: String): String {
    if (error == "文件为空") return stringResource(R.string.transfer_error_empty_file)
    if (error.startsWith("缺少列：")) {
        return stringResource(R.string.transfer_error_missing_columns, error.substringAfter('：'))
    }
    val rowMatch = Regex("第(\\d+) 行：(.*)").matchEntire(error)
    if (rowMatch != null) {
        val row = rowMatch.groupValues[1].toIntOrNull() ?: 0
        return stringResource(R.string.transfer_error_row, row, localizedTableReason(rowMatch.groupValues[2]))
    }
    return localizedTableReason(error)
}

@Composable
private fun localizedTableReason(reason: String): String = stringResource(
    when (reason) {
        "没有可用分类" -> R.string.transfer_error_no_category
        "金额必须大于 0" -> R.string.transfer_error_invalid_amount
        "未知收支类型" -> R.string.transfer_error_unknown_type
        "交易时间格式无效" -> R.string.transfer_error_invalid_time
        "CSV 引号未闭合" -> R.string.transfer_error_csv_quotes
        "XLSX 缺少第一个工作表" -> R.string.transfer_error_xlsx_sheet
        else -> R.string.transfer_error_format
    },
)

private fun DataTransferMessage.isExportMessage(): Boolean = when (this) {
    DataTransferMessage.INVALID_DATE_RANGE,
    DataTransferMessage.EXPORTING,
    is DataTransferMessage.Exported,
    DataTransferMessage.EXPORT_FAILED,
    -> true

    else -> false
}

private fun DataTransferMessage.tone(): TransferMessageTone = when (this) {
    is DataTransferMessage.Exported,
    is DataTransferMessage.Imported,
    -> TransferMessageTone.SUCCESS

    is DataTransferMessage.Parsed -> if (errorCount > 0) {
        TransferMessageTone.WARNING
    } else {
        TransferMessageTone.SUCCESS
    }

    DataTransferMessage.EXPORTING,
    DataTransferMessage.READING_FILE,
    DataTransferMessage.IMPORTING,
    -> TransferMessageTone.INFO

    else -> TransferMessageTone.ERROR
}

private enum class TransferMode {
    EXPORT,
    IMPORT,
}

private enum class TransferDateField {
    START,
    END,
}

private enum class TransferMessageTone(
    val foreground: Color,
    val background: Color,
    val icon: ImageVector,
) {
    INFO(TransferBlue, TransferBlueSoft, Icons.Rounded.Info),
    SUCCESS(DarkGreen, SoftGreen, Icons.Rounded.CheckCircle),
    WARNING(TransferWarning, TransferWarningSoft, Icons.Rounded.WarningAmber),
    ERROR(TransferError, TransferErrorSoft, Icons.Rounded.ErrorOutline),
}
