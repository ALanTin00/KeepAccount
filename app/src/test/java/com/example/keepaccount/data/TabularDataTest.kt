package com.example.keepaccount.data

import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabularDataTest {
    private val zoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun csv_roundTripsBomQuotesCommasAndMultilineValues() {
        val rows = listOf(
            listOf("type", "note"),
            listOf("EXPENSE", "午餐,含饮料"),
            listOf("INCOME", "第一行\n第二行 \"quoted\""),
        )

        val encoded = CsvCodec.encode(rows)

        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), encoded.copyOfRange(0, 3))
        assertEquals(rows, CsvCodec.decode(encoded))
    }

    @Test
    fun csv_decodesGb18030WhenUtf8IsInvalid() {
        val source = "类型,备注\r\n支出,午餐"

        val rows = CsvCodec.decode(source.toByteArray(Charset.forName("GB18030")))

        assertEquals(listOf(listOf("类型", "备注"), listOf("支出", "午餐")), rows)
    }

    @Test
    fun xlsx_roundTripsControlledWorksheetWithXmlCharacters() {
        val rows = listOf(
            listOf("类型", "备注"),
            listOf("支出", "A&B <午餐>\n第二行"),
        )

        assertEquals(rows, XlsxCodec.decode(XlsxCodec.encode(rows)))
    }

    @Test
    fun keepAccountMapper_acceptsLocalizedHeadersAndValidatesRows() {
        val rows = listOf(
            listOf("类型", "分类", "金额", "日期", "时间", "备注"),
            listOf("支出", "餐饮", "32.50", "2026-08-01", "12:30", "午餐"),
            listOf("支出", "餐饮", "0", "2026-08-01", "12:30", "无效"),
        )

        val result = BillTableMapper.parse(rows, DefaultCategories.all, zoneId)

        assertEquals(ImportSource.KEEP_ACCOUNT, result.source)
        assertEquals(1, result.candidates.size)
        assertEquals(3_250L, result.candidates.single().amountCents)
        assertEquals(1, result.rowErrors.size)
    }

    @Test
    fun alipayAdapter_detectsSourceFiltersStatusAndMapsDining() {
        val rows = listOf(
            listOf("支付宝交易号", "交易状态", "收/支", "金额（元）", "交易时间", "交易对方", "商品名称", "备注"),
            listOf("A1", "交易成功", "支出", "28.80", "2026-08-01 12:30:00", "餐馆", "午餐", ""),
            listOf("A2", "交易关闭", "支出", "10.00", "2026-08-01 13:00:00", "餐馆", "加餐", ""),
        )

        val result = BillTableMapper.parse(rows, DefaultCategories.all, zoneId)

        assertEquals(ImportSource.ALIPAY, result.source)
        assertEquals(1, result.candidates.size)
        assertEquals(1, result.candidates.single().categoryId)
        assertFalse(result.candidates.single().needsReview)
    }

    @Test
    fun wechatAdapter_detectsSourceAndMarksUnknownCategoryForReview() {
        val rows = listOf(
            listOf("交易单号", "交易对方", "当前状态", "收/支", "金额(元)", "交易时间", "商品"),
            listOf("W1", "未知商户", "支付成功", "支出", "15.00", "2026/08/01 08:05", "未知项目"),
        )

        val result = BillTableMapper.parse(rows, DefaultCategories.all, zoneId)

        assertEquals(ImportSource.WECHAT, result.source)
        assertEquals(1, result.candidates.size)
        assertTrue(result.candidates.single().needsReview)
    }

    @Test
    fun categoryKeywordMapper_mapsTraditionalAndFallsBackByType() {
        val travel = CategoryKeywordMapper.match("旅遊酒店", BillType.EXPENSE, DefaultCategories.all)
        val unknownIncome = CategoryKeywordMapper.match("陌生入账", BillType.INCOME, DefaultCategories.all)

        assertEquals(11, travel.category.id)
        assertFalse(travel.usedFallback)
        assertEquals(BillType.INCOME, unknownIncome.category.type)
        assertTrue(unknownIncome.usedFallback)
    }

    @Test
    fun xlsxAndCsvCandidatesKeepSameOccurrenceTime() {
        val rows = listOf(
            BillTableMapper.exportHeaders,
            listOf("EXPENSE", "餐饮", "12.34", "2026-08-01", "09:30", "早餐"),
        )

        val csv = BillTableMapper.parse(CsvCodec.decode(CsvCodec.encode(rows)), DefaultCategories.all, zoneId)
        val xlsx = BillTableMapper.parse(XlsxCodec.decode(XlsxCodec.encode(rows)), DefaultCategories.all, zoneId)
        val expected = LocalDateTime.of(2026, 8, 1, 9, 30).atZone(zoneId).toInstant().toEpochMilli()

        assertEquals(expected, csv.candidates.single().occurredAt)
        assertEquals(expected, xlsx.candidates.single().occurredAt)
    }
}
