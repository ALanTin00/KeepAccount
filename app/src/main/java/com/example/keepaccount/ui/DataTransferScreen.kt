package com.example.keepaccount.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keepaccount.data.ImportSource
import com.example.keepaccount.data.TableFormat
import com.example.keepaccount.R

@Composable
fun DataTransferActivityContent(
    onFinish: () -> Unit,
    viewModel: DataTransferViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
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
    Column(Modifier.fillMaxSize().background(PageBg).statusBarsPadding().navigationBarsPadding()) {
        DataHeader(stringResource(R.string.transfer_title), onFinish)
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormatButton("CSV", state.format == TableFormat.CSV, Modifier.weight(1f)) { viewModel.selectFormat(TableFormat.CSV) }
            FormatButton("XLSX", state.format == TableFormat.XLSX, Modifier.weight(1f)) { viewModel.selectFormat(TableFormat.XLSX) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = state.exportStart,
                onValueChange = { viewModel.updateExportDates(it, state.exportEnd) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.transfer_export_start_date)) },
                placeholder = { Text("YYYY-MM-DD") },
                singleLine = true,
            )
            OutlinedTextField(
                value = state.exportEnd,
                onValueChange = { viewModel.updateExportDates(state.exportStart, it) },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.transfer_export_end_date)) },
                placeholder = { Text("YYYY-MM-DD") },
                singleLine = true,
            )
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val extension = if (state.format == TableFormat.CSV) "csv" else "xlsx"
                    createDocument.launch("keep_account_${System.currentTimeMillis()}.$extension")
                },
                enabled = !state.isWorking,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                shape = RoundedCornerShape(6.dp),
            ) { Text(stringResource(R.string.action_export)) }
            Button(
                onClick = { openDocument.launch(arrayOf("text/csv", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream", "text/plain")) },
                enabled = !state.isWorking,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = DarkGreen),
                shape = RoundedCornerShape(6.dp),
            ) { Text(stringResource(R.string.transfer_choose_import_file)) }
        }
        state.message?.let { Text(transferMessageText(it), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = DarkGreen) }
        if (state.isWorking) {
            Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = BrandGreen) }
        }
        if (state.rowErrors.isNotEmpty()) {
            Text(stringResource(R.string.transfer_error_details, state.rowErrors.size), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            state.rowErrors.take(3).forEach { Text(localizedTableError(it), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        if (state.candidates.isEmpty() && !state.isWorking) {
            EmptyState(stringResource(R.string.transfer_empty_preview), "", Modifier.weight(1f))
        } else {
            Text(
                text = stringResource(R.string.transfer_preview_summary, state.source.sourceLabel(), state.candidates.size),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                fontWeight = FontWeight.SemiBold,
            )
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(state.candidates.take(300), key = { index, candidate -> "${candidate.rowNumber}-$index" }) { index, candidate ->
                    val category = state.categories.firstOrNull { it.id == candidate.categoryId }
                    Row(
                        Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = candidate.selected, onCheckedChange = { viewModel.toggleCandidate(index) })
                        Column(Modifier.weight(1f)) {
                            Text(candidate.note.ifBlank { stringResource(R.string.transfer_row, candidate.rowNumber) }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text("${centsText(candidate.amountCents)} · ${localizedBillTypeLabel(candidate.type)}", color = MutedText, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { viewModel.cycleCandidateCategory(index) }) {
                            Text(
                                text = (category?.let { categoryDisplayName(it) } ?: stringResource(R.string.transfer_select_category)) + if (candidate.needsReview) " !" else "",
                                color = if (candidate.needsReview) MaterialTheme.colorScheme.error else BrandGreen,
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(1.dp).background(Divider))
                }
            }
            Button(
                onClick = viewModel::confirmImport,
                enabled = !state.isWorking && state.candidates.any { it.selected },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                shape = RoundedCornerShape(6.dp),
            ) { Text(stringResource(R.string.transfer_confirm_import)) }
        }
    }
}

@Composable
private fun DataHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.width(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Text(title, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(56.dp))
    }
}

@Composable
private fun FormatButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).background(if (selected) SoftGreen else Color.White, RoundedCornerShape(6.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) BrandGreen else Color.Black, fontWeight = FontWeight.SemiBold) }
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
    val rowMatch = Regex("第 (\\d+) 行：(.*)").matchEntire(error)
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
