package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.ui.AddBillActivityContent
import com.example.keepaccount.ui.BillDraftInput
import com.example.keepaccount.ui.theme.KeepAccountTheme
import com.example.keepaccount.data.BillRecordEntity
import com.example.keepaccount.data.BillTemplateEntity
import com.example.keepaccount.data.BillType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth

class AddBillActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialMonth = YearMonth.of(
            intent.getIntExtra(EXTRA_YEAR, YearMonth.now().year),
            intent.getIntExtra(EXTRA_MONTH, YearMonth.now().monthValue).coerceIn(1, 12),
        )
        val initialDraft = intent.takeIf { it.hasExtra(EXTRA_TYPE) }?.let {
            BillDraftInput(
                editingRecordId = it.getLongExtra(EXTRA_RECORD_ID, 0L).takeIf { id -> id > 0 },
                editingCreatedAt = it.getLongExtra(EXTRA_CREATED_AT, System.currentTimeMillis()),
                type = runCatching { BillType.valueOf(it.getStringExtra(EXTRA_TYPE).orEmpty()) }.getOrDefault(BillType.EXPENSE),
                category = it.getIntExtra(EXTRA_CATEGORY, 0).takeIf { id -> id > 0 },
                amountCents = it.getLongExtra(EXTRA_AMOUNT_CENTS, 0L).takeIf { amount -> amount > 0 },
                date = it.getStringExtra(EXTRA_DATE)?.let { value -> runCatching { LocalDate.parse(value) }.getOrNull() } ?: LocalDate.now(),
                note = it.getStringExtra(EXTRA_NOTE).orEmpty(),
                templateName = it.getStringExtra(EXTRA_TEMPLATE_NAME),
            )
        }

        setContent {
            KeepAccountTheme {
                AddBillActivityContent(
                    initialMonth = initialMonth,
                    initialDraft = initialDraft,
                    onFinish = ::finish,
                )
            }
        }
    }

    companion object {
        private const val EXTRA_YEAR = "extra_year"
        private const val EXTRA_MONTH = "extra_month"
        private const val EXTRA_TYPE = "extra_type"
        private const val EXTRA_CATEGORY = "extra_category"
        private const val EXTRA_AMOUNT_CENTS = "extra_amount_cents"
        private const val EXTRA_DATE = "extra_date"
        private const val EXTRA_NOTE = "extra_note"
        private const val EXTRA_RECORD_ID = "extra_record_id"
        private const val EXTRA_CREATED_AT = "extra_created_at"
        private const val EXTRA_TEMPLATE_NAME = "extra_template_name"

        fun createIntent(context: Context, month: YearMonth): Intent =
            Intent(context, AddBillActivity::class.java)
                .putExtra(EXTRA_YEAR, month.year)
                .putExtra(EXTRA_MONTH, month.monthValue)

        fun createDateIntent(context: Context, date: LocalDate): Intent =
            createDraftIntent(context, BillType.EXPENSE, null, null, date, "")

        fun createTemplateIntent(context: Context, template: BillTemplateEntity): Intent =
            createDraftIntent(
                context,
                BillDraftInput(
                    type = template.type,
                    category = template.categoryId,
                    amountCents = template.amountCents,
                    date = LocalDate.now(),
                    note = template.note,
                    templateName = template.name,
                ),
            )

        fun createEditIntent(context: Context, record: BillRecordEntity): Intent =
            createDraftIntent(
                context = context,
                type = record.type,
                category = record.category,
                amountCents = record.amountCents,
                date = Instant.ofEpochMilli(record.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate(),
                note = record.note,
            )
                .putExtra(EXTRA_RECORD_ID, record.id)
                .putExtra(EXTRA_CREATED_AT, record.createdAt)

        fun createQuickIntent(context: Context, type: BillType): Intent =
            createDraftIntent(context, type, null, null, LocalDate.now(), "")

        fun createDraftIntent(context: Context, draft: BillDraftInput): Intent =
            createDraftIntent(
                context = context,
                type = draft.type,
                category = draft.category,
                amountCents = draft.amountCents,
                date = draft.date,
                note = draft.note,
            ).apply {
                draft.editingRecordId?.let { putExtra(EXTRA_RECORD_ID, it) }
                putExtra(EXTRA_CREATED_AT, draft.editingCreatedAt)
                draft.templateName?.let { putExtra(EXTRA_TEMPLATE_NAME, it) }
            }

        private fun createDraftIntent(
            context: Context,
            type: BillType,
            category: Int?,
            amountCents: Long?,
            date: LocalDate,
            note: String,
        ): Intent = Intent(context, AddBillActivity::class.java)
            .putExtra(EXTRA_YEAR, date.year)
            .putExtra(EXTRA_MONTH, date.monthValue)
            .putExtra(EXTRA_TYPE, type.name)
            .putExtra(EXTRA_CATEGORY, category ?: 0)
            .putExtra(EXTRA_AMOUNT_CENTS, amountCents ?: 0L)
            .putExtra(EXTRA_DATE, date.toString())
            .putExtra(EXTRA_NOTE, note)
    }
}
