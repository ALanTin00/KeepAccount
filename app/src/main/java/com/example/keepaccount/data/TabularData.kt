package com.example.keepaccount.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

object CsvCodec {
    fun encode(rows: List<List<String>>, includeBom: Boolean = true): ByteArray {
        val text = rows.joinToString("\r\n") { row -> row.joinToString(",", transform = ::escape) }
        val body = text.toByteArray(StandardCharsets.UTF_8)
        return if (includeBom) byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + body else body
    }

    fun decode(bytes: ByteArray): List<List<String>> = parse(decodeText(bytes))

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            String(bytes, charset("GB18030"))
        }
    }

    private fun parse(text: String): List<List<String>> {
        if (text.isEmpty()) return emptyList()
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        while (index < text.length) {
            val char = text[index]
            when {
                quoted && char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                    field.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                !quoted && char == ',' -> {
                    row += field.toString()
                    field.clear()
                }
                !quoted && (char == '\r' || char == '\n') -> {
                    row += field.toString()
                    field.clear()
                    rows += row.toList()
                    row.clear()
                    if (char == '\r' && index + 1 < text.length && text[index + 1] == '\n') index++
                }
                else -> field.append(char)
            }
            index++
        }
        if (quoted) throw IllegalArgumentException("CSV 引号未闭合")
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row += field.toString()
            rows += row.toList()
        }
        return rows
    }

    private fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
}

object XlsxCodec {
    fun encode(rows: List<List<String>>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.textEntry("[Content_Types].xml", CONTENT_TYPES)
            zip.textEntry("_rels/.rels", ROOT_RELS)
            zip.textEntry("xl/workbook.xml", WORKBOOK)
            zip.textEntry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
            zip.textEntry("xl/styles.xml", STYLES)
            zip.textEntry("xl/worksheets/sheet1.xml", sheetXml(rows))
        }
        return output.toByteArray()
    }

    fun decode(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && (entry.name == "xl/sharedStrings.xml" || entry.name == "xl/worksheets/sheet1.xml")) {
                    entries[entry.name] = zip.readBytes()
                }
                entry = zip.nextEntry
            }
        }
        val sheet = entries["xl/worksheets/sheet1.xml"] ?: throw IllegalArgumentException("XLSX 缺少第一个工作表")
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        return parseSheet(sheet, sharedStrings)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val document = document(bytes)
        return document.getElementsByTagNameNS("*", "si").asElements().map { element ->
            element.getElementsByTagNameNS("*", "t").asElements().joinToString("") { it.textContent }
        }
    }

    private fun parseSheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val document = document(bytes)
        return document.getElementsByTagNameNS("*", "row").asElements().map { row ->
            val cells = row.getElementsByTagNameNS("*", "c").asElements()
            if (cells.isEmpty()) return@map emptyList()
            val values = sortedMapOf<Int, String>()
            cells.forEach { cell ->
                val reference = cell.getAttribute("r")
                val column = reference.takeWhile(Char::isLetter).fold(0) { value, c -> value * 26 + (c.uppercaseChar() - 'A' + 1) } - 1
                val type = cell.getAttribute("t")
                val raw = when (type) {
                    "inlineStr" -> cell.getElementsByTagNameNS("*", "t").item(0)?.textContent.orEmpty()
                    else -> cell.getElementsByTagNameNS("*", "v").item(0)?.textContent.orEmpty()
                }
                values[column] = if (type == "s") sharedStrings.getOrNull(raw.toIntOrNull() ?: -1).orEmpty() else raw
            }
            (0..values.lastKey()).map { values[it].orEmpty() }
        }
    }

    private fun document(bytes: ByteArray) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature("http://xml.org/sax/features/external-general-entities", false)
        setFeature("http://xml.org/sax/features/external-parameter-entities", false)
    }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))

    private fun sheetXml(rows: List<List<String>>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
        rows.forEachIndexed { rowIndex, row ->
            append("<row r=\"").append(rowIndex + 1).append("\">")
            row.forEachIndexed { columnIndex, value ->
                append("<c r=\"").append(columnName(columnIndex)).append(rowIndex + 1).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                append(xmlEscape(value)).append("</t></is></c>")
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(index: Int): String {
        var value = index + 1
        val result = StringBuilder()
        while (value > 0) {
            value--
            result.append(('A'.code + value % 26).toChar())
            value /= 26
        }
        return result.reverse().toString()
    }

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun ZipOutputStream.textEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(StandardCharsets.UTF_8))
        closeEntry()
    }

    private const val CONTENT_TYPES = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/></Types>"
    private const val ROOT_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
    private const val WORKBOOK = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"账单\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"
    private const val WORKBOOK_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>"
    private const val STYLES = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><fonts count=\"1\"><font><sz val=\"11\"/><name val=\"Arial\"/></font></fonts><fills count=\"1\"><fill><patternFill patternType=\"none\"/></fill></fills><borders count=\"1\"><border/></borders><cellStyleXfs count=\"1\"><xf/></cellStyleXfs><cellXfs count=\"1\"><xf xfId=\"0\"/></cellXfs></styleSheet>"
}

