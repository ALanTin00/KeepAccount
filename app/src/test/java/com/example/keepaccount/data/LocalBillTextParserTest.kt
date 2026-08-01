package com.example.keepaccount.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalBillTextParserTest {
    private val today = LocalDate.of(2026, 8, 1)
    private val parser = LocalBillTextParser { today }

    @Test
    fun simplifiedExpense_extractsAmountRelativeDateAndCategory() {
        val result = parser.parse("昨天午饭花了32元", DefaultCategories.all)

        val draft = assertNotNull(result.draft).let { result.draft!! }
        assertEquals(3_200L, draft.amountCents)
        assertEquals(today.minusDays(1), draft.date)
        assertEquals(BillType.EXPENSE, draft.type)
        assertEquals(1, draft.categoryId)
        assertTrue(result.error == null)
    }

    @Test
    fun traditionalIncome_extractsTraditionalKeywordsAndDecimalAmount() {
        val result = parser.parse("昨日薪資到賬 8,888.88元", DefaultCategories.all)

        val draft = result.draft!!
        assertEquals(888_888L, draft.amountCents)
        assertEquals(today.minusDays(1), draft.date)
        assertEquals(BillType.INCOME, draft.type)
        assertEquals(101, draft.categoryId)
    }

    @Test
    fun dateAtStart_isNotMistakenForAmount() {
        val result = parser.parse("2026-07-31 12:20 午餐 32.50元", DefaultCategories.all)

        val draft = result.draft!!
        assertEquals(3_250L, draft.amountCents)
        assertEquals(LocalDate.of(2026, 7, 31), draft.date)
    }

    @Test
    fun preferredPaymentAmount_winsAndReturnsReviewWarning() {
        val result = parser.parse("订单原价50元，实付32元", DefaultCategories.all)

        assertEquals(3_200L, result.draft!!.amountCents)
        assertTrue(result.warnings.any { it.contains("多个金额") })
    }

    @Test
    fun missingAmount_returnsValidationErrorWithoutDraft() {
        val result = parser.parse("昨天去吃午饭", DefaultCategories.all)

        assertEquals(null, result.draft)
        assertEquals("未识别到有效金额", result.error)
    }
}
