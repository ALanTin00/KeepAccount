package com.example.keepaccount.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class LocalBillTextParser(
    private val todayProvider: () -> LocalDate = LocalDate::now,
) {
    fun parse(text: String, categories: List<BillCategory>): LocalBillParseResult {
        val normalized = text.trim()
        if (normalized.isEmpty()) return LocalBillParseResult(error = "请输入账单文字")
        val amount = extractAmount(normalized) ?: return LocalBillParseResult(error = "未识别到有效金额")
        val type = if (INCOME_KEYWORDS.any { normalized.contains(it, ignoreCase = true) }) BillType.INCOME else BillType.EXPENSE
        val dateResult = extractDate(normalized)
        val categoryMatch = runCatching { CategoryKeywordMapper.match(normalized, type, categories) }.getOrNull()
        val fallbackCategory = categories.firstOrNull { it.isActive && it.type == BillTableMapper.normalizedType(type) }
            ?: return LocalBillParseResult(error = "没有可用分类")
        val category = categoryMatch?.category ?: fallbackCategory
        val warnings = buildList {
            if (dateResult.usedDefault) add("未识别到日期，已使用今天")
            if (categoryMatch == null || categoryMatch.usedFallback) add("分类不确定，请检查")
            if (amount.multipleValues) add("识别到多个金额，已优先使用实付、付款金额或合计附近的金额")
        }
        return LocalBillParseResult(
            draft = ParsedBillDraft(
                type = type,
                categoryId = category.id,
                amountCents = amount.cents,
                date = dateResult.date,
                note = normalized.take(100),
            ),
            warnings = warnings,
        )
    }

    private fun extractAmount(text: String): AmountResult? {
        val preferred = PREFERRED_AMOUNT_REGEX.find(text)?.groupValues?.getOrNull(1)
        val amountText = TIME_REGEX.replace(MONTH_DAY_REGEX.replace(DATE_REGEX.replace(text, " "), " "), " ")
        val explicit = EXPLICIT_AMOUNT_REGEX.findAll(amountText).mapNotNull { match ->
            match.groupValues.drop(1).firstOrNull(String::isNotBlank)?.toCentsOrNull()
        }.toList()
        val all = explicit.ifEmpty {
            AMOUNT_REGEX.findAll(amountText).mapNotNull { it.groupValues.getOrNull(1)?.toCentsOrNull() }.toList()
        }
        val selected = preferred?.toCentsOrNull() ?: all.firstOrNull() ?: return null
        return selected.takeIf { it > 0 }?.let { AmountResult(it, all.distinct().size > 1) }
    }

    private fun extractDate(text: String): DateResult {
        val today = todayProvider()
        when {
            text.contains("前天") || text.contains("前日") -> return DateResult(today.minusDays(2), false)
            text.contains("昨天") || text.contains("昨日") -> return DateResult(today.minusDays(1), false)
            text.contains("今天") || text.contains("今日") -> return DateResult(today, false)
        }
        DATE_REGEX.find(text)?.groupValues?.getOrNull(1)?.let { raw ->
            DATE_FORMATTERS.forEach { formatter ->
                runCatching { LocalDate.parse(raw.replace('年', '-').replace('月', '-').removeSuffix("日"), formatter) }
                    .getOrNull()?.let { return DateResult(it, false) }
            }
        }
        MONTH_DAY_REGEX.find(text)?.let { match ->
            val month = match.groupValues[1].toIntOrNull()
            val day = match.groupValues[2].toIntOrNull()
            if (month != null && day != null) {
                runCatching { LocalDate.of(today.year, month, day) }.getOrNull()?.let { return DateResult(it, false) }
            }
        }
        return DateResult(today, true)
    }

    private fun String.toCentsOrNull(): Long? = runCatching {
        BigDecimal(replace(",", ""))
            .multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }.getOrNull()

    private data class AmountResult(val cents: Long, val multipleValues: Boolean)
    private data class DateResult(val date: LocalDate, val usedDefault: Boolean)

    private companion object {
        val PREFERRED_AMOUNT_REGEX = Regex("(?:实付|實付|付款金额|付款金額|支付金额|支付金額|合计|合計|总计|總計)\\D{0,10}[¥￥]?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
        val EXPLICIT_AMOUNT_REGEX = Regex("(?:[¥￥]\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:元|圆|圓|块|塊))")
        val AMOUNT_REGEX = Regex("(?:[¥￥]\\s*)?([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:元|圓|块|塊)?")
        val DATE_REGEX = Regex("(\\d{4}[-/年]\\d{1,2}[-/月]\\d{1,2}日?)")
        val MONTH_DAY_REGEX = Regex("(\\d{1,2})月(\\d{1,2})日?")
        val TIME_REGEX = Regex("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b")
        val DATE_FORMATTERS = listOf(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
        )
        val INCOME_KEYWORDS = listOf("收入", "工资", "工資", "薪资", "薪資", "奖金", "獎金", "到账", "到賬", "收款", "退款", "退費", "利息", "分红", "分紅")
    }
}

data class ParsedBillDraft(
    val type: BillType,
    val categoryId: Int,
    val amountCents: Long,
    val date: LocalDate,
    val note: String,
)

data class LocalBillParseResult(
    val draft: ParsedBillDraft? = null,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
)