enum class TableFormat { CSV, XLSX }

enum class ImportSource { KEEP_ACCOUNT, ALIPAY, WECHAT }

data class ImportCandidate(
    val rowNumber: Int,
    val source: ImportSource,
    val type: BillType,
    val categoryId: Int,
    val amountCents: Long,
    val occurredAt: Long,
    val note: String,
    val selected: Boolean = true,
    val needsReview: Boolean = false,
    val error: String? = null,
) {
    fun toEntity(now: Long = System.currentTimeMillis()) = BillRecordEntity(
        type = type,
        category = categoryId,
        amountCents = amountCents,
        note = note,
        occurredAt = occurredAt,
        createdAt = now,
        updatedAt = now,
    )
}

data class TableParseResult(
    val source: ImportSource?,
    val candidates: List<ImportCandidate>,
    val rowErrors: List<String>,
)

object BillTableMapper {
    val exportHeaders = listOf("type", "category", "amount", "date", "time", "note")

    fun exportRows(
        records: List<BillRecordEntity>,
        categoryNames: Map<Int, String>,
        zoneId: ZoneId,
        headers: List<String> = exportHeaders,
    ): List<List<String>> =
        listOf(headers.takeIf { it.size == exportHeaders.size } ?: exportHeaders) + records.map { record ->
            val dateTime = java.time.Instant.ofEpochMilli(record.occurredAt).atZone(zoneId)
            listOf(
                record.type.name,
                categoryNames[record.category] ?: DefaultCategories.nameOf(record.category),
                "%.2f".format(record.amountCents / 100.0),
                dateTime.toLocalDate().toString(),
                dateTime.toLocalTime().withSecond(0).withNano(0).toString(),
                record.note,
            )
        }

    fun parse(rows: List<List<String>>, categories: List<BillCategory>, zoneId: ZoneId): TableParseResult {
        val nonEmpty = rows.filter { row -> row.any(String::isNotBlank) }
        if (nonEmpty.isEmpty()) return TableParseResult(null, emptyList(), listOf("文件为空"))
        val source = PaymentBillAdapter.detect(nonEmpty.first())
        if (source != null) return PaymentBillAdapter.parse(source, nonEmpty, categories, zoneId)
        return parseKeepAccount(nonEmpty, categories, zoneId)
    }

