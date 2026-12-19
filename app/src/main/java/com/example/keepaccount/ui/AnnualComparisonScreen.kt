package com.example.keepaccount.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.keepaccount.R
import com.example.keepaccount.data.BillRecordEntity
import com.example.keepaccount.data.BillType
import java.time.YearMonth

@Composable
fun AnnualComparisonActivityContent(
    year: Int,
    type: BillType,
    onFinish: () -> Unit,
    viewModel: LedgerViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var selectedYear by remember { mutableIntStateOf(year) }
    var selectedType by remember { mutableStateOf(type) }
    var isYearPickerVisible by remember { mutableStateOf(false) }
    var pickerYear by remember(selectedYear) { mutableIntStateOf(selectedYear) }
    LaunchedEffect(selectedYear, selectedType) { viewModel.openStatisticsYear(selectedType, selectedYear) }
    BackHandler(onBack = onFinish)
    SetStatusBarColor(Color.White)
    CompositionLocalProvider(LocalCategoryIconTheme provides state.categoryIconTheme) {
        AnnualComparisonPage(
            year = selectedYear,
            selectedType = selectedType,
            records = state.statisticsYearRecords,
            onBack = onFinish,
            onTypeChange = { selectedType = it },
            onShowYearPicker = {
                pickerYear = selectedYear
                isYearPickerVisible = true
            },
        )
    }
    if (isYearPickerVisible) {
        YearPickerDialog(
            selectedYear = pickerYear,
            onYearChange = { pickerYear = it },
            onDismiss = { isYearPickerVisible = false },
            onConfirm = {
                selectedYear = pickerYear
                isYearPickerVisible = false
            },
        )
    }
}

@Composable
private fun AnnualComparisonPage(
    year: Int,
    selectedType: BillType,
    records: List<BillRecordEntity>,
    onBack: () -> Unit,
    onTypeChange: (BillType) -> Unit,
    onShowYearPicker: () -> Unit,
) {
    val monthPoints = remember(records, year, selectedType) {
        (1..12).map { month ->
            AnnualChartPoint(
                label = "${month}月",
                value = records.filter {
                    it.type == selectedType &&
                        YearMonth.from(it.localDate()).year == year &&
                        YearMonth.from(it.localDate()).monthValue == month
                }.sumOf { it.amountCents },
            )
        }
    }
    val annualExpense = remember(records, year) {
        records.filter { it.type == BillType.EXPENSE }.sumOf { it.amountCents }
    }
    val annualIncome = remember(records, year) {
        records.filter { it.type == BillType.INCOME }.sumOf { it.amountCents }
    }
    var selectedMonth by remember(year, selectedType) {
        mutableIntStateOf(YearMonth.now().takeIf { it.year == year }?.monthValue ?: 12)
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", style = MaterialTheme.typography.displaySmall, modifier = Modifier.size(42.dp).clickable(onClick = onBack), textAlign = TextAlign.Center)
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BrandGreen.copy(alpha = 0.10f))
                        .clickable(onClick = onShowYearPicker)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            AnnualTypeOption(
                label = stringResource(R.string.bill_type_expense),
                amount = centsText(annualExpense),
                selected = selectedType == BillType.EXPENSE,
                color = BrandGreen,
                onClick = { onTypeChange(BillType.EXPENSE) },
            )
            AnnualTypeOption(
                label = stringResource(R.string.bill_type_income),
                amount = centsText(annualIncome),
                selected = selectedType == BillType.INCOME,
                color = Color(0xFF4A90A4),
                onClick = { onTypeChange(BillType.INCOME) },
            )
        }
        Column(modifier = Modifier.weight(3f)) {
            AnnualComparisonBarChart(
                points = monthPoints,
                selectedMonth = selectedMonth,
                onMonthSelected = { selectedMonth = it },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

@Composable
private fun YearPickerDialog(
    selectedYear: Int,
    onYearChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = true),
    ) {
        Surface(
            modifier = Modifier.width(320.dp).wrapContentHeight(),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Text(
                    text = stringResource(R.string.select_year),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF7F7F7)),
                    )
                    MonthWheelColumn(
                        items = (1980..2150).map { stringResource(R.string.format_year_label, it) },
                        selectedIndex = (selectedYear - 1980).coerceIn(0, 170),
                        onSelectedIndex = { onYearChange(1980 + it) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF2F2F2),
                            contentColor = Color.Black,
                        ),
                    ) { Text(stringResource(R.string.common_cancel)) }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreen),
                    ) { Text(stringResource(R.string.common_confirm)) }
                }
            }
        }
    }
}

@Composable
private fun AnnualTypeOption(label: String, amount: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) color.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, color = MutedText, style = MaterialTheme.typography.titleMedium)
        Text(
            text = amount,
            color = color,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            softWrap = true,
            overflow = TextOverflow.Clip,
        )
    }
}