    private fun parseKeepAccount(rows: List<List<String>>, categories: List<BillCategory>, zoneId: ZoneId): TableParseResult {
        val headers = headerMap(rows.first())
        val required = listOf("type", "category", "amount", "date")
        val missing = required.filterNot(headers::containsKey)
        if (missing.isNotEmpty()) return TableParseResult(null, emptyList(), listOf("缺少列：${missing.joinToString() }"))
        val errors = mutableListOf<String>()
        val candidates = rows.drop(1).mapIndexedNotNull { index, row ->
            val rowNumber = index + 2
            runCatching {
                val type = parseType(row.value(headers, "type"))
                val categoryName = row.value(headers, "category")
                val category = categories.firstOrNull { it.type == normalizedType(type) && it.name == categoryName }
                    ?: categories.firstOrNull { it.type == normalizedType(type) && it.isActive }
                    ?: throw IllegalArgumentException("没有可用分类")
                val amount = parseAmount(row.value(headers, "amount"))
                val date = LocalDate.parse(row.value(headers, "date"))
                val time = row.value(headers, "time").takeIf(String::isNotBlank)?.let(LocalTime::parse) ?: LocalTime.NOON
                ImportCandidate(
                    rowNumber = rowNumber,
                    source = ImportSource.KEEP_ACCOUNT,
                    type = type,
                    categoryId = category.id,
                    amountCents = amount,
                    occurredAt = date.atTime(time).atZone(zoneId).toInstant().toEpochMilli(),
                    note = row.value(headers, "note"),
                    needsReview = category.name != categoryName,
                )
            }.getOrElse {
                errors += "第 $rowNumber 行：${it.message ?: "格式错误"}"
                null
            }
        }
        return TableParseResult(ImportSource.KEEP_ACCOUNT, candidates, errors)
    }

    private fun headerMap(row: List<String>): Map<String, Int> = row.mapIndexedNotNull { index, raw ->
        val normalized = when (raw.trim().lowercase()) {
            "type", "类型", "收支类型" -> "type"
            "category", "分类" -> "category"
            "amount", "金额", "金额（元）", "金额(元)" -> "amount"
            "date", "日期" -> "date"
            "time", "时间" -> "time"
            "note", "备注" -> "note"
            else -> null
        }
        normalized?.let { it to index }
    }.toMap()

    internal fun parseAmount(value: String): Long = BigDecimal(value.replace("¥", "").replace("￥", "").replace(",", "").trim())
        .abs()
        .multiply(BigDecimal(100))
        .setScale(0, RoundingMode.HALF_UP)
        .longValueExact()
        .takeIf { it > 0 } ?: throw IllegalArgumentException("金额必须大于 0")

    internal fun parseType(value: String): BillType = when (value.trim().uppercase()) {
        "EXPENSE", "支出", "支出交易" -> BillType.EXPENSE
        "INCOME", "收入", "收入交易" -> BillType.INCOME
        "EXCLUDED", "不计入收支" -> BillType.EXCLUDED
        else -> throw IllegalArgumentException("未知收支类型")
    }

    internal fun normalizedType(type: BillType) = if (type == BillType.INCOME) BillType.INCOME else BillType.EXPENSE

    private fun List<String>.value(headers: Map<String, Int>, key: String): String =
        headers[key]?.let { getOrNull(it) }.orEmpty().trim()
}

object PaymentBillAdapter {
    fun detect(headers: List<String>): ImportSource? {
        val names = headers.map(::normalizeHeader).toSet()
        return when {
            names.any { it == "支付宝交易号" || it == "交易号" } && names.any { it.contains("交易状态") } -> ImportSource.ALIPAY
            names.any { it == "交易单号" } && names.any { it == "交易对方" } -> ImportSource.WECHAT
            else -> null
        }
    }

    fun parse(source: ImportSource, rows: List<List<String>>, categories: List<BillCategory>, zoneId: ZoneId): TableParseResult {
        val headers = rows.first().mapIndexed { index, value -> normalizeHeader(value) to index }.toMap()
        val errors = mutableListOf<String>()
        val candidates = rows.drop(1).mapIndexedNotNull { index, row ->
            val rowNumber = index + 2
            runCatching {
                val direction = row.pick(headers, "收/支", "收支", "资金流向")
                val type = if (direction.contains("收入") || direction == "收") BillType.INCOME else BillType.EXPENSE
                val status = row.pick(headers, "交易状态", "当前状态", "资金状态")
                if (status.isNotBlank() && listOf("关闭", "失败", "待付款", "已撤销").any(status::contains)) return@runCatching null
                val amount = BillTableMapper.parseAmount(row.pick(headers, "金额（元）", "金额(元)", "金额"))
                val timeText = row.pick(headers, "交易时间", "付款时间", "交易创建时间")
                val dateTime = parseDateTime(timeText)
                val counterparty = row.pick(headers, "交易对方", "对方")
                val product = row.pick(headers, "商品名称", "商品")
                val note = listOf(counterparty, product, row.pick(headers, "备注")).filter(String::isNotBlank).distinct().joinToString(" · ")
                val category = CategoryKeywordMapper.match(note, type, categories)
                ImportCandidate(
                    rowNumber = rowNumber,
                    source = source,
                    type = type,
                    categoryId = category.category.id,
                    amountCents = amount,
                    occurredAt = dateTime.atZone(zoneId).toInstant().toEpochMilli(),
                    note = note,
                    needsReview = category.usedFallback,
                )
            }.getOrElse {
                errors += "第 $rowNumber 行：${it.message ?: "格式错误"}"
                null
            }
        }.filterNotNull()
        return TableParseResult(source, candidates, errors)
    }

    private fun parseDateTime(value: String): LocalDateTime {
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy/MM/dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy/MM/dd HH:mm")
        patterns.forEach { pattern ->
            runCatching { LocalDateTime.parse(value, DateTimeFormatter.ofPattern(pattern)) }.getOrNull()?.let { return it }
        }
        throw IllegalArgumentException("交易时间格式无效")
    }

    private fun normalizeHeader(value: String): String = value.trim().replace("\uFEFF", "").replace(" ", "")

    private fun List<String>.pick(headers: Map<String, Int>, vararg aliases: String): String =
        aliases.firstNotNullOfOrNull { alias -> headers[normalizeHeader(alias)]?.let { getOrNull(it) } }.orEmpty().trim()
}

object CategoryKeywordMapper {
    data class Match(val category: BillCategory, val usedFallback: Boolean)

    fun match(text: String, type: BillType, categories: List<BillCategory>): Match {
        val normalizedType = BillTableMapper.normalizedType(type)
        val active = categories.filter { it.isActive && it.type == normalizedType }
        require(active.isNotEmpty()) { "没有可用分类" }
        val exact = active.firstOrNull { text.contains(it.name, ignoreCase = true) }
        if (exact != null) return Match(exact, false)
        val keywords = if (normalizedType == BillType.INCOME) INCOME_KEYWORDS else EXPENSE_KEYWORDS
        keywords.firstOrNull { (names, _) -> names.any { text.contains(it, ignoreCase = true) } }?.let { (_, categoryNames) ->
            active.firstOrNull { it.name in categoryNames }?.let { return Match(it, false) }
        }
        val fallback = active.firstOrNull { it.name in setOf("其他", "其它", "其他收入") } ?: active.first()
        return Match(fallback, true)
    }

    private val EXPENSE_KEYWORDS = listOf(
        listOf("餐", "饭", "麵", "面", "咖啡", "奶茶", "美团", "外卖") to setOf("餐饮"),
        listOf("公交", "地铁", "滴滴", "打车", "高铁", "机票", "停车", "加油") to setOf("交通"),
        listOf("淘宝", "京东", "商场", "超市", "购物") to setOf("购物"),
        listOf("电费", "水费", "燃气", "话费", "房租") to setOf("生活缴费"),
        listOf("医院", "药房", "门诊", "医疗") to setOf("医疗"),
        listOf("学费", "课程", "书店", "教育") to setOf("教育"),
        listOf("酒店", "景区", "旅行", "旅遊") to setOf("旅行"),
    )
    private val INCOME_KEYWORDS = listOf(
        listOf("工资", "薪資", "薪资") to setOf("工资"),
        listOf("奖金", "獎金") to setOf("奖金"),
        listOf("退款", "退費") to setOf("退款"),
        listOf("理财", "投資", "投资", "利息") to setOf("投资"),
    )
}

private fun org.w3c.dom.NodeList.asElements(): List<org.w3c.dom.Element> =
    (0 until length).mapNotNull { item(it) as? org.w3c.dom.Element }
